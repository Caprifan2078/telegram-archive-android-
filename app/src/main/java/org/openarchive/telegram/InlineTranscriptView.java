package org.openarchive.telegram;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Small disclosure control and inline result. Read the cache only when requested. */
final class InlineTranscriptView extends LinearLayout {
    interface Resolver {void resolve(Consumer<Uri> success,Runnable missing);}
    private static final ExecutorService READS=Executors.newSingleThreadExecutor();
    private final Activity host;
    private final String key;
    private final boolean recognitionAvailable;
    private final Resolver resolver;
    private final java.util.function.BiConsumer<InlineTranscriptView,Boolean> advanced;
    private final TextView toggle,body,more;
    private final TextView provenance;
    private final LinearLayout toolbar;
    private final LinearLayout details;
    private String cached="";
    private boolean corrected;
    private boolean busy,expanded;
    private int generation;
    private static final long CONNECTION_TIMEOUT_MS=30000;
    private final SpeechRequestDeadline deadline=new SpeechRequestDeadline(new SpeechRequestDeadline.Scheduler(){
        @Override public void post(Runnable action,long delayMs){InlineTranscriptView.this.postDelayed(action,delayMs);}
        @Override public void remove(Runnable action){InlineTranscriptView.this.removeCallbacks(action);}
    });
    private SpeechConnectionGate requestGate;
    private ServiceConnection connection;
    private Messenger remote,replyChannel;
    InlineTranscriptView(Activity host,String key,Resolver resolver,Runnable advanced,int foreground,int secondary,int accent,boolean recognitionAvailable){
        this(host,key,resolver,(view,settings)->advanced.run(),foreground,secondary,accent,recognitionAvailable);
    }
    InlineTranscriptView(Activity host,String key,Resolver resolver,java.util.function.BiConsumer<InlineTranscriptView,Boolean> advanced,int foreground,int secondary,int accent,boolean recognitionAvailable){
        super(host);this.host=host;this.key=key;this.resolver=resolver;this.advanced=advanced;
        this.recognitionAvailable=recognitionAvailable;
        setOrientation(VERTICAL);
        toolbar=new LinearLayout(host);toolbar.setOrientation(HORIZONTAL);toolbar.setGravity(Gravity.CENTER_VERTICAL);
        addView(toolbar,new LayoutParams(-1,-2));
        toggle=label("Аа · Расшифровать",12,accent);toggle.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        toggle.setMinHeight(dp(44));toggle.setContentDescription("Расшифровать звук локально");
        toolbar.addView(toggle,new LayoutParams(0,-2,1));toggle.setOnClickListener(v->clicked());
        more=label("⋯",22,accent);more.setGravity(Gravity.CENTER);
        more.setMinHeight(dp(44));more.setContentDescription("Действия с расшифровкой");
        toolbar.addView(more,new LayoutParams(dp(44),-2));
        more.setVisibility(GONE);more.setOnClickListener(v->showActions());
        toggle.setOnLongClickListener(v->{if(!busy&&(recognitionAvailable||!cached.isEmpty()))openAdvanced();return true;});
        details=new LinearLayout(host);details.setOrientation(VERTICAL);
        details.setPadding(dp(5),0,dp(5),dp(4));addView(details,new LayoutParams(-1,-2));
        body=label("",15,foreground);body.setTextIsSelectable(true);body.setLineSpacing(dp(2),1f);
        details.addView(body,new LayoutParams(-1,-2));
        provenance=label("Автоматическая расшифровка",11,secondary);
        details.addView(provenance,new LayoutParams(-1,-2));
        details.setVisibility(GONE);
        render();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String value,int sp,int color){
        TextView t=new TextView(host);t.setText(value);t.setTextSize(sp);t.setTextColor(color);
        t.setPadding(dp(4),dp(3),dp(4),dp(3));return t;
    }
    private boolean current(int token){return token==generation&&isAttachedToWindow()&&!host.isFinishing()&&!host.isDestroyed();}
    private void clicked(){
        if(busy){cancel();return;}
        if(!cached.isEmpty()){expanded=!expanded;render();return;}
        busy=true;int token=++generation;render();toggle.setText("Проверяю текст…");
        READS.execute(()->{
            TranscriptStore.Entry entry=null;String error=null;
            try(TranscriptStore store=new TranscriptStore(host.getApplicationContext())){entry=store.get(key);}
            catch(RuntimeException failure){error="Не удалось прочитать сохранённый текст";}
            final TranscriptStore.Entry result=entry;final String failed=error;
            host.runOnUiThread(()->{
                if(!current(token))return;
                if(failed!=null){fail(failed);return;}
                if(result!=null){corrected=result.corrected;show(result.text);return;}
                if(!recognitionAvailable){
                    busy=false;render();
                    android.widget.Toast.makeText(host,"Сохранённого текста нет. Движок распознавания не входит в эту сборку.",android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                chooseSource(token);
            });
        });
    }
    private void chooseSource(int token){
        READS.execute(()->{
            SpeechModelFiles.Spec selected=null;
            String requested=null;
            try(SpeechSettingsStore settings=new SpeechSettingsStore(host.getApplicationContext())){
                SpeechSettingsStore.Snapshot snapshot=settings.read();
                requested=snapshot.language;
                selected=SpeechModelFiles.initialSelection(host,snapshot.model,requested);
            }catch(RuntimeException failure){
                host.runOnUiThread(()->{if(current(token))fail("Не удалось прочитать настройки распознавания");});
                return;
            }
            final SpeechModelFiles.Spec spec=selected;
            final String language=SpeechLanguagePolicy.effective(spec.key,requested);
            host.runOnUiThread(()->{if(current(token))chooseSelectedSource(token,spec,language);});
        });
    }
    private void chooseSelectedSource(int token,SpeechModelFiles.Spec spec,String language){
        final String model=spec.key;
        if(SpeechModelFiles.present(host.getNoBackupFilesDir(),spec)){resolve(token,model,language,false);return;}
        busy=false;render();
        new FontDialog.Builder(host).setTitle("Скачать "+spec.label+"?")
            .setMessage("Модель нужна только один раз. После загрузки распознавание работает офлайн; аудио не отправляется на сервер. Другую модель и язык можно выбрать в настройках.")
            .setNeutralButton("Настройки",(dialog,which)->{
                if(current(token)&&!busy)openAdvanced(true);
            })
            .setNegativeButton("Отмена",null).setPositiveButton("Скачать",(dialog,which)->{
                if(!current(token)||busy)return;busy=true;render();resolve(token,model,language,true);
            }).show();
    }
    private void resolve(int token,String model,String language,boolean install){
        toggle.setText("Открываю звук… · отмена");
        final SpeechConnectionGate gate=new SpeechConnectionGate();
        requestGate=gate;
        deadline.arm(CONNECTION_TIMEOUT_MS,()->{if(active(token,gate)&&gate.expire(SpeechConnectionGate.Phase.RESOLVING))fail("Не удалось открыть оригинал аудио");});
        try{
            resolver.resolve(uri->host.runOnUiThread(()->{
                if(!active(token,gate))return;
                if(uri==null){
                    if(gate.expire(SpeechConnectionGate.Phase.RESOLVING))fail("Оригинал аудио недоступен");
                    return;
                }
                if(gate.beginBinding())bind(token,gate,uri,model,language,install);
            }),()->host.runOnUiThread(()->{
                if(active(token,gate)&&gate.expire(SpeechConnectionGate.Phase.RESOLVING))fail("Оригинал аудио недоступен");
            }));
        }catch(RuntimeException error){
            if(active(token,gate)&&gate.expire(SpeechConnectionGate.Phase.RESOLVING))fail("Не удалось открыть оригинал аудио");
        }
    }
    private boolean active(int token,SpeechConnectionGate gate){
        return current(token)&&busy&&requestGate==gate;
    }
    private void bind(int token,SpeechConnectionGate gate,Uri uri,String model,String language,boolean install){
        toggle.setText("Подключаю движок… · отмена");
        deadline.arm(CONNECTION_TIMEOUT_MS,()->{if(active(token,gate)&&gate.expire(SpeechConnectionGate.Phase.BINDING))fail("Движок не ответил при подключении. Попробуй снова.");});
        final Messenger reply=new Messenger(new Handler(Looper.getMainLooper(),msg->{
            if(!active(token,gate)||!gate.canReceive())return true;
            String value=msg.getData().getString("value","");
            if(msg.what==InlineSpeechService.ACCEPTED){
                if(gate.accepted()){deadline.clear();toggle.setText(value+" · отмена");}
            }
            else if(msg.what==InlineSpeechService.PROGRESS&&gate.isConnected()){toggle.setText(value+" · отмена");}
            else if(msg.what==InlineSpeechService.DONE&&gate.isConnected()){release(false);corrected=msg.getData().getBoolean("corrected");show(value);}
            else if(msg.what==InlineSpeechService.REPAIR_REQUIRED){
                release(false);fail(value);
                if(!install)offerRepair(model,language);
            }
            else if(msg.what==InlineSpeechService.ERROR){release(false);fail(value);}
            return true;
        }));
        replyChannel=reply;
        connection=new ServiceConnection(){
            @Override public void onServiceConnected(ComponentName name,IBinder binder){
                if(!active(token,gate)||!gate.connected())return;
                remote=new Messenger(binder);
                Message request=Message.obtain(null,InlineSpeechService.START);
                Bundle data=new Bundle();data.putString("key",key);data.putString("uri",uri.toString());
                data.putString("model",model);data.putString("language",language);data.putBoolean("install",install);
                request.setData(data);request.replyTo=reply;
                toggle.setText("Запускаю распознавание… · отмена");
                deadline.arm(CONNECTION_TIMEOUT_MS,()->{
                    if(active(token,gate)&&gate.expire(SpeechConnectionGate.Phase.AWAITING_START))
                        fail("Движок не подтвердил запуск. Попробуй снова.");
                });
                try{remote.send(request);}catch(RemoteException error){release(false);fail("Движок недоступен");}
            }
            @Override public void onServiceDisconnected(ComponentName name){if(active(token,gate)){release(false);fail("Движок остановился");}}
            @Override public void onBindingDied(ComponentName name){onServiceDisconnected(name);}
            @Override public void onNullBinding(ComponentName name){onServiceDisconnected(name);}
        };
        try{
            if(!host.bindService(new Intent(host,InlineSpeechService.class),connection,Context.BIND_AUTO_CREATE)){
                connection=null;fail("Не удалось запустить распознавание");
            }
        }catch(RuntimeException error){connection=null;fail("Не удалось запустить распознавание");}
    }
    private void offerRepair(String model,String language){
        final int token=generation;
        new FontDialog.Builder(host).setTitle("Восстановить модель?")
            .setMessage("Проверим файлы выбранной модели и скачаем недостающие или повреждённые. Сохранённые расшифровки не изменятся.")
            .setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(dialog,which)->{
                if(!current(token)||busy)return;
                busy=true;render();resolve(++generation,model,language,true);
            }).show();
    }
    private void release(boolean stop){
        deadline.clear();
        if(requestGate!=null){requestGate.close();requestGate=null;}
        if(stop&&remote!=null)try{Message m=Message.obtain(null,InlineSpeechService.CANCEL);m.replyTo=replyChannel;remote.send(m);}catch(RemoteException ignored){}
        remote=null;replyChannel=null;
        if(connection!=null){ServiceConnection c=connection;connection=null;try{host.unbindService(c);}catch(IllegalArgumentException ignored){}}
    }
    private void cancel(){generation++;release(true);busy=false;render();}
    private void fail(String error){generation++;release(true);busy=false;toggle.setText("Аа · Повторить");toggle.setContentDescription("Повторить расшифровку");
        android.widget.Toast.makeText(host,error==null?"Ошибка распознавания":error,android.widget.Toast.LENGTH_LONG).show();}
    private void show(String value){
        busy=false;
        if(value==null||value.trim().isEmpty()){fail("Речь не распознана");return;}
        cached=value;body.setText(TranscriptDisplay.inline(cached,corrected));expanded=true;render();
    }
    private void render(){
        details.setVisibility(expanded&&!cached.isEmpty()?VISIBLE:GONE);
        more.setVisibility(expanded&&!cached.isEmpty()&&!busy?VISIBLE:GONE);
        provenance.setText(corrected?"Текст с ручными исправлениями":"Автоматическая расшифровка");
        toggle.setText(busy?"Распознаю… · отмена":cached.isEmpty()?(recognitionAvailable?"Аа · Расшифровать":"Аа · Сохранённый текст"):expanded?"Аа · Скрыть текст":"Аа · Показать текст");
        toggle.setContentDescription(busy?"Отменить распознавание":cached.isEmpty()?(recognitionAvailable?"Расшифровать звук локально":"Проверить сохранённую расшифровку"):expanded?"Скрыть расшифровку":"Показать сохранённую расшифровку");
    }
    private void showActions(){
        if(busy||cached.isEmpty())return;
        android.widget.PopupMenu menu=new android.widget.PopupMenu(host,more);
        menu.getMenu().add(0,1,0,"Скопировать весь текст");
        menu.getMenu().add(0,2,1,"Заметки, конспект и настройки");
        menu.setOnMenuItemClickListener(item->{
            if(item.getItemId()==1){
                boolean copied=TranscriptClipboard.copy(host,cached);
                if(!copied||Build.VERSION.SDK_INT<33)android.widget.Toast.makeText(host,copied?"Текст скопирован":"Не удалось скопировать текст",android.widget.Toast.LENGTH_SHORT).show();
                return true;
            }
            if(item.getItemId()==2){openAdvanced();return true;}
            return false;
        });menu.show();
    }
    private void openAdvanced(){openAdvanced(false);}
    private void openAdvanced(boolean settings){advanced.accept(this,settings);}
    /** Called when the actual transcript activity returns, not on transient dialog focus. */
    void refreshSavedTranscript(){
        if(busy||!isAttachedToWindow()||host.isFinishing()||host.isDestroyed())return;
        final int token=++generation;
        READS.execute(()->{
            TranscriptStore.Entry entry=null;
            try(TranscriptStore store=new TranscriptStore(host.getApplicationContext())){entry=store.get(key);}catch(RuntimeException ignored){}
            final TranscriptStore.Entry result=entry;
            host.runOnUiThread(()->{
                if(!current(token)||busy||result==null)return;
                cached=result.text;corrected=result.corrected;body.setText(TranscriptDisplay.inline(cached,corrected));render();
            });
        });
    }
    @Override protected void onDetachedFromWindow(){cancel();super.onDetachedFromWindow();}
}
