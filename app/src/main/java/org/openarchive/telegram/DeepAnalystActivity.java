package org.openarchive.telegram;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.Build;
import android.net.Uri;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Separate process: a native inference crash does not bring down the main Viewer. */
public final class DeepAnalystActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean stopped=new AtomicBoolean();
    private static final AtomicBoolean MODEL_BUSY=AnalystBackgroundService.MODEL_BUSY;
    private final android.os.Handler backgroundUi=new android.os.Handler(android.os.Looper.getMainLooper());
    private AnalystBackgroundService.Job displayedJob;
    private TextView backgroundStatus;
    private ProgressBar backgroundProgress;
    private LinearLayout stageRow;
    private AnalystStageIndicator stageIndicator;
    private TextView stageCaption;
    private boolean activityVisible;
    private Uri visionUri;
    private String speechTranscript;
    private boolean speechCorrected;
    private long speechMessage=-1,speechAttachment=-1;
    private Button speechSummaryAction;
    private boolean visionVideo;
    private long visionMessage=-1;
    private Button visionAction;
    private Button backgroundAction;
    private final Runnable backgroundPoll=new Runnable(){public void run(){
        if(stopped.get()||!activityVisible)return;
        // Use the state actually rendered, not a second read of a concurrently
        // finishing job. A running snapshot must get one more polling turn.
        if(renderBackground())backgroundUi.postDelayed(this,800);
    }};
    private void restartBackgroundPoll(){
        backgroundUi.removeCallbacks(backgroundPoll);
        if(activityVisible&&!stopped.get())backgroundUi.post(backgroundPoll);
    }
    private String archive,compareArchive;
    private boolean relationships;
    private File model;
    private int selectedModel;
    private Button modelSelector;
    private LinearLayout modelCard;
    private ProgressBar progress;
    private boolean downloading;
    private static final String MODEL_PREFS="analyst_model_selection";
    private LinearLayout panel,results;
    private ScrollView pageScroll;
    private TextView status;
    private EditText question;
    private Button install,ask,remove,download,scan,stop,full,modelCheck;
    private final AtomicBoolean taskCancel=new AtomicBoolean();
    private ViewerPalette palette;
    private boolean busy;
    private boolean modelOptionsOpen, advancedOpen;
    private Button modelOptions,advanced,evidenceOnly,historyButton;
    private AnalystSessionHistory sessionHistory;
    private TextView modelState,archiveScope;
    private volatile long archiveChars=-1;
    private boolean autoModel,autoExperimental;
    private int automaticChoice=AnalystAutoModel.NONE;
    private TextView autoState;
    private LinearLayout modelMaintenance,advancedPanel;
    private int dp(int n){return ViewerUi.dp(this,n);}
    private TextView text(String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(size<=12?palette.muted:palette.text);
        t.setPadding(dp(4),dp(5),dp(4),dp(5));t.setLineSpacing(dp(2),1f);
        if(size>=18){t.setTypeface(null,android.graphics.Typeface.BOLD);if(android.os.Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);}
        return t;
    }
    private Button button(String value){Button b=new Button(this);b.setText(value);ViewerUi.styleButton(b,palette.raised,palette.text,palette.light);return b;}
    private boolean runtimeAvailable(){try{Class.forName("org.openarchive.telegram.LocalLlmRuntime",false,getClassLoader());return true;}catch(ClassNotFoundException|LinkageError e){return false;}}
    @Override public void onCreate(Bundle state){
        ViewerUi.applyActivityTheme(this);super.onCreate(state);palette=ViewerUi.palette(this);ViewerUi.systemBars(this,palette);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        archive=getIntent().getStringExtra("archive");
        try{if(!getDatabasePath(DeepChatContext.dbName(archive)).isFile()){finish();return;}}catch(IllegalArgumentException bad){finish();return;}
        compareArchive=getIntent().getStringExtra("compare_archive");
        speechTranscript=getIntent().getStringExtra("speech_transcript");
        speechCorrected=getIntent().getBooleanExtra("speech_corrected",false);
        speechMessage=getIntent().getLongExtra("speech_message",-1);
        speechAttachment=getIntent().getLongExtra("speech_attachment",-1);
        if(speechMessage<=0||speechAttachment<=0||speechTranscript==null||speechTranscript.length()>TranscriptSummary.MAX_CHARS||speechTranscript.trim().isEmpty())
            speechTranscript=null;
        String selectedMedia=getIntent().getStringExtra("vision_uri");
        if(selectedMedia!=null){visionUri=Uri.parse(selectedMedia);visionVideo=getIntent().getBooleanExtra("vision_video",false);visionMessage=getIntent().getLongExtra("vision_message",-1);}
        relationships=getIntent().getBooleanExtra("relationships",false)&&compareArchive==null;
        if(compareArchive!=null){
            try{if(archive.equals(compareArchive)||!getDatabasePath(DeepChatContext.dbName(compareArchive)).isFile()){finish();return;}}
            catch(IllegalArgumentException bad){finish();return;}
        }
        sessionHistory=new AnalystSessionHistory(archive,compareArchive);
        android.content.SharedPreferences prefs=getSharedPreferences(MODEL_PREFS,MODE_PRIVATE);
        selectedModel=AnalystModelCatalog.initialSelection(prefs.getString("selected_key",null),
            prefs.getInt("selected",-1),AnalystModelCatalog.file(getNoBackupFilesDir(),AnalystModelCatalog.CUSTOM).isFile());
        autoModel=prefs.getBoolean("auto_model",!prefs.contains("selected_key")||"gemmae2baltprobe".equals(prefs.getString("selected_key","")));
        autoExperimental=prefs.getBoolean("auto_experimental",false);
        prefs.edit().putString("selected_key",AnalystModelCatalog.key(selectedModel)).apply();
        model=AnalystModelCatalog.file(getNoBackupFilesDir(),selectedModel);
        pageScroll=new ScrollView(this);pageScroll.setFillViewport(true);pageScroll.setFocusableInTouchMode(true);panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(10),dp(16),dp(24));panel.setBackgroundColor(palette.background);pageScroll.addView(panel);setContentView(pageScroll);
        TextView title=text(relationships?"Взаимоотношения":compareArchive==null?"Глубокий анализ":"Сравнение двух переписок",22);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setPadding(0,dp(4),0,dp(4));if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);panel.addView(title);
        panel.addView(text(relationships?"Поступки, взаимность, забота и конфликты. Выводы только по сообщениям, не оценка личности.":compareArchive==null?"Локальный ИИ · быстрый вопрос или полный проход. Ответы могут ошибаться.":"Локальный ИИ · отдельные выборки А и Б. Сравнение по цитатам, не полный проход.",14));
        if(speechTranscript!=null){
            panel.addView(text((speechCorrected?"Получена расшифровка с ручными исправлениями сообщения #":"Получена автоматическая расшифровка сообщения #")+speechMessage+" · "+speechTranscript.length()+" знаков. Это не проверенная цитата.",14));
            speechSummaryAction=button("Составить конспект расшифровки");panel.addView(speechSummaryAction);
            speechSummaryAction.setOnClickListener(v->summarizeSpeech());
            Button showTranscript=button("Показать исходную расшифровку");panel.addView(showTranscript);
            showTranscript.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Автоматическая расшифровка")
                .setMessage(speechTranscript).setPositiveButton("Закрыть",null).show());
        }
        status=text("",13);
        archiveScope=text("Считаю объём текста…",12);archiveScope.setTextColor(palette.muted);
        modelCard=new LinearLayout(this);modelCard.setOrientation(LinearLayout.VERTICAL);
        modelCard.setPadding(dp(12),dp(10),dp(12),dp(12));
        modelCard.setBackground(ViewerUi.surface(this,palette.surface,ViewerUi.CARD,palette.light,false));
        modelCard.addView(text("Локальная модель",15));
        modelSelector=button("");modelSelector.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);
        modelCard.addView(modelSelector);
        autoState=text("",12);autoState.setTextColor(palette.accent);modelCard.addView(autoState);
        modelState=text("",12);modelState.setTextColor(palette.muted);modelCard.addView(modelState);
        download=button("Скачать модель");modelCard.addView(download);
        install=button("Импортировать модель");modelCard.addView(install);
        modelOptions=button("Управление моделью  ›");modelCard.addView(modelOptions);
        modelMaintenance=new LinearLayout(this);modelMaintenance.setOrientation(LinearLayout.VERTICAL);
        modelCard.addView(modelMaintenance);modelMaintenance.setVisibility(android.view.View.GONE);
        remove=button("Удалить выбранную модель");modelMaintenance.addView(remove);
        modelCheck=button("Проверить модель");modelMaintenance.addView(modelCheck);
        modelOptions.setOnClickListener(v->{modelOptionsOpen=!modelOptionsOpen;
            modelMaintenance.setVisibility(modelOptionsOpen?android.view.View.VISIBLE:android.view.View.GONE);
            modelOptions.setText(modelOptionsOpen?"Управление моделью  ▾":"Управление моделью  ›");});
        modelCheck.setOnClickListener(v->checkModel());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(palette.accent));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(palette.raised));
        progress.setVisibility(android.view.View.GONE);modelCard.addView(progress);
        question=new EditText(this);ViewerUi.styleInput(question,palette);question.setHint("Например: найди встреча завтра, сколько сообщений за 2026 год?");
        question.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(360)});
        question.setMaxLines(5);question.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);
        question.setMinHeight(dp(82));question.setPadding(dp(14),dp(12),dp(14),dp(12));
        question.setLineSpacing(dp(2),1f);
        question.setText(getIntent().getStringExtra("question"));LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(-1,-2);qlp.topMargin=dp(12);qlp.bottomMargin=dp(8);panel.addView(question,qlp);
        // Keep the primary background action above asynchronously changing model/scope labels.
        // Its touch target must not move when archive size or model availability is resolved.
        backgroundAction=button("Работать в фоне  ›");panel.addView(backgroundAction);
        panel.addView(status);panel.addView(archiveScope);
        ask=button("Спросить");ViewerUi.styleButton(ask,palette.chip,palette.accent,palette.light);panel.addView(ask);
        Button presets=button(relationships?"80 вопросов об отношениях  ›":"Идеи вопросов  ›");panel.addView(presets);
        presets.setOnClickListener(v->showQuestionLibrary());
        evidenceOnly=button("Найти источники без ИИ");panel.addView(evidenceOnly);
        evidenceOnly.setOnClickListener(v->{String q=question.getText().toString().trim();if(!busy&&!q.isEmpty())findEvidence(q);});
        visionAction=button("Фото и видео · Gemma · экспериментально");
        visionAction.setOnClickListener(v->chooseVision());
        if(visionUri!=null)panel.addView(visionAction);
        if(relationships){Button report=button("Сводка отношений · весь архив");panel.addView(report);report.setOnClickListener(v->{if(!busy)scanRelationships();});}
        question.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){updateAsk();}
            public void afterTextChanged(android.text.Editable s){}
        });
        backgroundStatus=text("",12);backgroundStatus.setVisibility(android.view.View.GONE);panel.addView(backgroundStatus);
        stageRow=new LinearLayout(this);stageRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        stageRow.setPadding(dp(8),dp(3),dp(8),dp(3));stageRow.setBackground(ViewerUi.surface(this,palette.surface,ViewerUi.CONTROL,palette.light,false));
        stageIndicator=new AnalystStageIndicator(this,palette);stageRow.addView(stageIndicator,new LinearLayout.LayoutParams(dp(46),dp(46)));
        stageCaption=text("",13);stageCaption.setTextColor(palette.text);
        stageRow.addView(stageCaption,new LinearLayout.LayoutParams(0,-2,1f));stageRow.setVisibility(android.view.View.GONE);panel.addView(stageRow);
        backgroundProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        backgroundProgress.setMax(100);backgroundProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(palette.accent));
        backgroundProgress.setVisibility(android.view.View.GONE);panel.addView(backgroundProgress,new LinearLayout.LayoutParams(-1,dp(6)));
        backgroundAction.setOnClickListener(v->backgroundMenu());
        stop=button("Отменить операцию");panel.addView(stop);
        results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);results.setPadding(dp(10),dp(8),dp(10),dp(8));results.setBackground(ViewerUi.surface(this,palette.surface,ViewerUi.CARD,palette.light,false));
        // Empty results must not leave an unnecessary visible card or consume space.
        results.setBackground(null);
        results.setOnHierarchyChangeListener(new android.view.ViewGroup.OnHierarchyChangeListener(){
            private void update(){boolean empty=results.getChildCount()==0;if(empty&&results.getBackground()!=null)results.setBackground(null);else if(!empty&&results.getBackground()==null)results.setBackground(ViewerUi.surface(DeepAnalystActivity.this,palette.surface,ViewerUi.CARD,palette.light,false));}
            public void onChildViewAdded(android.view.View parent,android.view.View child){update();}
            public void onChildViewRemoved(android.view.View parent,android.view.View child){update();}
        });panel.addView(results);
        historyButton=button("История анализа");historyButton.setVisibility(android.view.View.GONE);
        panel.addView(historyButton);historyButton.setOnClickListener(v->showSessionHistory());
        LinearLayout.LayoutParams modelParams=new LinearLayout.LayoutParams(-1,-2);modelParams.topMargin=dp(12);modelParams.bottomMargin=dp(8);
        panel.addView(modelCard,modelParams);
        advanced=button("Дополнительный анализ  ›");panel.addView(advanced);
        advancedPanel=new LinearLayout(this);advancedPanel.setOrientation(LinearLayout.VERTICAL);panel.addView(advancedPanel);
        advancedPanel.setVisibility(android.view.View.GONE);
        scan=button("Полный разбор поведения · без ИИ");advancedPanel.addView(scan);
        full=button("Весь чат нейросетью · по блокам");
        // Background work remains reachable above the longer whole-chat action.
        panel.addView(full, panel.indexOfChild(backgroundProgress)+1);
        full.setVisibility(compareArchive==null?android.view.View.VISIBLE:android.view.View.GONE);
        if(visionUri==null)advancedPanel.addView(visionAction);
        advanced.setOnClickListener(v->{advancedOpen=!advancedOpen;
            advancedPanel.setVisibility(advancedOpen?android.view.View.VISIBLE:android.view.View.GONE);
            advanced.setText(advancedOpen?"Дополнительный анализ  ▾":"Дополнительный анализ  ›");});
        if(compareArchive!=null)advanced.setVisibility(android.view.View.GONE);
        FontStyler.bind(this);
        modelSelector.setOnClickListener(v->showModelPicker());
        install.setOnClickListener(v->{Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");startActivityForResult(picker,1);});
        remove.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Удалить только файл модели?").setMessage("Переписки останутся без изменений.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,n)->{if(!busy&&MODEL_BUSY.compareAndSet(false,true)){try{if(model.exists()&&!model.delete())status.setText("Не удалось удалить модель");else refresh();}finally{MODEL_BUSY.set(false);}}else status.setText("Сначала завершите текущую задачу");}).show());
        ask.setOnClickListener(v->analyze());
        scan.setOnClickListener(v->scanBehavior());
        full.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Полный проход нейросети?")
            .setMessage("Весь текст будет прочитан блоками до 10 000 знаков или 256 фрагментов. Каждый блок получит свой конспект, затем модель объединит выводы. На слабой модели блок делится на мелкие порции. Это может занять часы. Можно уйти с экрана или отменить задачу. Проверяй выводы по цитатам.")
            .setNegativeButton("Отмена",null).setPositiveButton("Начать",(d,n)->scanWithModel()).show());
        stop.setOnClickListener(v->{taskCancel.set(true);stop.setEnabled(false);status.setText("Отмена запрошена…");});
        download.setOnClickListener(v->{
            if(selectedModel>=AnalystModelCatalog.CUSTOM)return;
            AnalystModelCatalog.Model spec=AnalystModelCatalog.MODELS[selectedModel];
            new FontDialog.Builder(this).setTitle("Скачать "+spec.label+"?")
                .setMessage(spec.display()+"\nЛучше по Wi-Fi. Публичный файл Hugging Face, проверка SHA-256. Переписка и вопросы не передаются. Совместимость с телефоном и отсутствие отказов модели не гарантируются.")
                .setNegativeButton("Отмена",null).setPositiveButton("Скачать",(d,n)->downloadModel(spec)).show();
        });
        refresh();
        readArchiveScope();
        pageScroll.requestFocus();pageScroll.post(()->{if(displayedJob==null)pageScroll.scrollTo(0,0);});
    }
    private void showQuestionLibrary(){
        if(busy)return;
        final String[][] semantic=relationships?RelationshipQuestions.GROUPS:compareArchive==null?AnalystQuestionLibrary.SINGLE:AnalystQuestionLibrary.DUAL;
        final String[][] exact=compareArchive==null&&!relationships?ChatQuestionAnalyst.PRESETS:new String[0][];
        final java.util.ArrayList<String[]> groups=new java.util.ArrayList<>();
        final java.util.ArrayList<String> labels=new java.util.ArrayList<>();
        for(String[] group:exact){groups.add(group);labels.add("Факты · "+group[0]+" ("+(group.length-1)+")");}
        for(String[] group:semantic){groups.add(group);labels.add("ИИ · "+group[0]+" ("+(group.length-1)+")");}
        new FontDialog.Builder(this).setTitle("Библиотека вопросов")
            .setItems(labels.toArray(new String[0]),(d,which)->{
                if(busy)return;
                String[] group=groups.get(which);
                String[] items=java.util.Arrays.copyOfRange(group,1,group.length);
                new FontDialog.Builder(this).setTitle(group[0]).setItems(items,(dialog,index)->{
                    if(busy)return;
                    String value=items[index];question.setText(value);
                    int term=value.indexOf("«встреча»");
                    if(term>=0){question.requestFocus();question.setSelection(term+1,term+8);}
                    else question.setSelection(question.length());
                }).setNegativeButton("Назад",(dialog,index)->showQuestionLibrary()).show();
            }).setNegativeButton("Закрыть",null).show();
    }
    private AnalystDeviceFit deviceFit(){
        ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(memory);
        return new AnalystDeviceFit(memory.availMem,memory.totalMem,memory.lowMemory);
    }
    private void selectModel(int index){
        if(busy||AnalystBackgroundService.running())return;autoModel=false;
        setSelectedModel(index);getSharedPreferences(MODEL_PREFS,MODE_PRIVATE).edit().putBoolean("auto_model",false).apply();refresh();
    }
    private void setSelectedModel(int index){
        selectedModel=index;model=AnalystModelCatalog.file(getNoBackupFilesDir(),index);
        getSharedPreferences(MODEL_PREFS,MODE_PRIVATE).edit().putString("selected_key",AnalystModelCatalog.key(index)).apply();
    }
    private void setAutomatic(boolean experimental){
        if(busy||AnalystBackgroundService.running())return;
        autoModel=true;autoExperimental=experimental;
        getSharedPreferences(MODEL_PREFS,MODE_PRIVATE).edit().putBoolean("auto_model",true).putBoolean("auto_experimental",experimental).apply();
        applyAutomatic(false);refresh();
    }
    private void applyAutomatic(boolean deep){
        if(!autoModel||busy||AnalystBackgroundService.running()||archiveChars<0)return;
        automaticChoice=AnalystAutoModel.choose(archiveChars,autoExperimental,deep||relationships||compareArchive!=null,deviceFit(),getNoBackupFilesDir());
        if(automaticChoice!=AnalystAutoModel.NONE)setSelectedModel(automaticChoice);
    }
    private void applyWholeArchiveModel(){
        if(!autoModel||busy||AnalystBackgroundService.running()||archiveChars<0)return;
        automaticChoice=AnalystAutoModel.chooseForFull(archiveChars,autoExperimental,deviceFit(),getNoBackupFilesDir());
        if(automaticChoice!=AnalystAutoModel.NONE)setSelectedModel(automaticChoice);
    }
    private boolean autoUnavailable(){return autoModel&&(archiveChars<0||automaticChoice==AnalystAutoModel.NONE);}
    private void showModelPicker(){showModelPicker(0);}
    private void showModelPicker(int mode){
        if(busy)return;
        AnalystDeviceFit fit=deviceFit();
        LinearLayout choices=new LinearLayout(this);choices.setOrientation(LinearLayout.VERTICAL);
        choices.setPadding(dp(14),dp(6),dp(14),dp(12));
        ScrollView scroll=new ScrollView(this);scroll.addView(choices);
        android.app.AlertDialog picker=new FontDialog.Builder(this).setTitle("Выбор модели").setView(scroll).setNegativeButton("Закрыть",null).create();
        choices.addView(text((archiveChars<0?"Объём архива рассчитывается":"В переписке "+AnalystTextScope.number(archiveChars)+" знаков")+"\n"+fit.summary(),13));
        choices.addView(text("Подбор зависит от размера чата и свободной памяти. Большие чаты читаются по частям.",12));
        if(archiveChars>=0)choices.addView(text("Для этого объёма: "+AnalystAutoModel.label(AnalystAutoModel.sizeCandidate(archiveChars)),14));
        Button safeAuto=button((autoModel&&!autoExperimental?"✓ ":"")+"Автоподбор · проверенные модели");choices.addView(safeAuto);
        safeAuto.setOnClickListener(v->{picker.dismiss();setAutomatic(false);});
        Button sizeAuto=button((autoModel&&autoExperimental?"✓ ":"")+"Автоподбор · по размеру чата");choices.addView(sizeAuto);
        sizeAuto.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Лёгкие модели для небольших чатов?")
            .setMessage("До 10 000 знаков — Qwen3 0.6B INT4, до 100 000 — Qwen3 1.7B (экспериментальная), крупнее — Gemma 4 E2B. Обе Qwen могут ошибаться в смысле и авторстве. Все эти модели экспериментальные: строгая проверка точности не пройдена. Если памяти недостаточно, останется поиск без ИИ.")
            .setNegativeButton("Отмена",null).setPositiveButton("Включить",(d,n)->{picker.dismiss();setAutomatic(true);}).show());
        String[] filters={"Основные модели","Подходят по памяти","Экспериментальные","Все модели","Резервные"};
        Button filter=button("Показать: "+filters[mode]+"  ▾");choices.addView(filter);
        filter.setOnClickListener(v->new FontDialog.Builder(this).setTitle("Фильтр моделей").setSingleChoiceItems(filters,mode,(d,n)->{d.dismiss();picker.dismiss();showModelPicker(n);}).show());
        if(mode==2)choices.addView(text("*Сторонние модификации с ослабленными ограничениями; отсутствие отказов и качество не гарантированы.",12));
        String group="";
        int shown=0;
        for(int i:AnalystModelCatalog.filteredPickerOrder(getNoBackupFilesDir(),selectedModel,mode,fit)){
            shown++;
            String nextGroup=customGroup(i);
            if(!group.equals(nextGroup)){group=nextGroup;TextView heading=text(group,14);heading.setTypeface(null,android.graphics.Typeface.BOLD);choices.addView(heading);}
            final int index=i;boolean custom=i==AnalystModelCatalog.CUSTOM,selected=i==selectedModel;
            File file=AnalystModelCatalog.file(getNoBackupFilesDir(),i);
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(10),dp(7),dp(10),dp(7));
            row.setBackground(ViewerUi.control(this,selected?palette.chip:palette.surface,ViewerUi.CARD,palette.light));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);choices.addView(row,lp);
            TextView name=text((selected?"✓  ":"")+(custom?"Своя модель":AnalystModelCatalog.MODELS[i].label),16);
            name.setTypeface(null,android.graphics.Typeface.BOLD);row.addView(name);
            TextView info=text((custom?"Выбрать файл с телефона":AnalystTextScope.size(AnalystModelCatalog.MODELS[i].size))+
                (AnalystModelCatalog.installed(file,i)?" · Скачана":file.exists()?" · Файл неполный":" · Не скачана")+
                "\n"+AnalystAutoModel.range(i)+"\n"+AnalystTextScope.label(i,archiveChars)+"\n"+fit.label(i,file)+"\n"+AnalystTextScope.quality(i),12);info.setTextColor(palette.muted);row.addView(info);
            row.setFocusable(true);row.setContentDescription(name.getText()+". "+info.getText());
            row.setOnClickListener(v->{if(busy)return;picker.dismiss();selectModel(index);});
        }
        if(shown==0)choices.addView(text("Нет моделей, подходящих по текущей оценке. Можно изменить фильтр или использовать поиск без ИИ.",14));
        picker.show();
    }
    private String customGroup(int i){
        if(i==10)return "Gemma · экспериментальная";
        if(i==1)return "Средняя · экспериментальная";
        if(i==8)return "Лёгкая · экспериментальная";
        if(i==2)return "Альтернатива Gemma · экспериментальная";
        if(i==AnalystModelCatalog.CUSTOM)return "Своя модель";
        return "Дополнительные кандидаты";
    }
    private void readArchiveScope(){
        worker.execute(()->{
            try{
                long chars=archiveCharacters(archive);
                if(compareArchive!=null)chars+=archiveCharacters(compareArchive);
                final long count=chars;
                runOnUiThread(()->{if(!stopped.get()){archiveChars=count;archiveScope.setText("Текст переписки: "+AnalystTextScope.number(count)+" знаков · "+AnalystTextScope.number(count==0?0:1+(count-1)/FullChatModelScan.LOGICAL_BLOCK)+" блоков по объёму текста (оценка) · медиа отдельно");if(!busy){applyAutomatic(false);refresh();}}});
            }catch(Exception ignored){runOnUiThread(()->{if(!stopped.get())archiveScope.setText("Объём текста не определён");});}
        });
    }
    private long archiveCharacters(String key){
        try(android.database.sqlite.SQLiteDatabase db=android.database.sqlite.SQLiteDatabase.openDatabase(getDatabasePath(DeepChatContext.dbName(key)).getAbsolutePath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY)){
            return FullChatModelScan.countScope(db)[1];
        }
    }
    private void refresh(){
        boolean runtime=runtimeAvailable(),present=AnalystModelCatalog.installed(model,selectedModel);
        modelCard.setVisibility(runtime?android.view.View.VISIBLE:android.view.View.GONE);
        question.setEnabled(!busy);
        status.setText(!runtime||autoUnavailable()?"Доступен поиск без ИИ":present?"Модель готова к проверке":"Можно искать без ИИ или скачать модель");
        modelState.setText(!runtime?"Поиск без ИИ":selectedModel==AnalystModelCatalog.CUSTOM?"Выбери файл":AnalystTextScope.size(AnalystModelCatalog.MODELS[selectedModel].size)+(present?" · Скачана":" · Не скачана")+"\n"+AnalystTextScope.label(selectedModel,archiveChars));
        modelSelector.setText((autoModel?"Авто · ":"")+(autoUnavailable()?"Поиск без ИИ":selectedModel==AnalystModelCatalog.CUSTOM?"Своя модель":AnalystModelCatalog.MODELS[selectedModel].label)+"  ›");
        if(autoState!=null)autoState.setText(!autoModel?"Ручной выбор":archiveChars<0?"Подбираю модель…":autoUnavailable()?(autoExperimental?"Нет подходящей модели по памяти. Поиск остаётся доступным.":"Нет модели с подтверждённой точностью. Доступен поиск без ИИ."):AnalystAutoModel.range(selectedModel)+(autoExperimental?" · автоподбор по размеру":" · приоритет точности"));
        modelSelector.setEnabled(!busy);install.setEnabled(runtime&&!busy&&selectedModel==AnalystModelCatalog.CUSTOM);remove.setEnabled(model.exists()&&!busy);updateAsk();
        install.setVisibility(selectedModel==AnalystModelCatalog.CUSTOM?android.view.View.VISIBLE:android.view.View.GONE);
        download.setVisibility(!autoUnavailable()&&selectedModel<AnalystModelCatalog.CUSTOM&&!present?android.view.View.VISIBLE:android.view.View.GONE);
        remove.setVisibility(model.exists()?android.view.View.VISIBLE:android.view.View.GONE);
        stop.setVisibility(busy?android.view.View.VISIBLE:android.view.View.GONE);
        progress.setVisibility(downloading?android.view.View.VISIBLE:android.view.View.GONE);
        download.setEnabled(runtime&&!busy&&selectedModel<AnalystModelCatalog.CUSTOM&&checkSelfPermission(android.Manifest.permission.INTERNET)==android.content.pm.PackageManager.PERMISSION_GRANTED);
        scan.setEnabled(!busy);full.setEnabled(runtime&&!busy&&compareArchive==null&&(!autoUnavailable()||autoModel&&autoExperimental&&archiveChars>=0)&&(autoModel||present));stop.setEnabled(busy);
        if(visionAction!=null){visionAction.setVisibility(runtime?android.view.View.VISIBLE:android.view.View.GONE);visionAction.setEnabled(runtime&&!busy&&!AnalystBackgroundService.running());}
        if(speechSummaryAction!=null)speechSummaryAction.setEnabled(runtime&&!busy&&!AnalystBackgroundService.running());
        modelCheck.setVisibility(runtime&&present?android.view.View.VISIBLE:android.view.View.GONE);modelCheck.setEnabled(runtime&&present&&!busy);
        modelOptions.setVisibility(model.exists()?android.view.View.VISIBLE:android.view.View.GONE);
        modelMaintenance.setVisibility(model.exists()&&modelOptionsOpen?android.view.View.VISIBLE:android.view.View.GONE);
    }
    private boolean factualQuestion(){
        return compareArchive==null&&question!=null&&ChatQuestionAnalyst.supports(question.getText().toString());
    }
    private void updateAsk(){
        if(ask==null||question==null)return;
        boolean exact=factualQuestion();
        ask.setText(exact?"Ответить по фактам":!autoUnavailable()&&runtimeAvailable()&&AnalystModelCatalog.installed(model,selectedModel)?"Спросить ИИ":"Найти источники");
        ask.setEnabled(!busy&&!question.getText().toString().trim().isEmpty());
        if(evidenceOnly!=null){boolean show=!exact&&runtimeAvailable()&&AnalystModelCatalog.installed(model,selectedModel);
            evidenceOnly.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);
            evidenceOnly.setEnabled(show&&!busy&&!question.getText().toString().trim().isEmpty());}
    }
    private void analyzeFacts(String q){
        busy("Проверяю факты по всей переписке…");results.removeAllViews();
        worker.execute(()->{
            try{
                ChatQuestionAnalyst.Query parsed=ChatQuestionAnalyst.parse(q);
                ChatQuestionAnalyst.Answer answer=ChatQuestionAnalyst.readOnly(getDatabasePath(DeepChatContext.dbName(archive)),parsed,taskCancel);
                runOnUiThread(()->{
                    if(stopped.get())return;busy=false;refresh();
                    if(answer==null||taskCancel.get()){status.setText("Операция отменена.");return;}
                    results.addView(text(parsed.kind==ChatQuestionAnalyst.Kind.INSULT_PHRASES||parsed.kind==ChatQuestionAnalyst.Kind.APOLOGY_PHRASES||parsed.kind==ChatQuestionAnalyst.Kind.CONFLICT_PHRASES?"Совпадения формулировок · без нейросети":"Точный расчёт по архиву · без нейросети",18));revealResults();
                    results.addView(text(answer.text,15));
                    java.util.List<DeepChatContext.Source> historySources=new java.util.ArrayList<>();
                    for(ChatQuestionAnalyst.Evidence src:answer.sources)
                        historySources.add(new DeepChatContext.Source(src.id,src.author,src.date,src.excerpt));
                    if(!historySources.isEmpty()){
                        results.addView(text("Показаны примеры. Нажми на выдержку, чтобы перейти к оригиналу.",12));
                        appendSourcePreview(historySources,java.util.Collections.emptySet(),java.util.Collections.emptyMap(),false);
                    }
                    status.setText("Проверка завершена · без сети и модели");
                    rememberAnalysis(q,"Расчёт без ИИ",answer.text,historySources,java.util.Collections.emptyMap(),false);
                });
            }catch(Exception failure){runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();
                status.setText(taskCancel.get()?"Операция отменена.":"Не удалось прочитать переписку.");});}
        });
    }
    private void busy(String message){taskCancel.set(false);busy=true;question.setEnabled(false);modelSelector.setEnabled(false);install.setEnabled(false);remove.setEnabled(false);ask.setEnabled(false);if(evidenceOnly!=null)evidenceOnly.setEnabled(false);download.setEnabled(false);scan.setEnabled(false);full.setEnabled(false);modelCheck.setEnabled(false);stop.setEnabled(true);stop.setVisibility(android.view.View.VISIBLE);status.setText(message);}
    private void downloadModel(AnalystModelCatalog.Model spec){
        if(busy||selectedModel>=AnalystModelCatalog.CUSTOM||spec!=AnalystModelCatalog.MODELS[selectedModel])return;
        startBackground(AnalystBackgroundService.DOWNLOAD,"");
    }
    private void startBackground(String kind,String q){
        if(busy||AnalystBackgroundService.running()){status.setText("Сначала завершите текущую задачу");return;}
        if(AnalystBackgroundService.ANSWER.equals(kind)||AnalystBackgroundService.FULL.equals(kind)){
            if(AnalystBackgroundService.FULL.equals(kind))applyWholeArchiveModel();else applyAutomatic(false);refresh();
            if(!canStartModel()){status.setText("Нужна подходящая установленная модель");return;}
        }
        if(!AnalystBackgroundService.start(this,kind,archive,compareArchive,q,selectedModel)){
            status.setText("Не удалось начать фоновую задачу");return;
        }
        // A foreground service does not require notification permission on API 33+.
        // Do not interrupt the user with a permission activity after launching a job.
        renderBackground();restartBackgroundPoll();
    }
    private void backgroundMenu(){
        android.util.Log.i("AnalystJob","background menu clicked; foregroundBusy="+busy+" backgroundRunning="+AnalystBackgroundService.running());
        if(AnalystBackgroundService.running()){
            new FontDialog.Builder(this).setTitle("Фоновая задача").setMessage("Можно закрыть этот экран. Операция продолжится, пока Android разрешает работу.")
                .setNegativeButton("Закрыть",null).setPositiveButton("Отменить задачу",(d,n)->AnalystBackgroundService.cancel()).show();
            return;
        }
        if(busy){new FontDialog.Builder(this).setTitle("Операция выполняется").setMessage("Заверши текущую операцию или отмени её перед запуском фоновой задачи.").setPositiveButton("Понятно",null).show();return;}
        String q=question.getText().toString().trim();
        if(q.isEmpty()){question.setError("Введи вопрос");question.requestFocus();return;}
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(question.getWindowToken(),0);
        java.util.ArrayList<String> labels=new java.util.ArrayList<>(),kinds=new java.util.ArrayList<>();
        labels.add("Найти сообщения");kinds.add(AnalystBackgroundService.SEARCH);
        if(!autoUnavailable()&&runtimeAvailable()&&AnalystModelCatalog.installed(model,selectedModel)){
            labels.add("Ответить нейросетью");kinds.add(AnalystBackgroundService.ANSWER);
            if(compareArchive==null){labels.add("Прочитать весь чат по частям");kinds.add(AnalystBackgroundService.FULL);}
        }
        new FontDialog.Builder(this).setTitle("Работать в фоне").setItems(labels.toArray(new String[0]),(d,i)->startBackground(kinds.get(i),q)).setNegativeButton("Отмена",null).show();
        android.util.Log.i("AnalystJob","background menu shown; options="+labels.size());
    }
    private boolean renderBackground(){
        AnalystBackgroundService.Job j=AnalystBackgroundService.current();
        if(j==null){stageRow.setVisibility(android.view.View.GONE);return false;}
        boolean running=!j.done;
        boolean relevant=j.matches(archive,compareArchive)||AnalystBackgroundService.DOWNLOAD.equals(j.kind);
        stageRow.setVisibility(relevant?android.view.View.VISIBLE:android.view.View.GONE);
        if(relevant){
            long end=running?android.os.SystemClock.elapsedRealtime():j.finishedAt;
            String caption=j.phase.label+" · "+AnalystWorkPhase.elapsed(j.startedAt,end);
            if(!android.text.TextUtils.equals(stageCaption.getText(),caption))stageCaption.setText(caption);
            stageIndicator.showPhase(j.phase);
        }
        backgroundStatus.setVisibility(relevant||running?android.view.View.VISIBLE:android.view.View.GONE);
        String label=!relevant&&running?"В другом архиве выполняется задача":j.status+(j.percent>=0&&running?" · "+j.percent+"%":"");
        if(!android.text.TextUtils.equals(backgroundStatus.getText(),label))backgroundStatus.setText(label);
        String action=running?"Фоновая задача  ›":"Работать в фоне  ›";
        if(!android.text.TextUtils.equals(backgroundAction.getText(),action))backgroundAction.setText(action);
        boolean known=relevant&&running&&j.percent>=0;
        backgroundProgress.setVisibility(known?android.view.View.VISIBLE:android.view.View.GONE);
        if(known&&backgroundProgress.getProgress()!=j.percent)
            backgroundProgress.setProgress(Math.min(100,j.percent),ViewerUi.motionDuration(this,160)>0);
        if(running){
            if(!busy){modelSelector.setEnabled(false);download.setEnabled(false);install.setEnabled(false);remove.setEnabled(false);ask.setEnabled(false);evidenceOnly.setEnabled(false);scan.setEnabled(false);full.setEnabled(false);modelCheck.setEnabled(false);}
            return AnalystWorkPhase.pollAgain(true,false,false);
        }
        if(displayedJob==j)return false;
        if(busy)return AnalystWorkPhase.pollAgain(true,true,false);
        displayedJob=j;applyAutomatic(false);refresh();
        android.util.Log.i("AnalystJob","render done kind="+j.kind+" match="+j.matches(archive,compareArchive)+" success="+j.success);
        if(AnalystBackgroundService.DOWNLOAD.equals(j.kind))return false;
        if(!j.matches(archive,compareArchive))return false;
        results.removeAllViews();results.addView(text("Фоновая задача · "+j.status,18));
        results.addView(text(j.answer,15));
        if(!j.blockNotes.isEmpty()){
            Button blocks=button("Выводы по блокам · "+j.blockNotes.size());results.addView(blocks);
            blocks.setOnClickListener(v->showBlockNotes(j,0));
        }
        appendSourcePreview(j.sources,FullChatModelScan.ids(j.answer),j.links,!AnalystBackgroundService.SEARCH.equals(j.kind));
        if(j.success&&!j.sources.isEmpty())appendFollowup(j.archive,j.compare,j.question);
        if(j.success)rememberAnalysis(j.question,"Фоновый анализ",j.answer,j.sources,j.links,
            !AnalystBackgroundService.SEARCH.equals(j.kind));
        revealResults();
        return false;
    }
    private void rememberAnalysis(String q,String title,String answer,java.util.List<DeepChatContext.Source> sources,
            java.util.Map<Long,DualAnalystContext.Link> links,boolean modelAnswer){
        rememberAnalysis(q,title,answer,sources,links,modelAnswer,"");
    }
    private void rememberAnalysis(String q,String title,String answer,java.util.List<DeepChatContext.Source> sources,
            java.util.Map<Long,DualAnalystContext.Link> links,boolean modelAnswer,String reviewWarning){
        if(sessionHistory==null||historyButton==null)return;
        if(sessionHistory.add(archive,compareArchive,q,title,answer,sources,links,modelAnswer,reviewWarning))refreshHistoryButton();
    }
    private void refreshHistoryButton(){
        int count=sessionHistory.snapshot(archive,compareArchive).size();
        historyButton.setText("История анализа · "+count+"  ›");
        historyButton.setVisibility(count==0?android.view.View.GONE:android.view.View.VISIBLE);
    }
    private void showSessionHistory(){
        if(isFinishing()||isDestroyed()||sessionHistory==null)return;
        java.util.List<AnalystSessionHistory.Entry> entries=sessionHistory.snapshot(archive,compareArchive);
        if(entries.isEmpty())return;
        String[] labels=new String[entries.size()];
        for(int i=0;i<labels.length;i++)labels[i]=entries.get(i).title+"\n"+DeepChatContext.clip(entries.get(i).question,110);
        android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("История текущего сеанса")
            .setItems(labels,(d,i)->{if(i>=0&&i<entries.size())showHistoryEntry(entries.get(i));})
            .setNeutralButton("Очистить",(d,n)->{
                new FontDialog.Builder(this).setTitle("Очистить историю анализа?")
                    .setMessage("Удалятся только результаты из памяти текущего экрана. Переписка останется без изменений.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(a,b)->{sessionHistory.clear();refreshHistoryButton();}).show();
            }).setNegativeButton("Закрыть",null).create();
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void showHistoryEntry(AnalystSessionHistory.Entry entry){
        if(isFinishing()||isDestroyed()||!sessionHistory.matches(archive,compareArchive))return;
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(12),dp(8),dp(12),dp(8));
        body.addView(text(entry.title,18));
        if(!entry.reviewWarning.isEmpty())body.addView(text(entry.reviewWarning,14));
        TextView prompt=text(entry.question,14);prompt.setTextIsSelectable(true);body.addView(prompt);
        TextView answer=text(entry.answer,15);answer.setTextIsSelectable(true);body.addView(answer);
        body.addView(text("История хранится только до закрытия экрана. Ответ не считается новым доказательством.",12));
        if(entry.answerTruncated)body.addView(text("Ответ сокращён для истории. Ссылки из полной версии сохранены в пределах лимита источников.",13));
        if(entry.inputSourceCount>entry.sources.size())
            body.addView(text("Сохранено уникальных источников: "+entry.sources.size()+" из "+entry.inputSourceCount+" входных записей (лимит или дубликаты).",12));
        if(entry.missingCitations>0)
            body.addView(text("Не найдены в сохранённой подборке ID из ответа: "+entry.missingCitations+". Проверь оригинал.",13));
        java.util.Set<Long> cited=entry.modelAnswer?FullChatModelScan.ids(entry.answer):java.util.Collections.emptySet();
        java.util.List<DeepChatContext.Source> ordered=AnalystSourcePages.order(entry.sources,cited,src->src.id);
        for(int i=0;i<Math.min(4,ordered.size());i++)addSourceButton(body,ordered.get(i),cited,entry.links);
        if(!ordered.isEmpty()){
            Button all=button("Все источники · "+ordered.size()+"  ›");body.addView(all);
            all.setOnClickListener(v->showSourceBrowser(ordered,cited,entry.links));
        }
        if(!ordered.isEmpty()){
            Button handoff=button("Конспект для другой модели  ›");body.addView(handoff);
            handoff.setOnClickListener(v->showEvidenceHandoff(entry));
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("Предыдущий результат").setView(scroll)
            .setNegativeButton("Закрыть",null).setPositiveButton("Вернуть вопрос",(d,n)->{
                if(!busy&&!AnalystBackgroundService.running()&&sessionHistory.matches(archive,compareArchive)){
                    question.setText(entry.question);question.setSelection(question.length());
                    pageScroll.post(()->{if(!isFinishing()&&!isDestroyed())pageScroll.smoothScrollTo(0,0);});
                }
            }).create();
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(busy||AnalystBackgroundService.running())dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
    }
    private void showEvidenceHandoff(AnalystSessionHistory.Entry entry){
        if(isFinishing()||isDestroyed()||!sessionHistory.matches(archive,compareArchive))return;
        android.app.AlertDialog choose=new FontDialog.Builder(this).setTitle("Размер блока контекста")
            .setItems(new String[]{"Мини · до 800 символов (короче цитаты)","Компактный · до 1200 символов","Расширенный · до 3000 символов"},(d,i)->{
                if(isFinishing()||isDestroyed()||!sessionHistory.matches(archive,compareArchive))return;
                java.util.List<String> packets=AnalystEvidenceHandoff.pack(entry.question,entry.sources,entry.links,compareArchive!=null&&!compareArchive.isEmpty(),i==0?800:i==1?1200:3000);
                if(packets.isEmpty()){
                    new FontDialog.Builder(this).setTitle("Нет проверяемых источников").setPositiveButton("Закрыть",null).show();return;
                }
                String[] labels=new String[packets.size()];
                for(int n=0;n<labels.length;n++)labels[n]="Блок "+(n+1)+" / "+labels.length+" · "+packets.get(n).length()+" символов";
                android.app.AlertDialog list=new FontDialog.Builder(this).setTitle("Конспект цитат · "+packets.size()+" блоков")
                    .setItems(labels,(a,n)->{
                        if(isFinishing()||isDestroyed()||!sessionHistory.matches(archive,compareArchive))return;
                        showEvidencePacketPreview(packets,labels,n);
                    }).setNegativeButton("Закрыть",null).create();
                list.show();if(list.getWindow()!=null)list.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }).setNegativeButton("Отмена",null).create();
        choose.show();if(choose.getWindow()!=null)choose.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    /** Page through a bounded local packet list without reopening the history.
     * Each page remains selectable and protected from screenshots. */
    private void showEvidencePacketPreview(java.util.List<String> packets,String[] labels,int initial){
        if(packets.isEmpty()||initial<0||initial>=packets.size()||isFinishing()||isDestroyed()||
            !sessionHistory.matches(archive,compareArchive))return;
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(12),dp(8),dp(12),dp(8));
        content.addView(text("Личные сообщения. Копируй только осознанно; внешняя модель может сохранить их. Никакой автоматической отправки.",13));
        TextView packet=text(packets.get(initial),14);packet.setTextIsSelectable(true);content.addView(packet);
        ScrollView scroll=new ScrollView(this);scroll.addView(content);
        android.app.AlertDialog preview=new FontDialog.Builder(this).setTitle(labels[initial]).setView(scroll)
            .setNeutralButton("Назад",null).setNegativeButton("Закрыть",null).setPositiveButton("Далее",null).create();
        preview.show();if(preview.getWindow()!=null)preview.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        int[] index={initial};
        Button back=preview.getButton(android.app.AlertDialog.BUTTON_NEUTRAL);
        Button next=preview.getButton(android.app.AlertDialog.BUTTON_POSITIVE);
        Runnable render=()->{
            if(isFinishing()||isDestroyed()||!sessionHistory.matches(archive,compareArchive)){preview.dismiss();return;}
            preview.setTitle(labels[index[0]]);packet.setText(packets.get(index[0]));
            back.setEnabled(index[0]>0);next.setEnabled(index[0]+1<packets.size());
            scroll.scrollTo(0,0);
        };
        back.setOnClickListener(v->{if(index[0]>0){index[0]--;render.run();}});
        next.setOnClickListener(v->{if(index[0]+1<packets.size()){index[0]++;render.run();}});
        render.run();
    }
    /** A continuation is explicit and editable; it never trusts earlier generated claims. */
    private void appendFollowup(String key,String compare,String previous){
        AnalystFollowup context=new AnalystFollowup(key,compare,previous);
        if(!context.matches(archive,compareArchive)||context.previous.isEmpty())return;
        Button follow=button("Уточнить по этой теме  ›");results.addView(follow);
        follow.setOnClickListener(v->{
            if(busy||AnalystBackgroundService.running()||isFinishing()||isDestroyed()||!context.matches(archive,compareArchive))return;
            LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(12),dp(8),dp(12),dp(8));
            body.addView(text("Тема предыдущего вопроса. Измени её, если нужно.",13));
            EditText topic=new EditText(this);ViewerUi.styleInput(topic,palette);
            topic.setMaxLines(3);topic.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(AnalystFollowup.MAX_CHARS)});
            topic.setText(context.previous);body.addView(topic,new LinearLayout.LayoutParams(-1,-2));
            body.addView(text("Что уточнить? Например: кто первым предложил встречу?",13));
            EditText next=new EditText(this);ViewerUi.styleInput(next,palette);next.setMaxLines(4);
            next.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(AnalystFollowup.MAX_CHARS)});
            next.setHint("Уточняющий вопрос");body.addView(next,new LinearLayout.LayoutParams(-1,-2));
            body.addView(text("Будет составлен новый запрос к тому же архиву. Предыдущий ответ ИИ не используется как доказательство.",12));
            ScrollView container=new ScrollView(this);container.addView(body);
            android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("Уточнение темы").setView(container)
                .setNegativeButton("Отмена",null).setPositiveButton("Подготовить вопрос",null).create();
            if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.show();
            if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
                if(busy||AnalystBackgroundService.running()||isFinishing()||isDestroyed()||!context.matches(archive,compareArchive)){dialog.dismiss();return;}
                try{
                    String combined=context.compose(archive,compareArchive,topic.getText().toString(),next.getText().toString());
                    question.setText(combined);question.setSelection(question.length());dialog.dismiss();
                    question.requestFocus();pageScroll.post(()->{if(!isFinishing()&&!isDestroyed())pageScroll.smoothScrollTo(0,0);});
                    status.setText("Уточнение готово. Нажми «Спросить» или выбери фоновый анализ.");
                }catch(IllegalArgumentException invalid){next.setError(invalid.getMessage());}
            });
        });
    }
    /** The same bounded source navigator is used in all three analyst modes. */
    private void appendSourcePreview(java.util.List<DeepChatContext.Source> sources,java.util.Set<Long> cited,
            java.util.Map<Long,DualAnalystContext.Link> links,boolean modelAnswer){
        if(sources.isEmpty())return;
        java.util.List<DeepChatContext.Source> ordered=AnalystSourcePages.order(sources,cited,src->src.id);
        long available=ordered.stream().filter(src->cited.contains(src.id)).count();
        TextView sourceHeading=text("Исходные сообщения",18);sourceHeading.setTextColor(palette.accent);results.addView(sourceHeading);
        if(modelAnswer){
            results.addView(text("Источники · "+available+" с номерами в ответе из "+ordered.size()+" доступных",13));
            results.addView(text("Номер в ответе не гарантирует истинность вывода. Открой оригинал для проверки.",12));
        }
        int preview=Math.min(AnalystSourcePages.PREVIEW_SIZE,ordered.size());
        for(int i=0;i<preview;i++)addSourceButton(results,ordered.get(i),cited,links);
        Button all=button("Все источники · "+ordered.size()+"  ›");results.addView(all);
        all.setOnClickListener(v->showSourceBrowser(ordered,cited,links));
    }
    private void addSourceButton(LinearLayout parent,DeepChatContext.Source src,java.util.Set<Long> cited,
            java.util.Map<Long,DualAnalystContext.Link> links){
        DualAnalystContext.Link original=links.get(src.id);
        String origin=original==null?"":"Оригинал "+original.side+":#"+original.messageId+" · ";
        Button source=button("[#"+src.id+"] "+origin+(cited.contains(src.id)?"В ответе · ":"")+src.author+" · "+src.date+"\n"+src.body);
        source.setAllCaps(false);source.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
        ViewerUi.styleButton(source,cited.contains(src.id)?palette.chip:palette.raised,palette.text,palette.light);
        source.setTextSize(14);source.setLineSpacing(dp(3),1f);source.setPadding(dp(12),dp(10),dp(12),dp(10));
        LinearLayout.LayoutParams sourceParams=new LinearLayout.LayoutParams(-1,-2);sourceParams.bottomMargin=dp(6);
        parent.addView(source,sourceParams);
        source.setOnClickListener(v->{DualAnalystContext.Link link=links.get(src.id);setResult(RESULT_OK,new Intent().putExtra("archive",link==null?archive:link.archive).putExtra("message",link==null?src.id:link.messageId));finish();});
    }
    private void showSourceBrowser(java.util.List<DeepChatContext.Source> sources,java.util.Set<Long> cited,
            java.util.Map<Long,DualAnalystContext.Link> links){
        if(sources.isEmpty()||isFinishing()||isDestroyed())return;
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(6),dp(12),dp(6));
        root.addView(text(links.isEmpty()?"Поиск по найденным выдержкам, не по всему архиву. #123 — точный номер.":
            "Поиск по выдержкам. #123 — номер цитаты ИИ; А:#123 или Б:#123 — оригинал в выбранном чате.",12));
        EditText query=new EditText(this);ViewerUi.styleInput(query,palette);query.setSingleLine(true);
        query.setHint("Текст, автор, дата или #ID");query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(160)});
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);root.addView(query,new LinearLayout.LayoutParams(-1,-2));
        Button apply=button("Найти в источниках");root.addView(apply);
        CheckBox only=new CheckBox(this);only.setText("Только упомянутые в ответе");only.setTextColor(palette.text);
        if(!cited.isEmpty())root.addView(only);
        TextView count=text("",13);root.addView(count);
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(240)));
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);root.addView(nav);
        Button prev=button("Назад"),next=button("Далее");nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1f));nav.addView(next,new LinearLayout.LayoutParams(0,-2,1f));
        final class Browser {
            int offset=0;
            java.util.List<DeepChatContext.Source> visible=sources;
            void filter(){
                visible=AnalystSourcePages.filter(sources,query.getText().toString(),only.isChecked(),cited,src->src.id,
                    src->src.author+" "+src.date+" "+src.body,
                    links.isEmpty()?null:src->{DualAnalystContext.Link link=links.get(src.id);return link==null?"":link.side;},
                    links.isEmpty()?null:src->{DualAnalystContext.Link link=links.get(src.id);return link==null?0L:link.messageId;});
                offset=0;render();
            }
            void render(){
                offset=AnalystSourcePages.start(offset,visible.size());
                int end=AnalystSourcePages.end(offset,visible.size());
                body.removeAllViews();
                count.setText(visible.isEmpty()?"Совпадений нет · всего "+sources.size():
                    (offset+1)+"–"+end+" из "+visible.size()+" · всего "+sources.size());
                if(visible.isEmpty())body.addView(text("Измени запрос или отключи фильтр.",14));
                for(int i=offset;i<end;i++)addSourceButton(body,visible.get(i),cited,links);
                prev.setEnabled(offset>0);next.setEnabled(end<visible.size());scroll.scrollTo(0,0);
            }
        }
        Browser browser=new Browser();
        apply.setOnClickListener(v->browser.filter());
        query.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){browser.filter();return true;}return false;});
        only.setOnCheckedChangeListener((v,checked)->browser.filter());
        prev.setOnClickListener(v->{browser.offset-=AnalystSourcePages.PAGE_SIZE;browser.render();});
        next.setOnClickListener(v->{browser.offset+=AnalystSourcePages.PAGE_SIZE;browser.render();});
        browser.render();
        android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("Источники").setView(root).setPositiveButton("Закрыть",null).create();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void showBlockNotes(AnalystBackgroundService.Job j,int start){
        if(isFinishing()||isDestroyed()||!j.matches(archive,compareArchive))return;
        final java.util.List<String> notes=new java.util.ArrayList<>(j.blockNotes);
        if(notes.isEmpty())return;
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(8),dp(12),dp(8));
        root.addView(text("Поиск по конспектам, а не всему тексту. #123 — точная цитата. Оригинал откроется в переписке.",12));
        EditText query=new EditText(this);ViewerUi.styleInput(query,palette);query.setSingleLine(true);
        query.setHint("Тема, имя, дата или #ID");query.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(160)});
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);root.addView(query,new LinearLayout.LayoutParams(-1,-2));
        CheckBox only=new CheckBox(this);only.setText("Только блоки с источниками");only.setTextColor(palette.text);root.addView(only);
        Button apply=button("Найти по блокам");root.addView(apply);
        TextView count=text("",13);root.addView(count);
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);
        int maxHeight=Math.max(dp(112),Math.min(dp(320),getResources().getDisplayMetrics().heightPixels/3));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,maxHeight));
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);root.addView(nav);
        Button prev=button("Назад"),next=button("Далее");nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1f));nav.addView(next,new LinearLayout.LayoutParams(0,-2,1f));
        final class Browser{
            int offset=start;
            java.util.List<Integer> visible=AnalystBlockNavigator.filter(notes,"",false);
            void filter(){visible=AnalystBlockNavigator.filter(notes,query.getText().toString(),only.isChecked());offset=0;render();}
            void render(){
                offset=AnalystBlockNavigator.start(offset,visible.size());int end=AnalystBlockNavigator.end(offset,visible.size());
                body.removeAllViews();
                count.setText(visible.isEmpty()?"Совпадений нет · всего "+notes.size():(offset+1)+"–"+end+" из "+visible.size()+" · всего "+notes.size());
                if(j.completedBlocks>notes.size())body.addView(text("Сохранены "+notes.size()+" из "+j.completedBlocks+" конспектов. Поиск ограничен ими.",12));
                if(visible.isEmpty())body.addView(text("Измени запрос или отключи фильтр.",14));
                for(int i=offset;i<end;i++){
                    String note=notes.get(visible.get(i));
                    TextView value=text(note,14);value.setTextIsSelectable(true);value.setPadding(dp(8),dp(8),dp(8),dp(4));
                    body.addView(value);
                    java.util.Set<Long> ids=AnalystBlockNavigator.references(note);
                    if(!ids.isEmpty()){
                        Button original=button("Оригиналы блока · "+ids.size()+"  ›");body.addView(original);
                        original.setOnClickListener(v->showBlockOriginals(j,ids));
                    }
                }
                prev.setEnabled(offset>0);next.setEnabled(end<visible.size());scroll.scrollTo(0,0);
            }
        }
        Browser browser=new Browser();
        apply.setOnClickListener(v->browser.filter());
        query.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){browser.filter();return true;}return false;});
        only.setOnCheckedChangeListener((v,checked)->browser.filter());
        prev.setOnClickListener(v->{browser.offset-=AnalystBlockNavigator.PAGE_SIZE;browser.render();});
        next.setOnClickListener(v->{browser.offset+=AnalystBlockNavigator.PAGE_SIZE;browser.render();});
        browser.render();
        android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("Выводы по блокам").setView(root).setPositiveButton("Закрыть",null).create();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void showBlockOriginals(AnalystBackgroundService.Job j,java.util.Set<Long> ids){
        if(isFinishing()||isDestroyed()||!j.matches(archive,compareArchive)||j.compare!=null||ids.isEmpty())return;
        java.util.List<Long> refs=new java.util.ArrayList<>(ids);
        java.util.Map<Long,DeepChatContext.Source> previews=new java.util.HashMap<>();
        for(DeepChatContext.Source src:j.sources)previews.put(src.id,src);
        String[] labels=new String[refs.size()];
        for(int i=0;i<refs.size();i++){
            long id=refs.get(i);DeepChatContext.Source src=previews.get(id);
            labels[i]="[#"+id+"] "+(src==null?"Открыть сообщение":src.author+" · "+src.date);
        }
        android.app.AlertDialog dialog=new FontDialog.Builder(this).setTitle("Оригиналы блока").setItems(labels,(d,index)->{
            if(!j.matches(archive,compareArchive)||index<0||index>=refs.size())return;
            setResult(RESULT_OK,new Intent().putExtra("archive",j.archive).putExtra("message",refs.get(index)));finish();
        }).setNegativeButton("Назад",null).create();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void scanBehavior(){
        if(busy||AnalystBackgroundService.running())return;busy("Сканирую всю переписку…");results.removeAllViews();
        worker.execute(()->{
            AnalystProgressThrottle throttle=new AnalystProgressThrottle();
            try{
                BehaviorScan.Report report=BehaviorScan.read(getDatabasePath(DeepChatContext.dbName(archive)),taskCancel,
                    n->{if(!stopped.get()&&!taskCancel.get()&&throttle.allow(android.os.SystemClock.elapsedRealtime()))
                        runOnUiThread(()->{if(!stopped.get()&&!taskCancel.get()&&busy)status.setText("Проверено сообщений: "+n);});});
                runOnUiThread(()->{
                    if(stopped.get())return;busy=false;refresh();
                    results.addView(text("Разбор формулировок · "+(report.complete?"полный проход":"неполный проход"),18));
                    results.addView(text(report.summary(),14));
                    results.addView(text("Цитаты могут быть шуткой, отрицанием или пересказом. Оценивать нужно поступки в контексте, а не объявлять человека плохим по счётчику.",14));
                    for(BehaviorScan.Example e:report.evidence){
                        DeepChatContext.Source src=e.source;
                        Button source=button(BehaviorScan.LABELS[e.category]+" · "+src.author+" · "+src.date+"\n"+src.body);
                        results.addView(source);source.setOnClickListener(v->{setResult(RESULT_OK,new Intent().putExtra("archive",archive).putExtra("message",src.id));finish();});
                    }
                });
            }catch(Exception error){runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();status.setText("Не удалось прочитать архив.");});}
        });
    }
    private void chooseVision(){
        if(busy||AnalystBackgroundService.running())return;
        File visual=AnalystModelCatalog.file(getNoBackupFilesDir(),10);
        if(!AnalystModelCatalog.installed(visual,10)){
            new FontDialog.Builder(this).setTitle("Для медиа нужна Gemma").setMessage("Выбери и скачай Gemma 4 E2B. Анализ изображений экспериментальный, требует дополнительной памяти.")
                .setNegativeButton("Отмена",null).setPositiveButton("Выбрать модель",(d,n)->selectModel(10)).show();return;
        }
        if(visionUri!=null){runVision();return;}
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        picker.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});startActivityForResult(picker,2);
    }
    private void runVision(){
        final File visual=AnalystModelCatalog.file(getNoBackupFilesDir(),10);
        if(visionUri==null||!canStartSpecificModel(10,visual)||!MODEL_BUSY.compareAndSet(false,true))return;
        final Uri local=visionUri;final boolean video=visionVideo;final long message=visionMessage;
        final String request=question.getText().toString().trim();
        busy("Читаю выбранное медиа…");results.removeAllViews();
        submitModelTask(()->{
            try{
                verifyModelForRun(10,visual);MediaVisionInput.Sample sample=MediaVisionInput.read(this,local,video,taskCancel);
                String prompt=(video?"На изображении "+sample.frames+" отдельных кадров видео слева направо. Не делай выводов о том, что между кадрами или в звуке. ":"Это одно фото. ")+
                    "Отвечай по-русски только по видимым деталям. Если сведений недостаточно, скажи об этом. Не угадывай личности. Соблюдай запрошенный формат ответа. Вопрос: "+(request.isEmpty()?"Что видно?":request);
                String answer=(String)Class.forName("org.openarchive.telegram.LocalLlmRuntime").getMethod("generateVision",String.class,byte[].class,String.class,AtomicBoolean.class)
                    .invoke(null,visual.getAbsolutePath(),sample.jpeg,prompt,taskCancel);
                if(taskCancel.get())throw new IOException("Cancelled");
                runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();results.addView(text("Описание медиа · экспериментально",18));
                    results.addView(text(video?"Проанализировано кадров: "+sample.frames+". Звук и остальная часть видео не анализировались.":"Проанализировано одно фото.",13));
                    TextView description=text(answer==null||answer.trim().isEmpty()?"Модель не вернула описание":answer,15);
                    description.setContentDescription("Ответ визуальной модели: "+description.getText());results.addView(description);
                    if(message>0){Button link=button("Открыть исходное сообщение");results.addView(link);link.setOnClickListener(v->{setResult(RESULT_OK,new Intent().putExtra("archive",archive).putExtra("message",message));finish();});}revealResults();});
            }catch(Exception|LinkageError|OutOfMemoryError error){runOnUiThread(()->{if(!stopped.get()){busy=false;refresh();status.setText(modelFailure(error,"Не удалось разобрать медиа. Возможно, модель или формат не поддерживается либо не хватило памяти."));}});}
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==2){if(result==RESULT_OK&&data!=null&&data.getData()!=null&&!busy&&!AnalystBackgroundService.running()){
            visionUri=data.getData();String mime=getContentResolver().getType(visionUri);visionVideo=mime!=null&&mime.startsWith("video/");visionMessage=-1;runVision();}return;}
        if(request!=1||result!=RESULT_OK||data==null||data.getData()==null||busy||AnalystBackgroundService.running()||selectedModel!=AnalystModelCatalog.CUSTOM)return;
        if(!MODEL_BUSY.compareAndSet(false,true)){status.setText("Сначала завершите текущую задачу");return;}
        Uri uri=data.getData();busy("Копирую модель в приватное хранилище…");
        submitModelTask(()->{
            File tmp=new File(getNoBackupFilesDir(),"analyst-install-"+java.util.UUID.randomUUID()+".tmp");String error=null;
            try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp,false)){
                if(in==null)throw new IOException("Unreadable model");
                byte[] buf=new byte[256*1024];long size=0;int n;
                while(!stopped.get()&&!taskCancel.get()&&(n=in.read(buf))!=-1){size+=n;if(size>3L*1024*1024*1024||tmp.getUsableSpace()<128L*1024*1024)throw new IOException("Limit");out.write(buf,0,n);}
                if(stopped.get()||taskCancel.get()||size<1024*1024)throw new IOException("Incomplete");
                out.flush();
            }catch(Exception e){error="Модель не скопирована: файл недоступен, слишком большой или мало места.";}
            if(error==null&&!stopped.get()&&!taskCancel.get())try{java.nio.file.Files.move(tmp.toPath(),model.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(IOException e){error="Не удалось сохранить модель.";}
            if(tmp.exists())tmp.delete();final String message=error;
            runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();if(message!=null)status.setText(message);});
        });
    }
    private void submitModelTask(Runnable task){
        AnalystTaskLease lease=new AnalystTaskLease(MODEL_BUSY,()->{
            if(stopped.get())return;
            if(taskCancel.get()){runOnUiThread(()->{if(!stopped.get()){busy=false;refresh();status.setText("Операция отменена.");}});return;}
            task.run();
        });
        try{worker.execute(lease);}catch(RejectedExecutionException rejected){
            lease.discard();
            if(!stopped.get()){busy=false;refresh();status.setText("Задача не запущена.");}
        }
    }
    private boolean canStartModel(){
        if(autoUnavailable())return false;
        return canStartSpecificModel(selectedModel,model);
    }
    private boolean canStartSpecificModel(int index,File file){
        if(busy||AnalystBackgroundService.running()||!AnalystModelCatalog.installed(file,index))return false;
        AnalystDeviceFit fit=deviceFit();
        if(!fit.fits(index,file)){
            status.setText(fit.summary()+". "+fit.label(index,file)+". Недостаточно ресурсов для выбранной операции.");return false;
        }
        if(android.os.Build.VERSION.SDK_INT>=29){
            android.os.PowerManager power=(android.os.PowerManager)getSystemService(POWER_SERVICE);
            if(power!=null&&power.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE){
                status.setText("Телефон перегрет. Дай ему остыть перед запуском модели.");return false;
            }
        }
        return true;
    }
    private static final class InvalidModelFile extends IOException {}
    private void verifyModelForRun()throws IOException{verifyModelForRun(selectedModel,model);}
    private void verifyModelForRun(int index,File file)throws IOException{
        if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
        if(index==AnalystModelCatalog.CUSTOM)return; // User-selected file has no pinned hash.
        AnalystModelCatalog.Model spec=AnalystModelCatalog.MODELS[index];
        runOnUiThread(()->{if(!stopped.get()&&!taskCancel.get())status.setText("Проверяю целостность модели…");});
        boolean valid;
        try{valid=AnalystModelDownload.matches(file,spec.size,spec.sha,taskCancel);}
        catch(IOException failure){if(taskCancel.get()||stopped.get())throw failure;throw new InvalidModelFile();}
        if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
        if(!valid)throw new InvalidModelFile();
    }
    private String modelFailure(Throwable error,String fallback){
        if(taskCancel.get())return "Операция отменена.";
        if(error instanceof InvalidModelFile)return "Файл модели повреждён или недоступен. Удали выбранную модель и скачай её заново.";
        Throwable root=error;
        for(int i=0;i<8&&root.getCause()!=null&&root.getCause()!=root;i++)root=root.getCause();
        if(root instanceof LinkageError||String.valueOf(root.getMessage()).contains("JNI ABI mismatch"))
            return "Движок этой сборки несовместим с моделью. Можно открыть найденные источники без ИИ.";
        if(root instanceof OutOfMemoryError)return "Не хватило памяти для модели. Выбери более лёгкую или просмотри источники.";
        return fallback;
    }
    private void checkModel(){
        if(!canStartModel()||!MODEL_BUSY.compareAndSet(false,true))return;
        final String path=model.getAbsolutePath();busy("Проверяю модель на вымышленном диалоге…");results.removeAllViews();
        submitModelTask(()->{
            try{
                verifyModelForRun();
                long start=android.os.SystemClock.elapsedRealtime();
                String answer=(String)Class.forName("org.openarchive.telegram.LocalLlmRuntime")
                    .getMethod("generate",String.class,String.class,AtomicBoolean.class).invoke(null,path,AnalystSelfCheck.PROMPT,taskCancel);
                long duration=android.os.SystemClock.elapsedRealtime()-start;
                if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
                final String value=answer==null?"":answer.trim();
                final String rawAssessment=AnalystSelfCheck.assess(value);
                final String assisted;
                if(AnalystQuestionParts.lightweight(AnalystModelCatalog.key(selectedModel))&&!AnalystSelfCheck.conflictDefects(value).isEmpty()){
                    String[] answers=(String[])Class.forName("org.openarchive.telegram.LocalLlmRuntime")
                        .getMethod("generateParts",String.class,String[].class,AtomicBoolean.class)
                        .invoke(null,path,AnalystSelfCheck.independentPrompts(),taskCancel);
                    assisted=String.join("\n",answers);
                }else assisted=null;
                final String assessment=rawAssessment;
                runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();
                    results.addView(text("Проверка на вымышленном диалоге",18));revealResults();
                    results.addView(text(String.format(java.util.Locale.ROOT,"Запуск и ответ: %.1f с. Это не скорость токенов и не полноценный тест качества.",duration/1000.0),13));
                    results.addView(text(assessment,14));results.addView(text(DeepChatContext.clip(value,4000),14));
                    if(assisted!=null){results.addView(text("Отдельные вопросы (не заменяют исходный тест)",16));results.addView(text(AnalystSelfCheck.assess(assisted),14));results.addView(text(DeepChatContext.clip(assisted,4000),14));}
                    results.addView(text("Личные сообщения не использовались. Этот тест не доказывает отсутствие отказов или галлюцинаций.",13));
                });
            }catch(Exception|LinkageError|OutOfMemoryError error){runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();status.setText(modelFailure(error,"Модель не прошла пробный запуск. Проверь совместимость и память."));});}
        });
    }
    private void scanWithModel(){
        if(compareArchive!=null)return;
        String q=question.getText().toString().trim();
        if(q.isEmpty())q="Кратко разбери события, взаимную поддержку, конфликты и изменения общения.";
        startBackground(AnalystBackgroundService.FULL,q);
    }
    /** Useful evidence retrieval even on lightweight builds or phones without downloaded weights. */
    private String replyTiming(long count,long seconds,long[] buckets){
        if(count==0)return "Нет явных ответов с двумя известными отметками времени.";
        return String.format(java.util.Locale.ROOT,"Средний интервал: %.1f мин · пар: %d\nДо 1 мин: %d · до 5 мин: %d · до часа: %d · до суток: %d · дольше: %d",
            (double)seconds/count/60,count,buckets[0],buckets[1],buckets[2],buckets[3],buckets[4]);
    }
    private LinearLayout reportSection(String label){
        Button toggle=button(label+"  ▸");toggle.setAllCaps(false);results.addView(toggle);
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(android.view.View.GONE);results.addView(body);
        toggle.setOnClickListener(v->{boolean open=body.getVisibility()!=android.view.View.VISIBLE;body.setVisibility(open?android.view.View.VISIBLE:android.view.View.GONE);toggle.setText(label+(open?"  ▾":"  ▸"));});
        return body;
    }
    private void revealResults(){
        // The result lives directly under the question, above setup controls.
        pageScroll.post(()->{if(!stopped.get()&&activityVisible&&!busy&&results.getChildCount()>0){
            int duration=ViewerUi.motionDuration(this,160);
            results.animate().cancel();results.setAlpha(duration>0?.85f:1f);
            if(duration>0){
                results.animate().alpha(1f).setDuration(duration).start();
                pageScroll.smoothScrollTo(0,Math.max(0,results.getTop()-dp(8)));
            }else pageScroll.scrollTo(0,Math.max(0,results.getTop()-dp(8)));
        }});
    }
    private void scanRelationships(){
        if(busy||AnalystBackgroundService.running())return;
        busy("Сканирую весь архив…");results.removeAllViews();
        worker.execute(()->{
            AnalystProgressThrottle throttle=new AnalystProgressThrottle();
            try{
                RelationshipScan.Report report=RelationshipScan.read(getDatabasePath(DeepChatContext.dbName(archive)),taskCancel,
                    n->{if(!stopped.get()&&!taskCancel.get()&&throttle.allow(android.os.SystemClock.elapsedRealtime()))
                        runOnUiThread(()->{if(!stopped.get()&&!taskCancel.get()&&busy)status.setText("Проверено сообщений: "+n);});});
                runOnUiThread(()->{
                    if(stopped.get())return;busy=false;refresh();
                    if(!report.complete||taskCancel.get()){status.setText("Сканирование отменено.");return;}
                    results.addView(text("Взаимоотношения · "+report.total+" сообщений",20));revealResults();
                    results.addView(text("Начало разговора: первое сообщение архива или после паузы от 6 часов. Неизвестные даты и обратный порядок ограничивают точность. Ответы — только явные связи Telegram, не все сообщения.",13));
                    results.addView(text("Начал разговоров: "+report.sessions+" · без времени: "+report.missingTime+" · обратный порядок: "+report.unorderedTime,13));
                    java.util.List<java.util.Map.Entry<String,RelationshipScan.Person>> people=new java.util.ArrayList<>(report.people.entrySet());
                    people.sort((a,b)->Long.compare(b.getValue().messages,a.getValue().messages));
                    LinearLayout peopleSection=reportSection("Участники · "+people.size());
                    for(int i=0;i<Math.min(20,people.size());i++){
                        java.util.Map.Entry<String,RelationshipScan.Person> item=people.get(i);RelationshipScan.Person p=item.getValue();
                        peopleSection.addView(text(item.getKey()+" · "+p.messages+" сообщений",17));
                        peopleSection.addView(text("Начал разговор: "+p.starts+" · продолжены другим отправителем: "+p.answeredStarts+
                            "\nСо знаком вопроса: "+p.questions+" · отправлено явных ответов: "+p.explicitReplies+" · получено: "+p.receivedReplies,14));
                        peopleSection.addView(text(replyTiming(p.timedReplies,p.replySeconds,p.replyBuckets),13));
                    }
                    if(people.size()>20||report.capped)results.addView(text("Разбивка по участникам ограничена.",13));
                    LinearLayout replySection=reportSection("Кто кому отвечал · "+report.replies.size());
                    replySection.addView(text("Интервал между сообщением и явным ответом Telegram, а не время прочтения. Сессии — приблизительные; в группе продолжение может относиться к другому человеку.",13));
                    java.util.List<RelationshipScan.Pair> pairs=new java.util.ArrayList<>(report.replies.values());
                    pairs.sort((a,b)->Long.compare(b.count,a.count));
                    for(int i=0;i<Math.min(20,pairs.size());i++){
                        RelationshipScan.Pair p=pairs.get(i);replySection.addView(text(p.from+" → "+p.to+": "+p.count,15));
                        replySection.addView(text(replyTiming(p.timed,p.seconds,p.buckets),13));
                    }
                    if(pairs.isEmpty())results.addView(text("Нет разрешённых связей явных ответов.",13));
                    replySection.addView(text("Неразрешённых ответов: "+report.unresolvedReplies+" · без корректного интервала: "+report.invalidReplyTimes+" · ответы себе: "+report.selfReplies,13));
                    if(pairs.size()>20)replySection.addView(text("Показаны 20 самых частых направлений.",13));
                    LinearLayout conduct=reportSection("Поступки и формулировки");
                    conduct.addView(text(report.behavior.summary(),14));
                    for(BehaviorScan.Example example:report.behavior.evidence){
                        DeepChatContext.Source src=example.source;
                        Button link=button(BehaviorScan.LABELS[example.category]+" · "+src.author+"\n"+src.body);
                        link.setAllCaps(false);conduct.addView(link);
                        link.setOnClickListener(v->{setResult(RESULT_OK,new Intent().putExtra("archive",archive).putExtra("message",src.id));finish();});
                    }
                });
            }catch(Exception failure){runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();status.setText("Не удалось прочитать архив.");});}
        });
    }
    private void findEvidence(String q){
        if(busy||AnalystBackgroundService.running()||stopped.get()||q==null||q.trim().isEmpty())return;
        busy("Подбираю источники из локального архива…");results.removeAllViews();
        worker.execute(()->{
            try{
                DeepChatContext first=DeepChatContext.read(getDatabasePath(DeepChatContext.dbName(archive)),q,taskCancel);
                final DualAnalystContext dual;
                if(compareArchive!=null&&!taskCancel.get()){
                    DeepChatContext second=DeepChatContext.read(getDatabasePath(DeepChatContext.dbName(compareArchive)),q,taskCancel);
                    dual=DualAnalystContext.combine(archive,first,compareArchive,second);
                }else dual=null;
                DeepChatContext context=dual==null?first:dual.context;
                runOnUiThread(()->{
                    if(stopped.get())return;busy=false;refresh();
                    if(taskCancel.get()){status.setText("Операция отменена.");return;}
                    results.addView(text("Подборка источников · без нейросети",18));revealResults();
                    results.addView(text("Это найденные сообщения, а не готовый смысловой вывод. Проверь контекст каждой цитаты.",14));
                    results.addView(text(context.method+" · "+context.sources.size()+" выдержек из "+context.total+" сообщений",13));
                    if(context.sources.isEmpty())results.addView(text("Подходящих сообщений нет.",14));
                    else if(!context.hasTopicEvidence){
                        TextView notice=text("Прямые совпадения не найдены. Ниже — только резервная выборка, не подтверждение темы.",14);
                        notice.setTextColor(palette.accent);results.addView(notice);
                    }
                    appendSourcePreview(context.sources,java.util.Collections.emptySet(),
                        dual==null?java.util.Collections.emptyMap():dual.links,false);
                    if(!context.sources.isEmpty())appendFollowup(archive,compareArchive,q);
                    rememberAnalysis(q,"Поиск без ИИ",context.method+" · "+context.sources.size()+" выдержек из "+context.total+" сообщений",
                        context.sources,dual==null?java.util.Collections.emptyMap():dual.links,false);
                });
            }catch(Exception failure){runOnUiThread(()->{
                if(stopped.get())return;busy=false;refresh();
                status.setText(taskCancel.get()?"Операция отменена.":"Не удалось подобрать сообщения.");
            });}
        });
    }
    private void summarizeSpeech(){
        if(speechTranscript==null||busy||AnalystBackgroundService.running())return;
        applyAutomatic(false);refresh();
        if(!runtimeAvailable()||!canStartModel()){status.setText("Для конспекта нужна подходящая установленная модель анализа.");return;}
        final int index=selectedModel;final File selected=model;
        final java.util.List<String> fragments=TranscriptSummary.split(speechTranscript,AnalystModelCatalog.shortContext(index)?480:1400);
        if(!MODEL_BUSY.compareAndSet(false,true)){status.setText("Предыдущий запрос ещё завершается.");return;}
        busy("Готовлю конспект по "+fragments.size()+" фрагментам…");
        speechSummaryAction.setEnabled(false);results.removeAllViews();
        submitModelTask(()->{
            try{
                verifyModelForRun(index,selected);
                java.lang.reflect.Method generate=Class.forName("org.openarchive.telegram.LocalLlmRuntime").getMethod("generate",String.class,String.class,AtomicBoolean.class);
                StringBuilder answer=new StringBuilder();int missing=0;
                for(int i=0;i<fragments.size();i++){
                    if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
                    final int part=i+1;
                    runOnUiThread(()->{if(!stopped.get()&&!taskCancel.get())status.setText("Конспект: "+part+"/"+fragments.size());});
                    String value=(String)generate.invoke(null,selected.getAbsolutePath(),TranscriptSummary.prompt(fragments.get(i),part,fragments.size()),taskCancel);
                    if(taskCancel.get())throw new IOException("Cancelled");
                    if(value==null||value.trim().isEmpty()){missing++;value="Модель не вернула текст.";}
                    if(value.length()>1600){value=DeepChatContext.clip(value,1600)+" [вывод сокращён]";}
                    if(answer.length()>0)answer.append("\n\n");
                    answer.append("Фрагмент ").append(part).append("\n").append(value);
                }
                final String notes=answer.toString();final int failed=missing;
                runOnUiThread(()->{
                    if(stopped.get())return;busy=false;refresh();
                    if(taskCancel.get()){status.setText("Операция отменена.");return;}
                    results.addView(text("Конспект расшифровки · по фрагментам",18));
                    results.addView(text("Источник: сообщение #"+speechMessage+" · вложение #"+speechAttachment+". Обработано "+fragments.size()+" фрагментов; пустых ответов: "+failed+". Это вывод ИИ, не оригинальная цитата.",13));
                    TextView output=text(notes,15);output.setTextIsSelectable(true);results.addView(output);
                    Button saveSummary=button("Сохранить конспект в заметки");results.addView(saveSummary);
                    saveSummary.setEnabled(failed<fragments.size()&&!notes.trim().isEmpty());
                    saveSummary.setOnClickListener(v->{
                        if(busy||stopped.get())return;
                        saveSummary.setEnabled(false);
                        final String body=(speechCorrected?"Конспект ИИ по расшифровке с ручными исправлениями":"Конспект ИИ по автоматической расшифровке")+" (не оригинальная цитата) · сообщение #"+speechMessage+" · вложение #"+speechAttachment+"\n\n"+notes;
                        worker.execute(()->{
                            long stored=-1;
                            try(SavedStore store=new SavedStore(this)){stored=store.addGeneratedNoteOnce(body,archive,speechMessage);}
                            catch(Exception ignored){}
                            final boolean success=stored>0;
                            runOnUiThread(()->{
                                if(stopped.get())return;
                                saveSummary.setText(success?"Конспект сохранён":"Повторить сохранение");
                                saveSummary.setEnabled(!success);
                            });
                        });
                    });
                    Button origin=button("Открыть исходное сообщение");results.addView(origin);
                    origin.setOnClickListener(v->{setResult(RESULT_OK,new Intent().putExtra("archive",archive).putExtra("message",speechMessage));finish();});
                    revealResults();
                });
            }catch(Exception|LinkageError|OutOfMemoryError error){runOnUiThread(()->{
                if(!stopped.get()){busy=false;refresh();status.setText(modelFailure(error,"Не удалось составить конспект расшифровки."));}
            });}
        });
    }
    private void analyze(){
        String q=question.getText().toString().trim();if(q.isEmpty()||busy||AnalystBackgroundService.running())return;
        if(factualQuestion()){analyzeFacts(q);return;}
        applyAutomatic(false);refresh();
        if(autoUnavailable()){findEvidence(q);return;}
        if(!runtimeAvailable()||!AnalystModelCatalog.installed(model,selectedModel)){findEvidence(q);return;}
        if(!canStartModel()){
            android.app.AlertDialog.Builder fallback=new FontDialog.Builder(this).setTitle("ИИ сейчас недоступен").setMessage(status.getText()+"\nМожно найти исходные сообщения без модели.")
                .setNegativeButton("Закрыть",null).setPositiveButton("Найти источники",(d,n)->{if(!busy)findEvidence(q);});
            int alternative=deviceFit().lightweightAlternative(getNoBackupFilesDir(),selectedModel);
            if(alternative>=0)fallback.setNeutralButton("Экспериментальная Qwen",(d,n)->selectModel(alternative));
            fallback.show();return;
        }
        if(!MODEL_BUSY.compareAndSet(false,true)){status.setText("Предыдущий запрос ещё завершает работу.");return;}
        busy("Подбираю сообщения, затем запускаю модель…");results.removeAllViews();
        submitModelTask(()->{
            try{
                java.util.List<String> parts=AnalystQuestionParts.lightweight(AnalystModelCatalog.key(selectedModel))&&compareArchive==null?
                    AnalystQuestionParts.split(q):java.util.Collections.singletonList(q);
                java.io.File selectedDatabase=getDatabasePath(DeepChatContext.dbName(archive));
                DeepChatContext first=DeepChatContext.read(selectedDatabase,parts.get(0),taskCancel);
                final DualAnalystContext dual;
                if(compareArchive!=null){
                    if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
                    DeepChatContext second=DeepChatContext.read(getDatabasePath(DeepChatContext.dbName(compareArchive)),q,taskCancel);
                    dual=DualAnalystContext.combine(archive,first,compareArchive,second);
                }else dual=null;
                DeepChatContext context=dual==null?first:dual.context;
                if(taskCancel.get())throw new IOException("Cancelled");
                if(stopped.get())return;
                if(parts.size()==1&&(!context.hasTopicEvidence||context.sources.isEmpty())){
                    runOnUiThread(()->{
                        if(stopped.get())return;
                        busy=false;refresh();
                        if(taskCancel.get()){status.setText("Операция отменена.");return;}
                        results.removeAllViews();
                        results.addView(text("Недостаточно тематических источников",18));revealResults();
                        results.addView(text("ИИ не запускался: поиск не нашёл достаточных совпадений"+(dual!=null?" в обеих переписках":"")+". Измените вопрос или откройте ограниченную выборку без ИИ.",14));
                        Button evidence=button("Посмотреть выборку без ИИ");results.addView(evidence);
                        evidence.setOnClickListener(v->{if(!busy)findEvidence(q);});
                    });return;
                }
                verifyModelForRun();
                String prompt=AnalystModelCatalog.shortContext(selectedModel)?context.compactPrompt(q,dual!=null):dual==null?context.prompt(q):dual.prompt(q);
                Class<?> runtime=Class.forName("org.openarchive.telegram.LocalLlmRuntime");
                final boolean lightweight=AnalystQuestionParts.lightweight(AnalystModelCatalog.key(selectedModel));
                final String usedModel=selectedModel==AnalystModelCatalog.CUSTOM?"Своя модель":AnalystModelCatalog.MODELS[selectedModel].label;
                String response;boolean missingPart=false;int quoteWarnings=0;
                final java.util.Set<String> numericWarnings=new java.util.LinkedHashSet<>();
                final java.util.List<DeepChatContext.Source> sentSources=new java.util.ArrayList<>();
                final java.util.Set<Long> cited;
                final boolean unknown;
                if(parts.size()>1){
                    AnalystPartEvidence evidence=new AnalystPartEvidence();
                    java.util.LinkedHashMap<Long,DeepChatContext.Source> sentById=new java.util.LinkedHashMap<>();
                    StringBuilder joined=new StringBuilder();
                    java.lang.reflect.Method generate=runtime.getMethod("generate",String.class,String.class,AtomicBoolean.class);
                    for(int n=0;n<parts.size();n++){
                        if(taskCancel.get()||stopped.get())throw new IOException("Cancelled");
                        String part=parts.get(n);
                        DeepChatContext item=n==0?first:DeepChatContext.read(selectedDatabase,part,taskCancel);
                        if(taskCancel.get())throw new IOException("Cancelled");
                        String partPrompt="";
                        String partAnswer=null;
                        if(item.hasTopicEvidence&&!item.sources.isEmpty()){
                            partPrompt=AnalystModelCatalog.shortContext(selectedModel)?item.compactPrompt(part,false):item.prompt(part);
                            partAnswer=AnalystAnswerRecovery.answer(partPrompt,lightweight,taskCancel,
                                input->(String)generate.invoke(null,model.getAbsolutePath(),input,taskCancel));
                            for(DeepChatContext.Source src:item.sources)
                                if(DeepChatContext.sentSource(partPrompt,src.id))sentById.putIfAbsent(src.id,src);
                        }
                        boolean grounded=evidence.record(partPrompt,partAnswer);
                        if(grounded){
                            numericWarnings.addAll(AnalystNumericEvidence.absent(partAnswer,partPrompt));
                            quoteWarnings+=AnalystQuotationEvidence.unsupportedCount(partAnswer,partPrompt);
                        }
                        if(!AnalystAnswerRecovery.usable(partAnswer,partPrompt)){grounded=false;evidence.incomplete=true;}
                        if(n>0)joined.append("\n\n");
                        joined.append("Вопрос ").append(n+1).append(": ").append(part.replace("[#","［#")).append("\n")
                            .append(grounded?partAnswer:!item.hasTopicEvidence?"Недостаточно тематических источников.":
                                "Ответ не подтверждён номерами источников этой части.");
                    }
                    missingPart=evidence.incomplete;
                    unknown=evidence.unknown;
                    cited=evidence.cited;
                    sentSources.addAll(sentById.values());
                    response=joined.toString();
                }else{
                    java.lang.reflect.Method generate=runtime.getMethod("generate",String.class,String.class,AtomicBoolean.class);
                    response=AnalystAnswerRecovery.answer(prompt,lightweight,taskCancel,
                        input->(String)generate.invoke(null,model.getAbsolutePath(),input,taskCancel));
                    numericWarnings.addAll(AnalystNumericEvidence.absent(response,prompt));
                    quoteWarnings=AnalystQuotationEvidence.unsupportedCount(response,prompt);
                    cited=FullChatModelScan.ids(response==null?"":response);
                    unknown=!DeepChatContext.unknownCitations(response==null?"":response,prompt).isEmpty();
                    for(DeepChatContext.Source src:context.sources)
                        if(DeepChatContext.sentSource(prompt,src.id))sentSources.add(src);
                }
                final boolean incomplete=missingPart;
                final int suspectQuotes=quoteWarnings;
                if(taskCancel.get())throw new IOException("Cancelled");
                if(stopped.get())return;
                final String answer=response==null?"":response.trim();
                runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();results.removeAllViews();
                    boolean missingSide=dual!=null&&!dual.citesBoth(answer,prompt);
                    boolean repeated=AnalystAnswerRecovery.repeatedSources(answer);
                    boolean unsupported=answer.isEmpty()||cited.isEmpty()||unknown||missingSide||incomplete||repeated||!numericWarnings.isEmpty()||suspectQuotes>0||
                        (parts.size()==1&&!AnalystAnswerRecovery.usable(answer,prompt));
                    results.addView(text(unsupported?"Ответ требует проверки":"Ответ модели · сверены номера цитат",18));revealResults();
                    results.addView(text("Использована модель: "+usedModel,13));
                    if(repeated)results.addView(text("Модель повторила список реплик вместо содержательного ответа. Проверь источники.",14));
                    if(answer.isEmpty())results.addView(text("Модель не вернула итоговый текст. Ниже доступны найденные источники.",14));
                    if(incomplete)results.addView(text("Не все части запроса получили ссылки на источники.",14));
                    if(missingSide)results.addView(text("Нет ссылок на обе переписки. Сравнение не подтверждено.",14));
                    if(unknown)results.addView(text("Ответ содержит неизвестные номера источников.",14));
                    java.util.List<String> reviewWarnings=new java.util.ArrayList<>();
                    if(repeated)reviewWarnings.add("Модель повторила список реплик.");
                    if(incomplete)reviewWarnings.add("Не все части вопроса подтверждены ссылками.");
                    if(missingSide)reviewWarnings.add("Нет подтверждения по обеим перепискам.");
                    if(unknown)reviewWarnings.add("Есть неизвестные номера источников.");
                    if(cited.isEmpty())reviewWarnings.add("Нет ссылок на конкретные сообщения.");
                    if(suspectQuotes>0){
                        String warning="Проверь цитаты: "+suspectQuotes+" фрагм. в кавычках не найдены дословно в соответствующих выдержках. Возможны сокращение, пересказ или ошибка модели.";
                        reviewWarnings.add(warning);results.addView(text(warning,14));
                    }
                    if(!numericWarnings.isEmpty()){
                        java.util.List<String> values=new java.util.ArrayList<>(numericWarnings);
                        String preview=String.join(", ",values.subList(0,Math.min(6,values.size())));
                        if(values.size()>6)preview+=" и ещё "+(values.size()-6);
                        String warning="Проверь числа и даты: "+preview+". Они не найдены в соответствующих процитированных выдержках. Возможны вычисления, иной формат или ошибка модели.";
                        reviewWarnings.add(warning);results.addView(text(warning,14));
                    }
                    if(!answer.isEmpty()&&cited.isEmpty())results.addView(text("Ответ не ссылается на конкретные сообщения.",14));
                    if(!unsupported)results.addView(text("Номера существуют в выборке; это не проверка смысла или истинности вывода.",13));
                    if(AnalystQuestionParts.lightweight(AnalystModelCatalog.key(selectedModel)))results.addView(text("Экспериментальная модель: может ошибаться в авторстве, даже если номер цитаты существует.",14));
                    if(AnalystModelCatalog.shortContext(selectedModel))results.addView(text("Быстрый режим: до 4 цитат. Все модели экспериментальные; проверь смысл ответа по оригиналам.",13));
                    if(!answer.isEmpty()){
                        TextView responseText=text(DeepChatContext.clip(answer,16000),15);
                        responseText.setTextIsSelectable(true);results.addView(responseText);
                    }
                    String method=parts.size()>1?"Независимый поиск для каждой части вопроса":context.method;
                    results.addView(text(method+" · "+sentSources.size()+" выдержек из "+context.total+" сообщений",13));
                    appendSourcePreview(sentSources,cited,dual==null?java.util.Collections.emptyMap():dual.links,true);
                    if(!sentSources.isEmpty()&&!answer.isEmpty())appendFollowup(archive,compareArchive,q);
                    if(!answer.isEmpty())rememberAnalysis(q,unsupported?"Ответ требует проверки":"Ответ модели",answer,
                        sentSources,dual==null?java.util.Collections.emptyMap():dual.links,true,
                        reviewWarnings.isEmpty()?(unsupported?"Ответ требует проверки по оригиналу.":"Номера существуют в выборке; смысл и истинность вывода не проверены."):String.join("\n",reviewWarnings));
                    if(unsupported){
                        Button retry=button("Все найденные источники без ИИ");results.addView(retry);
                        retry.setOnClickListener(v->{if(!busy)findEvidence(q);});
                    }
                });
            }catch(Exception|LinkageError|OutOfMemoryError error){runOnUiThread(()->{if(stopped.get())return;busy=false;refresh();status.setText(modelFailure(error,"Не удалось выполнить анализ: проверь совместимость модели и доступную память."));
                if(!taskCancel.get()){
                    Button retry=button("Посмотреть источники без ИИ");results.addView(retry);
                    retry.setOnClickListener(v->{if(!busy)findEvidence(q);});
                }});}
        });
    }
    @Override protected void onResume(){super.onResume();activityVisible=true;if(backgroundAction!=null)restartBackgroundPoll();}
    @Override protected void onPause(){activityVisible=false;backgroundUi.removeCallbacks(backgroundPoll);if(results!=null){results.animate().cancel();results.setAlpha(1f);}if(stageIndicator!=null)stageIndicator.stopPulse();super.onPause();}
    @Override protected void onDestroy(){stopped.set(true);backgroundUi.removeCallbacks(backgroundPoll);taskCancel.set(true);for(Runnable queued:worker.shutdownNow())if(queued instanceof AnalystTaskLease)((AnalystTaskLease)queued).discard();super.onDestroy();}
}
