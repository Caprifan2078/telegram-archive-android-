package org.openarchive.telegram;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Debug;
import android.os.Process;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Test-only coarse PSS/native-heap sampler; reports aggregate peaks, never audio or text. */
final class SpeechMemorySampler implements AutoCloseable {
    private final AtomicBoolean running=new AtomicBoolean(true);
    private final ActivityManager manager;
    private final Thread worker;
    private volatile long peakPssKb;
    private volatile long peakNativeBytes;
    private volatile long minimumAvailableBytes=Long.MAX_VALUE;

    SpeechMemorySampler(Context context){
        manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
        worker=new Thread(()->{
            while(running.get()){
                sample();
                try{Thread.sleep(200);}catch(InterruptedException stopped){break;}
            }
            sample();
        },"speech-memory-sampler");
        worker.setDaemon(true);
        worker.start();
    }

    private void sample(){
        try{peakPssKb=Math.max(peakPssKb,Debug.getPss());}catch(RuntimeException ignored){}
        try{peakNativeBytes=Math.max(peakNativeBytes,Debug.getNativeHeapAllocatedSize());}catch(RuntimeException ignored){}
        if(manager!=null){
            try{
                ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                manager.getMemoryInfo(info);
                minimumAvailableBytes=Math.min(minimumAvailableBytes,info.availMem);
            }catch(RuntimeException ignored){}
        }
    }

    String report(){
        long available=minimumAvailableBytes==Long.MAX_VALUE?-1:minimumAvailableBytes;
        return String.format(Locale.ROOT,"pid=%d peak_pss_mib=%.1f peak_native_mib=%.1f min_system_available_mib=%.1f",
            Process.myPid(),peakPssKb/1024.0,peakNativeBytes/1048576.0,available<0?-1.0:available/1048576.0);
    }

    @Override public void close(){
        if(!running.compareAndSet(true,false))return;
        worker.interrupt();
        try{worker.join(1500);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
    }
}
