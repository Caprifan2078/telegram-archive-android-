package org.openarchive.telegram;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

/** Decode only for the current page; purge queued work from obsolete pages.
 * Running native/SAF operations may finish, but stale results are still guarded by callers. */
final class MediaWorkQueue {
    private final IntSupplier epoch;
    private final ThreadPoolExecutor pool;
    private boolean closed;
    private final class Job implements Runnable {
        final int generation;
        final Runnable task;
        Job(int generation,Runnable task){this.generation=generation;this.task=task;}
        @Override public void run(){if(generation==epoch.getAsInt())task.run();}
    }
    MediaWorkQueue(int threads,IntSupplier epoch){
        this.epoch=epoch;
        pool=new ThreadPoolExecutor(threads,threads,0L,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<Runnable>());
    }
    synchronized void execute(Runnable task){
        if(closed)return;
        int now=epoch.getAsInt();
        pool.getQueue().removeIf(r->((Job)r).generation!=now);
        pool.execute(new Job(now,task));
    }
    synchronized void shutdown(){
        closed=true;
        pool.shutdownNow();
    }
}
