package org.openarchive.telegram;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnalystTaskLeaseTest {
    @Test public void discardedQueuedTaskReleasesLockAndCannotRunLater(){
        AtomicBoolean lock=new AtomicBoolean(true),ran=new AtomicBoolean();
        AnalystTaskLease lease=new AnalystTaskLease(lock,()->ran.set(true));
        lease.discard();assertFalse(lock.get());
        assertTrue(lock.compareAndSet(false,true));
        lease.run();lease.discard();
        assertFalse(ran.get());assertTrue("Old task cannot unlock new owner",lock.get());
    }
    @Test public void runningTaskKeepsLockUntilItActuallyExits()throws Exception{
        AtomicBoolean lock=new AtomicBoolean(true);
        CountDownLatch started=new CountDownLatch(1),finish=new CountDownLatch(1);
        AnalystTaskLease lease=new AnalystTaskLease(lock,()->{
            started.countDown();
            try{finish.await();}catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
        });
        Thread worker=new Thread(lease);worker.start();
        try{
            assertTrue(started.await(3,TimeUnit.SECONDS));
            lease.discard();assertTrue(lock.get());
            assertFalse(lock.compareAndSet(false,true));
        }finally{finish.countDown();worker.join(3000);}
        assertFalse(worker.isAlive());assertFalse(lock.get());
    }
    @Test public void shutdownNowDiscardsOnlyWaitingLease()throws Exception{
        ExecutorService executor=Executors.newSingleThreadExecutor();
        AtomicBoolean lock=new AtomicBoolean(true),ran=new AtomicBoolean();
        CountDownLatch entered=new CountDownLatch(1),finish=new CountDownLatch(1);
        try{
            executor.execute(()->{entered.countDown();try{finish.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            assertTrue(entered.await(3,TimeUnit.SECONDS));
            AnalystTaskLease waiting=new AnalystTaskLease(lock,()->ran.set(true));
            executor.execute(waiting);
            for(Runnable pending:executor.shutdownNow())if(pending instanceof AnalystTaskLease)((AnalystTaskLease)pending).discard();
            assertFalse(lock.get());assertFalse(ran.get());
        }finally{finish.countDown();executor.shutdownNow();}
        assertTrue(executor.awaitTermination(3,TimeUnit.SECONDS));
    }
    @Test public void exceptionDoesNotStrandModelLock(){
        AtomicBoolean lock=new AtomicBoolean(true);
        AnalystTaskLease lease=new AnalystTaskLease(lock,()->{throw new IllegalStateException("synthetic");});
        try{lease.run();fail("Expected failure");}catch(IllegalStateException expected){}
        assertFalse(lock.get());
    }
}
