package org.openarchive.telegram;

import android.app.Service;
import android.content.Intent;
import android.content.Context;
import android.app.ActivityManager;
import android.net.Uri;
import android.os.*;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Bound, private speech process. No audio is sent to the network. */
public final class InlineSpeechService extends Service {
    static final int START=1, PROGRESS=2, DONE=3, ERROR=4, CANCEL=5;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean cancel=new AtomicBoolean();
    private boolean running;
    private Messenger client;
    private final Messenger inbound=new Messenger(new Handler(Looper.getMainLooper(),this::receive));
    @Override public IBinder onBind(Intent intent){return inbound.getBinder();}
    private boolean receive(Message msg){
        if(msg.what==CANCEL){if(client!=null&&client.equals(msg.replyTo))cancel.set(true);return true;}
        if(msg.what!=START||msg.replyTo==null)return false;
        final Messenger destination=msg.replyTo;
        if(running){reply(destination,ERROR,"Другой файл уже распознаётся");return true;}
        Bundle data=msg.getData();
        final String key=data.getString("key"),uri=data.getString("uri"),model=data.getString("model"),lang=data.getString("language");
        final boolean install=data.getBoolean("install");
        if(!TranscriptStore.valid(key)||uri==null||model==null){reply(destination,ERROR,"Недействительный источник");return true;}
        if(!MediaTranscriptActivity.ENGINE_BUSY.compareAndSet(false,true)){reply(destination,ERROR,"Другая расшифровка ещё выполняется");return true;}
        running=true;client=destination;cancel.set(false);
        worker.execute(()->{
            String result=null,error=null;boolean corrected=false;
            try(TranscriptStore store=new TranscriptStore(this)){
                TranscriptStore.Entry existing=store.get(key);
                if(existing!=null){result=existing.text;corrected=existing.corrected;}
                else{
                    SpeechModelFiles.Spec spec=SpeechModelFiles.byKey(model);
                    Consumer<String> progress=value->{if(!cancel.get())reply(destination,PROGRESS,value);};
                    if(install)SpeechModelFiles.install(getNoBackupFilesDir(),spec,cancel,progress);
                    SpeechModelFiles.cancelled(cancel);
                    if(!SpeechModelFiles.present(getNoBackupFilesDir(),spec))throw new IOException("Сначала скачай модель");
                    if(Build.VERSION.SDK_INT>=29){
                        PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
                        if(power!=null&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE)
                            throw new IOException("Телефон перегрет. Попробуй позже.");
                    }
                    ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
                    ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                    if(am!=null){am.getMemoryInfo(info);
                        if(info.lowMemory||info.availMem<("gigaam".equals(model)?1100L:"tiny".equals(model)?500L:750L)*1024*1024)
                            throw new IOException("Недостаточно свободной памяти");}
                    result=(String)Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",
                        Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class)
                        .invoke(null,this,Uri.parse(uri),model,lang,cancel,progress);
                    SpeechModelFiles.cancelled(cancel);
                    if(result==null||result.trim().isEmpty())throw new IOException("Речь не распознана");
                    TranscriptStore.Entry winner=store.putInitial(key,new TranscriptStore.Entry(result,model,lang,false));
                    result=winner.text;corrected=winner.corrected;
                }
            }catch(Exception|LinkageError|OutOfMemoryError problem){
                Throwable cause=problem instanceof InvocationTargetException&&problem.getCause()!=null?problem.getCause():problem;
                error=cancel.get()?"Отменено":cause instanceof IOException?cause.getMessage():"Не удалось распознать речь";
            }finally{MediaTranscriptActivity.ENGINE_BUSY.set(false);}
            final String output=result,failed=error;final boolean wasCorrected=corrected;
            new Handler(Looper.getMainLooper()).post(()->{
                running=false;client=null;
                if(cancel.get())reply(destination,ERROR,"Отменено");
                else if(failed!=null)reply(destination,ERROR,failed);
                else reply(destination,DONE,output,wasCorrected);
            });
        });return true;
    }
    private static void reply(Messenger receiver,int what,String value){reply(receiver,what,value,false);}
    private static void reply(Messenger receiver,int what,String value,boolean corrected){
        try{
            Message msg=Message.obtain(null,what);Bundle b=new Bundle();b.putString("value",value==null?"":value);b.putBoolean("corrected",corrected);msg.setData(b);receiver.send(msg);
        }catch(RemoteException ignored){}
    }
    @Override public boolean onUnbind(Intent intent){cancel.set(true);return false;}
    @Override public void onDestroy(){cancel.set(true);worker.shutdown();super.onDestroy();}
}
