package org.openarchive.telegram;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

/** Decode only for the current page; purge queued work from obsolete pages.
 * Running native/SAF operations may finish, but stale results are still guarded by callers. */
final class MediaWorkQueue {
    private final IntSupplier epoch;
    private final ThreadPoolExecutor pool,interactive;
    private boolean closed;
    private int lastEpoch;
    private boolean epochKnown;
    private final class Job implements Runnable {
        final int generation;
        final Runnable task;
        Job(int generation,Runnable task){this.generation=generation;this.task=task;}
        @Override public void run(){if(generation==epoch.getAsInt())task.run();}
    }
    MediaWorkQueue(int threads,IntSupplier epoch){
        this.epoch=epoch;
        pool=new ThreadPoolExecutor(threads,threads,0L,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<Runnable>());
        interactive=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<Runnable>());
    }
    void execute(Runnable task){submit(epoch.getAsInt(),task,false);}
    void executeInteractive(Runnable task){submit(epoch.getAsInt(),task,true);}
    void execute(int generation,Runnable task){submit(generation,task,false);}
    private synchronized void submit(int generation,Runnable task,boolean urgent){
        if(closed)return;
        int now=epoch.getAsInt();
        if(generation!=now)return;
        if(!epochKnown||lastEpoch!=now){
            pool.getQueue().removeIf(r->((Job)r).generation!=now);
            interactive.getQueue().removeIf(r->((Job)r).generation!=now);
            lastEpoch=now;epochKnown=true;
        }
        (urgent?interactive:pool).execute(new Job(now,task));
    }
    synchronized void shutdown(){
        closed=true;
        pool.shutdownNow();interactive.shutdownNow();
    }
}
