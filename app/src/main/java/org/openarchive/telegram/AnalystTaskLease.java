package org.openarchive.telegram;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Owns a previously acquired shared model lock, including while queued.
 * A discarded task releases it; a running task releases only after native exit. */
final class AnalystTaskLease implements Runnable {
    private final AtomicBoolean lock;
    private final AtomicInteger state=new AtomicInteger();
    private final Runnable task;
    AnalystTaskLease(AtomicBoolean lock,Runnable task){this.lock=lock;this.task=task;}
    @Override public void run(){
        if(!state.compareAndSet(0,1))return;
        try{task.run();}finally{state.set(2);lock.set(false);}
    }
    void discard(){
        if(state.compareAndSet(0,2))lock.set(false);
    }
}
