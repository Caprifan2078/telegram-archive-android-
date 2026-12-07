package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class SpeechRequestDeadlineTest {
    private static final class Queue implements SpeechRequestDeadline.Scheduler {
        final List<Runnable> tasks=new ArrayList<>();
        long delay;
        @Override public void post(Runnable action,long delayMs){tasks.add(action);delay=delayMs;}
        @Override public void remove(Runnable action){tasks.remove(action);}
    }
    @Test public void replacementRemovesOldCallbackAndRejectsLateExecution(){
        Queue queue=new Queue();SpeechRequestDeadline deadline=new SpeechRequestDeadline(queue);
        AtomicInteger hits=new AtomicInteger();
        deadline.arm(30000,hits::incrementAndGet);
        Runnable stale=queue.tasks.get(0);
        deadline.arm(30000,()->hits.addAndGet(10));
        assertEquals(1,queue.tasks.size());assertEquals(30000L,queue.delay);
        stale.run();assertEquals(0,hits.get());
        queue.tasks.remove(0).run();assertEquals(10,hits.get());
        assertTrue(queue.tasks.isEmpty());
    }
    @Test public void cancellationRemovesCallbackEvenIfItWasAlreadyDequeued(){
        Queue queue=new Queue();SpeechRequestDeadline deadline=new SpeechRequestDeadline(queue);
        AtomicInteger hits=new AtomicInteger();
        deadline.arm(30000,hits::incrementAndGet);
        Runnable stale=queue.tasks.get(0);
        deadline.clear();deadline.clear();stale.run();
        assertTrue(queue.tasks.isEmpty());assertEquals(0,hits.get());
    }
    @Test public void repeatedRequestsNeverAccumulatePendingTimers(){
        Queue queue=new Queue();SpeechRequestDeadline deadline=new SpeechRequestDeadline(queue);
        AtomicInteger hits=new AtomicInteger();
        for(int i=0;i<10000;i++){
            deadline.arm(30000,hits::incrementAndGet);
            deadline.arm(30000,hits::incrementAndGet);
            deadline.arm(30000,hits::incrementAndGet);
            assertEquals(1,queue.tasks.size());
            deadline.clear();assertTrue(queue.tasks.isEmpty());
        }
        assertEquals(0,hits.get());
    }
}
