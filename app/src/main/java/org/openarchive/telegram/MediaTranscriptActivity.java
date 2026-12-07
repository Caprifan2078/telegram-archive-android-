package org.openarchive.telegram;

import android.app.Activity;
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
    static final AtomicBoolean ENGINE_BUSY=new AtomicBoolean();
    private static final String ACTION_OPEN_SETTINGS="org.openarchive.telegram.OPEN_SPEECH_SETTINGS";
    static Intent directSettings(Intent intent){
        return intent.setAction(ACTION_OPEN_SETTINGS).putExtra("open_speech_settings",true);
    }
    private static boolean directSettingsRequested(Intent intent){
        return ACTION_OPEN_SETTINGS.equals(intent.getAction())||intent.getBooleanExtra("open_speech_settings",false);
    }
    private ViewerPalette palette;
    private Button modelButton,languageButton,download,recognize,stop,save,analyst,copy,edit;
    private TextView status,result,resultHeading;
    private LinearLayout settingsPanel,actionPanel;
    private Button settingsToggle;
    private ProgressBar taskProgress;
    private boolean settingsOpen, saving, manuallyEdited;
    private final TranscriptEditExitGate editExit=new TranscriptEditExitGate();
    private String resultModel="",resultLanguage="";
    private String archive,kind,path,transcriptKey,language="ru",transcript="";
    private long message,attachment;
    private Uri source;
    private SpeechModelFiles.Spec spec=SpeechModelFiles.BASE;
    private String preferredModel; // null means automatic selection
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
        // Direct entry expands a fresh workspace. A recreated activity restores
        // the user's most recent expanded/collapsed state.
        boolean direct=directSettingsRequested(args);
        settingsOpen=state!=null?state.getBoolean("speech_settings_open",direct):direct;
        android.util.Log.d("SpeechSettingsEntry","direct="+direct+" restored="+(state!=null)+" expanded="+settingsOpen);
        kind=args.getStringExtra("kind");path=args.getStringExtra("path");transcriptKey=args.getStringExtra("transcript_key");
        message=args.getLongExtra("message",-1);attachment=args.getLongExtra("attachment",-1);
        try{
            if((source==null&&!TranscriptStore.valid(transcriptKey))||message<=0||attachment<=0||!getDatabasePath(DeepChatContext.dbName(archive)).isFile()){finish();return;}
        }catch(IllegalArgumentException invalid){finish();return;}
        try(SpeechSettingsStore settings=new SpeechSettingsStore(this)){
            SpeechSettingsStore.Snapshot snapshot=settings.read();
            language=snapshot.language;
            preferredModel=snapshot.model;
            spec=SpeechModelFiles.initialSelection(this,preferredModel,language);
        }catch(RuntimeException failure){
            Toast.makeText(this,"Не удалось открыть настройки распознавания",Toast.LENGTH_LONG).show();
            finish();return;
        }
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14),dp(12),dp(14),dp(20));body.setBackgroundColor(palette.background);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(body);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets safe=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());scroll.setPadding(safe.left,safe.top,safe.right,safe.bottom);}
            else scroll.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });scroll.requestApplyInsets();
        TextView heading=text("Расшифровка медиа",23);heading.setTypeface(null,android.graphics.Typeface.BOLD);body.addView(heading);
        body.addView(text("Сообщение #"+message+" · звук обрабатывается только на устройстве",13));
        if("audio".equals(kind))body.addView(text("Речь и вокал в музыке могут распознаваться неточно; инструментальная музыка не превращается в текст.",13));
        body.addView(text("До 15 минут · офлайн · временные отметки приблизительные",13));
        recognize=button("Распознать звук");body.addView(recognize);
        ViewerUi.styleButton(recognize,palette.chip,palette.accent,palette.light);
        settingsToggle=button("");body.addView(settingsToggle);
        settingsPanel=new LinearLayout(this);settingsPanel.setOrientation(LinearLayout.VERTICAL);
        settingsPanel.setPadding(dp(8),dp(6),dp(8),dp(8));
        settingsPanel.setBackground(ViewerUi.surface(this,palette.surface,ViewerUi.CARD,palette.light,false));body.addView(settingsPanel);
        settingsToggle.setOnClickListener(v->{settingsOpen=!settingsOpen;refresh();});
        modelButton=button("");settingsPanel.addView(modelButton);
        languageButton=button(SpeechLanguagePolicy.label(spec.key,language));settingsPanel.addView(languageButton);
        settingsPanel.addView(text("GigaAM v3 — быстрый вариант для русского. v4 экспериментальная: точнее на короткой чистой речи, но не всегда на длинной или шумной. Для других языков выбери Whisper. Модели скачиваются отдельно.",13));
        modelButton.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Модель распознавания")
            .setSingleChoiceItems(new String[]{"Автоматически (по языку и памяти)","Whisper Tiny · ~104 МБ","Whisper Base · ~161 МБ","GigaAM v3 · русский · быстрый","GigaAM v4 · русский · эксперимент · ~247 МБ"},preferredModel==null?0:spec==SpeechModelFiles.TINY?1:spec==SpeechModelFiles.BASE?2:spec==SpeechModelFiles.GIGA?3:4,(d,n)->{
                String chosen=n==0?null:n==1?SpeechModelFiles.TINY.key:n==2?SpeechModelFiles.BASE.key:n==3?SpeechModelFiles.GIGA.key:SpeechModelFiles.GIGA4.key;
                try(SpeechSettingsStore settings=new SpeechSettingsStore(this)){
                    SpeechModelFiles.Spec resolved=SpeechModelFiles.initialSelection(this,chosen,language);
                    settings.setModel(chosen);preferredModel=chosen;spec=resolved;
                }catch(RuntimeException failure){status.setText("Не удалось сохранить модель. Предыдущий выбор сохранён.");}
                d.dismiss();refresh();
            }).setNegativeButton("Отмена",null).show());
        languageButton.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Язык речи")
            .setSingleChoiceItems(new String[]{"Русский","Английский","Определять автоматически"},SpeechLanguagePolicy.choice(language),(d,n)->{
                String chosen=SpeechLanguagePolicy.fromChoice(n);
                try(SpeechSettingsStore settings=new SpeechSettingsStore(this)){
                    SpeechModelFiles.Spec resolved=SpeechModelFiles.initialSelection(this,preferredModel,chosen);
                    settings.setLanguage(chosen);language=chosen;spec=resolved;
                }catch(RuntimeException failure){status.setText("Не удалось сохранить язык. Предыдущий выбор сохранён.");}
                d.dismiss();refresh();
            }).setNegativeButton("Отмена",null).show());
        download=button("Скачать / проверить модель");settingsPanel.addView(download);
        taskProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        taskProgress.setIndeterminate(true);
        taskProgress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(palette.accent));
        body.addView(taskProgress,new LinearLayout.LayoutParams(-1,dp(5)));
        stop=button("Отменить");body.addView(stop);stop.setOnClickListener(v->{cancel.set(true);stop.setEnabled(false);status.setText("Отмена запрошена…");});
        status=text("",13);body.addView(status);
        resultHeading=text("",14);body.addView(resultHeading);
        result=text("",16);result.setTextIsSelectable(true);result.setLineSpacing(dp(3),1f);
        result.setPadding(dp(12),dp(10),dp(12),dp(10));
        result.setBackground(ViewerUi.surface(this,palette.surface,ViewerUi.CARD,palette.light,false));body.addView(result);
        actionPanel=new LinearLayout(this);actionPanel.setOrientation(LinearLayout.VERTICAL);body.addView(actionPanel);
        analyst=button("Сделать конспект");actionPanel.addView(analyst);
        ViewerUi.styleButton(analyst,palette.chip,palette.accent,palette.light);
        edit=button("Уточнить текст");actionPanel.addView(edit);
        edit.setOnClickListener(v->editTranscript());
        LinearLayout secondary=new LinearLayout(this);secondary.setOrientation(LinearLayout.HORIZONTAL);actionPanel.addView(secondary);
        copy=button("Копировать");secondary.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        save=button("В заметки");secondary.addView(save,new LinearLayout.LayoutParams(0,-2,1));
        copy.setOnClickListener(v->{
            boolean copied=TranscriptClipboard.copy(this,transcript);
            status.setText(copied?"Текст скопирован":"Не удалось скопировать текст");
        });
        save.setOnClickListener(v->saveNote());
        analyst.setOnClickListener(v->{
            if(busy||transcript.isEmpty())return;
            Intent intent=new Intent(this,DeepAnalystActivity.class).putExtra("archive",archive)
                .putExtra("speech_transcript",transcript).putExtra("speech_message",message)
                .putExtra("speech_attachment",attachment).putExtra("speech_corrected",manuallyEdited);
            startActivityForResult(intent,119);
        });
        download.setOnClickListener(v->confirmDownload(false));
        recognize.setOnClickListener(v->requestRecognition());
        refresh();
        if(TranscriptStore.valid(transcriptKey)){
            busy=true;refresh();
            worker.execute(()->{
                TranscriptStore.Entry existing=null;
                try(TranscriptStore store=new TranscriptStore(this)){existing=store.get(transcriptKey);}
                catch(RuntimeException ignored){}
                final TranscriptStore.Entry entry=existing;
                runOnUiThread(()->{
                    if(closed)return;busy=false;
                    if(entry!=null){
                        transcript=entry.text;resultModel=entry.model;resultLanguage=entry.language;manuallyEdited=entry.corrected;
                        result.setText(transcript);status.setText("Сохранённая расшифровка открыта без запуска ИИ.");
                    }
                    if(source==null&&entry==null)status.setText("Оригинал аудио недоступен. Сохранённой расшифровки нет.");
                    refresh();
                });
            });
        }
        if(!runtimeAvailable())status.setText("Эта сборка не содержит локального движка распознавания.");
        FontStyler.bind(this);
    }
    private boolean runtimeAvailable(){
        try{Class.forName("org.openarchive.telegram.LocalSpeechRuntime",false,getClassLoader());return true;}
        catch(ClassNotFoundException|LinkageError unavailable){return false;}
    }
    private void refresh(){
        boolean available=runtimeAvailable();
        modelButton.setText((preferredModel==null?"Автоматически · ":"")+spec.label+(SpeechModelFiles.present(getNoBackupFilesDir(),spec)?" · установлен":" · не скачан"));
        modelButton.setEnabled(!busy);languageButton.setEnabled(!busy&&(preferredModel==null||!SpeechLanguagePolicy.russianOnly(spec.key)));
        languageButton.setText(SpeechLanguagePolicy.label(preferredModel==null?"auto":spec.key,language));
        settingsToggle.setText("Настройки · "+(preferredModel==null?"авто → ":"")+spec.key+" · "+SpeechLanguagePolicy.shortLabel(spec.key,language)+(settingsOpen?"  ▾":"  ›"));
        settingsPanel.setVisibility(settingsOpen?android.view.View.VISIBLE:android.view.View.GONE);
        download.setEnabled(!busy&&available);recognize.setEnabled(!busy&&available&&source!=null);
        recognize.setText(transcript.isEmpty()?"Распознать звук":"Распознать заново");
        recognize.setVisibility(source==null?android.view.View.GONE:android.view.View.VISIBLE);
        taskProgress.setVisibility(busy?android.view.View.VISIBLE:android.view.View.GONE);
        stop.setVisibility(busy&&!saving?android.view.View.VISIBLE:android.view.View.GONE);stop.setEnabled(busy&&!saving&&!cancel.get());
        boolean hasText=!transcript.isEmpty(),ready=!busy&&hasText;
        int visibility=hasText?android.view.View.VISIBLE:android.view.View.GONE;
        resultHeading.setVisibility(visibility);result.setVisibility(visibility);
        resultHeading.setText((manuallyEdited?"Исправлено вручную":"Автоматическая расшифровка")+" · "+resultModel+" · "+resultLanguage+" · проверь по оригиналу");
        actionPanel.setVisibility(visibility);
        for(Button b:new Button[]{copy,save,analyst,edit})b.setEnabled(ready);
        recognize.setEnabled(!busy&&available&&source!=null&&!editExit.unsaved());
        edit.setText(editExit.unsaved()&&!busy?"Повторить сохранение / уточнить":"Уточнить текст");
        save.setText(saved?"Сохранено":"В заметки");save.setEnabled(ready&&!saved&&!editExit.unsaved());
        analyst.setEnabled(ready&&!editExit.unsaved());
    }
    private void requestRecognition(){
        if(busy||closed)return;
        if(manuallyEdited){
            final TranscriptStore.Entry approved=new TranscriptStore.Entry(transcript,resultModel,resultLanguage,true);
            new FontDialog.Builder(this).setTitle("Заменить исправленный текст?")
                .setMessage("Новая автоматическая расшифровка заменит ручные исправления только при успешном распознавании. Можно отменить и сохранить текущий текст.")
                .setNegativeButton("Отмена",null).setPositiveButton("Распознать заново",(d,n)->beginRecognition(approved)).show();
        }else beginRecognition(null);
    }
    private void beginRecognition(TranscriptStore.Entry approved){
        if(busy||closed)return;
        if(SpeechModelFiles.present(getNoBackupFilesDir(),spec))runTask(false,true,approved);else confirmDownload(true,approved);
    }
    private void confirmDownload(boolean thenRecognize){confirmDownload(thenRecognize,null);}
    private void confirmDownload(boolean thenRecognize,TranscriptStore.Entry approved){
        if(busy)return;
        new FontDialog.Builder(this).setTitle("Скачать "+spec.label+"?")
            .setMessage("Будут скачаны только публичные файлы модели с проверкой SHA-256. Лучше использовать Wi-Fi. Звуковая запись никуда не отправляется.")
            .setNegativeButton("Отмена",null).setPositiveButton("Скачать",(d,n)->runTask(true,thenRecognize,approved)).show();
    }
    private void runTask(boolean install,boolean transcribe,TranscriptStore.Entry approved){
        if(busy||closed||!runtimeAvailable()||(transcribe&&source==null))return;
        if(!ENGINE_BUSY.compareAndSet(false,true)){status.setText("Предыдущая операция ещё завершается.");return;}
        final SpeechModelFiles.Spec selected=spec;final String selectedLanguage=SpeechLanguagePolicy.effective(selected.key,language);
        busy=true;cancel.set(false);status.setText(install?"Проверяю модель…":"Проверяю файлы и декодирую звук…");refresh();
        // Keep the last successful result until a replacement has succeeded.
        // Cancellation, model failure, or silence must not destroy useful text.
        worker.execute(()->{
            String output=null,error=null;boolean repair=false;
            Consumer<String> progress=value->runOnUiThread(()->{if(!closed&&busy&&!cancel.get())status.setText(value);});
            try{
                SpeechModelFiles.cancelled(cancel);
                if(transcribe)SpeechPreflight.require(this,selected);
                if(install)SpeechModelFiles.install(getNoBackupFilesDir(),selected,cancel,progress);
                if(transcribe){
                    SpeechModelFiles.cancelled(cancel);
                    SpeechPreflight.require(this,selected);
                    output=(String)Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class)
                        .invoke(null,this,source,selected.key,selectedLanguage,cancel,progress);
                }
                SpeechModelFiles.cancelled(cancel);
                if(transcribe&&output!=null&&!output.trim().isEmpty()&&TranscriptStore.valid(transcriptKey)){
                    try(TranscriptStore store=new TranscriptStore(this)){
                        if(!store.putAutomatic(transcriptKey,new TranscriptStore.Entry(output.trim(),selected.key,selectedLanguage,false),approved))
                            throw new IOException("Ручные исправления изменились. Открой расшифровку заново; сохранённый текст не заменён.");
                    }
                }
            }catch(Exception|LinkageError|OutOfMemoryError problem){
                Throwable cause=problem instanceof InvocationTargetException&&problem.getCause()!=null?problem.getCause():problem;
                repair=!install&&!cancel.get()&&cause instanceof SpeechModelFiles.RepairRequired;
                error=cancel.get()?"Операция отменена.":cause instanceof IOException&&cause.getMessage()!=null?cause.getMessage():"Не удалось выполнить распознавание: проверь формат, модель и память.";
            }finally{ENGINE_BUSY.set(false);}
            final String decoded=output,failed=error;final boolean needsRepair=repair;
            runOnUiThread(()->{
                if(closed)return;busy=false;
                if(cancel.get()){status.setText("Операция отменена.");refresh();return;}
                if(failed!=null){
                    status.setText(failed);refresh();
                    if(needsRepair)new FontDialog.Builder(this).setTitle("Восстановить модель?")
                        .setMessage("Проверим файлы выбранной модели и скачаем повреждённые или недостающие. Предыдущий текст сохранён.")
                        .setNegativeButton("Отмена",null).setPositiveButton("Восстановить",(d,n)->{
                            if(!busy&&!closed&&spec==selected)runTask(true,transcribe,approved);
                        }).show();
                    return;
                }
                if(transcribe){
                    String replacement=decoded==null?"":decoded.trim();
                    if(replacement.isEmpty()){
                        status.setText(transcript.isEmpty()?"Речь не распознана.":"Речь не распознана. Предыдущий текст сохранён.");
                    }else{
                        saved=saved&&transcript.equals(replacement)&&selected.key.equals(resultModel)&&selectedLanguage.equals(resultLanguage);
                        if(manuallyEdited)saved=false;
                        transcript=replacement;resultModel=selected.key;resultLanguage=selectedLanguage;manuallyEdited=false;
                        result.setText(transcript);status.setText("Автоматическая расшифровка готова.");
                    }
                }else status.setText("Модель установлена, SHA-256 совпал.");
                refresh();
            });
        });
    }
    private void editTranscript(){
        if(busy||transcript.isEmpty())return;
        EditText editor=new EditText(this);
        ViewerUi.styleInput(editor,palette);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        editor.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(TranscriptSummary.MAX_CHARS)});
        editor.setMinLines(4);editor.setMaxLines(12);editor.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);
        editor.setText(transcript);
        FontDialog.Builder dialog=new FontDialog.Builder(this);
        dialog.setTitle("Уточнить расшифровку").setView(editor)
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Применить",(d,n)->applyCorrection(editor.getText().toString(),false));
        if(TranscriptStore.valid(transcriptKey))
            dialog.setNeutralButton("Сохранить и вернуться",(d,n)->applyCorrection(editor.getText().toString(),true));
        dialog.show();
    }
    private void applyCorrection(String raw,boolean returnAfterSave){
        if(busy||closed)return;
        String corrected=raw.trim();
        if(corrected.isEmpty()){status.setText("Пустой текст не заменяет расшифровку.");return;}
        if(corrected.equals(transcript)&&!editExit.unsaved()){
            if(returnAfterSave&&TranscriptStore.valid(transcriptKey))finish();
            return;
        }
        transcript=corrected;manuallyEdited=true;saved=false;result.setText(transcript);
        status.setText("Исправления применены. Оригинальная аудиозапись не изменена.");refresh();
        if(!TranscriptStore.valid(transcriptKey))return;
        final TranscriptStore.Entry entry=new TranscriptStore.Entry(transcript,resultModel,resultLanguage,true);
        editExit.beginWrite();
        if(returnAfterSave)editExit.requestExit();
        busy=true;saving=true;
        status.setText(returnAfterSave?"Сохраняю исправления… Затем вернусь в чат.":"Сохраняю исправления…");
        refresh();
        try{
            worker.execute(()->{
                boolean stored=false;
                try(TranscriptStore store=new TranscriptStore(getApplicationContext())){store.put(transcriptKey,entry);stored=true;}
                catch(RuntimeException ignored){}
                final boolean success=stored;
                runOnUiThread(()->finishCorrection(success));
            });
        }catch(java.util.concurrent.RejectedExecutionException rejected){finishCorrection(false);}
    }
    private void finishCorrection(boolean success){
        if(closed)return;
        boolean closeAfterSave=editExit.completed(success);busy=false;saving=false;refresh();
        status.setText(success?"Исправленный текст сохранён.":"Не удалось сохранить исправления. Повтори сохранение или скопируй текст.");
        if(closeAfterSave)finish();
    }
    private void saveNote(){
        if(busy||saved||transcript.isEmpty())return;
        final String text=(manuallyEdited?"Расшифровка с ручными исправлениями":"Автоматическая расшифровка")+" (не оригинальная цитата) · сообщение #"+message+" · вложение #"+attachment+" · "+resultModel+" · "+resultLanguage+"\n\n"+transcript;
        busy=true;saving=true;cancel.set(false);refresh();
        worker.execute(()->{
            long id=-1;
            try(SavedStore notes=new SavedStore(this)){id=notes.addGeneratedNoteOnce(text,archive,message);}
            catch(Exception ignored){}
            final long stored=id;
            runOnUiThread(()->{if(closed)return;busy=false;saving=false;saved=stored>0;status.setText(saved?"Сохранено в личных заметках.":"Не удалось сохранить заметку.");refresh();});
        });
    }
    @Override public void onBackPressed(){
        switch(editExit.requestExit()){
            case WAIT:
                status.setText("Сохраняю исправления… Затем вернусь в чат.");
                return;
            case CONFIRM_DISCARD:
                new FontDialog.Builder(this).setTitle("Исправления не сохранены")
                    .setMessage("Можно остаться и повторить сохранение. При выходе несохранённые изменения будут потеряны.")
                    .setNegativeButton("Остаться",null)
                    .setPositiveButton("Выйти без сохранения",(d,n)->finish()).show();
                return;
            default:super.onBackPressed();
        }
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request==119&&code==RESULT_OK&&data!=null){setResult(code,data);finish();}
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putBoolean("speech_settings_open",settingsOpen);super.onSaveInstanceState(state);
    }
    @Override protected void onStop(){if(busy&&!saving)cancel.set(true);super.onStop();}
    @Override protected void onDestroy(){closed=true;cancel.set(true);worker.shutdown();super.onDestroy();}
}
