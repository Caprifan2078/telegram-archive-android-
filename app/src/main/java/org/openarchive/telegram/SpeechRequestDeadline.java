package org.openarchive.telegram;

/** One cancellable deadline per speech request phase. Main-thread only. */
final class SpeechRequestDeadline {
    interface Scheduler {
        void post(Runnable action,long delayMs);
        void remove(Runnable action);
    }
    private final Scheduler scheduler;
    private Runnable pending;

    SpeechRequestDeadline(Scheduler scheduler){this.scheduler=scheduler;}

    void arm(long delayMs,Runnable action){
        clear();
        Runnable task=new Runnable(){
            @Override public void run(){
                if(pending!=this)return;
                pending=null;
                action.run();
            }
        };
        pending=task;
        scheduler.post(task,delayMs);
    }
    void clear(){
        Runnable old=pending;
        pending=null;
        if(old!=null)scheduler.remove(old);
    }
}
