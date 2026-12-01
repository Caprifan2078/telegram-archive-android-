package org.openarchive.telegram;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Private, opt-in transcription screen. Audio never goes to an external provider. */
public final class MediaTranscriptActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancel=new AtomicBoolean();
    private static final AtomicBoolean ENGINE_BUSY=new AtomicBoolean();
    private ViewerPalette palette;
    private Button modelButton,languageButton,download,recognize,stop,save,analyst,copy;
    private TextView status,result;
    private String archive,kind,path,language="ru",transcript="";
    private long message,attachment;
    private Uri source;
    private SpeechModelFiles.Spec spec=SpeechModelFiles.BASE;
    private boolean busy,closed,saved;
    private int dp(int value){return ViewerUi.dp(this,value);}
    private TextView text(String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(size<=13?palette.muted:palette.text);
        t.setPadding(dp(4),dp(6),dp(4),dp(6));return t;
    }
    private Button button(String value){
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);
        ViewerUi.styleButton(b,palette.raised,palette.text,palette.light);return b;
    }
    @Override public void onCreate(Bundle state){
        ViewerUi.applyActivityTheme(this);super.onCreate(state);palette=ViewerUi.palette(this);ViewerUi.systemBars(this,palette);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        Intent args=getIntent();source=args.getData();archive=args.getStringExtra("archive");
        kind=args.getStringExtra("kind");path=args.getStringExtra("path");
        message=args.getLongExtra("message",-1);attachment=args.getLongExtra("attachment",-1);
        try{
            if(source==null||message<=0||attachment<=0||!getDatabasePath(DeepChatContext.dbName(archive)).isFile()){finish();return;}
        }catch(IllegalArgumentException invalid){finish();return;}
        android.content.SharedPreferences prefs=getSharedPreferences("speech_settings",MODE_PRIVATE);
        spec="tiny".equals(prefs.getString("model","base"))?SpeechModelFiles.TINY:SpeechModelFiles.BASE;
        language="auto".equals(prefs.getString("language","ru"))?"auto":"ru";
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14),dp(12),dp(14),dp(20));body.setBackgroundColor(palette.background);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(body);setContentView(scroll);
        TextView heading=text("Расшифровка медиа",23);heading.setTypeface(null,android.graphics.Typeface.BOLD);body.addView(heading);
        body.addView(text("Сообщение #"+message+" · звук обрабатывается только на устройстве",13));
        if("audio".equals(kind))body.addView(text("Речь и вокал в музыке могут распознаваться неточно; инструментальная музыка не превращается в текст.",13));
        body.addView(text("До 15 минут на запись. Время в тексте — начало приблизительного 20-секундного блока; слова на границах могут теряться.",13));
        modelButton=button("");body.addView(modelButton);
        languageButton=button(language.equals("ru")?"Язык: русский":"Язык: автоматически");body.addView(languageButton);
        modelButton.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Модель распознавания")
            .setSingleChoiceItems(new String[]{"Tiny INT8 · быстрее · ~104 МБ","Base INT8 · качественнее · ~161 МБ"},spec==SpeechModelFiles.TINY?0:1,(d,n)->{
                spec=n==0?SpeechModelFiles.TINY:SpeechModelFiles.BASE;
                prefs.edit().putString("model",spec.key).apply();d.dismiss();refresh();
            }).setNegativeButton("Отмена",null).show());
        languageButton.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Язык речи")
            .setSingleChoiceItems(new String[]{"Русский","Определять автоматически"},language.equals("ru")?0:1,(d,n)->{
                language=n==0?"ru":"auto";prefs.edit().putString("language",language).apply();
                languageButton.setText(n==0?"Язык: русский":"Язык: автоматически");d.dismiss();
            }).setNegativeButton("Отмена",null).show());
        download=button("Скачать / проверить модель");body.addView(download);
        recognize=button("Распознать звук");body.addView(recognize);
        ViewerUi.styleButton(recognize,palette.chip,palette.accent,palette.light);
        stop=button("Отменить");body.addView(stop);stop.setOnClickListener(v->{cancel.set(true);stop.setEnabled(false);status.setText("Отмена запрошена…");});
        status=text("",13);body.addView(status);
        result=text("",16);result.setTextIsSelectable(true);body.addView(result);
        copy=button("Скопировать текст");body.addView(copy);
        save=button("Сохранить в заметки со ссылкой");body.addView(save);
        analyst=button("Сделать конспект в локальном ИИ");body.addView(analyst);
        copy.setOnClickListener(v->{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if(clipboard!=null){ClipData data=ClipData.newPlainText("Расшифровка",transcript);
                if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);data.getDescription().setExtras(extras);}
                clipboard.setPrimaryClip(data);}
        });
        save.setOnClickListener(v->saveNote());
        analyst.setOnClickListener(v->{
            if(busy||transcript.isEmpty())return;
            Intent intent=new Intent(this,DeepAnalystActivity.class).putExtra("archive",archive)
                .putExtra("speech_transcript",transcript).putExtra("speech_message",message)
                .putExtra("speech_attachment",attachment);
            startActivityForResult(intent,119);
        });
        download.setOnClickListener(v->confirmDownload(false));
        recognize.setOnClickListener(v->{if(SpeechModelFiles.present(getNoBackupFilesDir(),spec))runTask(false,true);else confirmDownload(true);});
        refresh();
        if(!runtimeAvailable())status.setText("Эта сборка не содержит локального движка распознавания.");
        FontStyler.bind(this);
    }
    private boolean runtimeAvailable(){
        try{Class.forName("org.openarchive.telegram.LocalSpeechRuntime",false,getClassLoader());return true;}
        catch(ClassNotFoundException|LinkageError unavailable){return false;}
    }
    private void refresh(){
        boolean available=runtimeAvailable();
        modelButton.setText(spec.label+(SpeechModelFiles.present(getNoBackupFilesDir(),spec)?" · установлен":" · не скачан"));
        modelButton.setEnabled(!busy);languageButton.setEnabled(!busy);
        download.setEnabled(!busy&&available);recognize.setEnabled(!busy&&available);
        stop.setVisibility(busy?android.view.View.VISIBLE:android.view.View.GONE);stop.setEnabled(busy&&!cancel.get());
        boolean ready=!busy&&!transcript.isEmpty();
        for(Button b:new Button[]{copy,save,analyst}){b.setVisibility(ready?android.view.View.VISIBLE:android.view.View.GONE);b.setEnabled(ready);}
        save.setEnabled(ready&&!saved);
    }
    private void confirmDownload(boolean thenRecognize){
        if(busy)return;
        new FontDialog.Builder(this).setTitle("Скачать "+spec.label+"?")
            .setMessage("Будут скачаны только публичные файлы модели с проверкой SHA-256. Лучше использовать Wi-Fi. Звуковая запись никуда не отправляется.")
            .setNegativeButton("Отмена",null).setPositiveButton("Скачать",(d,n)->runTask(true,thenRecognize)).show();
    }
    private void runTask(boolean install,boolean transcribe){
        if(busy||closed||!runtimeAvailable())return;
        if(!ENGINE_BUSY.compareAndSet(false,true)){status.setText("Предыдущая операция ещё завершается.");return;}
        final SpeechModelFiles.Spec selected=spec;final String selectedLanguage=language;
        busy=true;cancel.set(false);status.setText(install?"Проверяю модель…":"Проверяю файлы и декодирую звук…");refresh();
        if(transcribe){transcript="";saved=false;result.setText("");refresh();}
        worker.execute(()->{
            String output=null,error=null;
            Consumer<String> progress=value->runOnUiThread(()->{if(!closed&&busy&&!cancel.get())status.setText(value);});
            try{
                if(install)SpeechModelFiles.install(getNoBackupFilesDir(),selected,cancel,progress);
                if(transcribe){
                    if(android.os.Build.VERSION.SDK_INT>=29){
                        android.os.PowerManager power=(android.os.PowerManager)getSystemService(POWER_SERVICE);
                        if(power!=null&&power.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)
                            throw new IOException("Телефон перегрет. Дай ему остыть перед распознаванием.");
                    }
                    ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
                    ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                    if(am!=null){am.getMemoryInfo(info);long minimum=selected==SpeechModelFiles.BASE?750L:500L;
                        if(info.lowMemory||info.availMem<minimum*1024*1024)throw new IOException("Недостаточно свободной памяти; закрой другие приложения или выбери Tiny");}
                    output=(String)Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class)
                        .invoke(null,this,source,selected.key,selectedLanguage,cancel,progress);
                }
                SpeechModelFiles.cancelled(cancel);
            }catch(Exception|LinkageError|OutOfMemoryError problem){
                Throwable cause=problem instanceof InvocationTargetException&&problem.getCause()!=null?problem.getCause():problem;
                error=cancel.get()?"Операция отменена.":cause instanceof IOException?cause.getMessage():"Не удалось выполнить распознавание: проверь формат, модель и память.";
            }finally{ENGINE_BUSY.set(false);}
            final String decoded=output,failed=error;
            runOnUiThread(()->{
                if(closed)return;busy=false;
                if(cancel.get()){status.setText("Операция отменена.");refresh();return;}
                if(failed!=null){status.setText(failed);refresh();return;}
                if(transcribe){
                    transcript=decoded==null?"":decoded.trim();
                    result.setText(transcript);
                    status.setText(transcript.isEmpty()?"Речь не распознана.": "Автоматическая расшифровка · проверь её по оригиналу.");
                }else status.setText("Модель установлена, SHA-256 совпал.");
                refresh();
            });
        });
    }
    private void saveNote(){
        if(busy||saved||transcript.isEmpty())return;
        final String text="Автоматическая расшифровка (не оригинальная цитата) · сообщение #"+message+" · вложение #"+attachment+"\n\n"+transcript;
        busy=true;cancel.set(false);refresh();
        worker.execute(()->{
            long id=-1;
            try(SavedStore notes=new SavedStore(this)){id=notes.addQuote(text,archive,message);}
            catch(Exception ignored){}
            final long stored=id;
            runOnUiThread(()->{if(closed)return;busy=false;saved=stored>0;status.setText(saved?"Сохранено в личных заметках.":"Не удалось сохранить заметку.");refresh();});
        });
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request==119&&code==RESULT_OK&&data!=null){setResult(code,data);finish();}
    }
    @Override protected void onStop(){if(busy)cancel.set(true);super.onStop();}
    @Override protected void onDestroy(){closed=true;cancel.set(true);worker.shutdownNow();super.onDestroy();}
}
