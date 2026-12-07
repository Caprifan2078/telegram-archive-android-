package org.openarchive.telegram;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

/** One read-only home-summary lane, separate from foreground DB work and media.
 * Submit/discard/close belong to the Activity main thread. The supplied
 * generation must be safe to read from the background thread.
 */
final class HomePreviewQueue implements AutoCloseable {
    private final IntSupplier generation;
    private final ThreadPoolExecutor executor=new ThreadPoolExecutor(
        1,1,0L,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<Runnable>());

    HomePreviewQueue(IntSupplier generation){this.generation=generation;}

    void submit(int token,Runnable action){
        if(token!=generation.getAsInt()||executor.isShutdown())return;
        try{
            executor.execute(new MediaPreviewWork(token,()->{
                if(token==generation.getAsInt()&&!Thread.currentThread().isInterrupted())action.run();
            }));
        }catch(RejectedExecutionException closing){/* Activity is closing */}
    }

    void discardObsolete(){
        MediaPreviewWork.discardObsolete(executor.getQueue(),generation.getAsInt());
    }

    @Override public void close(){executor.shutdownNow();}
}
