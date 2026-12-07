package org.openarchive.telegram;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class HomePreviewQueueTest {
    private static void waitFor(CountDownLatch latch){
        try{assertTrue("timed out",latch.await(10,TimeUnit.SECONDS));}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }

    @Test public void obsoleteBacklogCannotDelayNewGeneration(){
        for(boolean explicitlyDiscard:new boolean[]{false,true}){
            AtomicInteger generation=new AtomicInteger(1),oldQueries=new AtomicInteger();
            CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1),current=new CountDownLatch(1);
            try(HomePreviewQueue q=new HomePreviewQueue(generation::get)){
                q.submit(1,()->{entered.countDown();waitFor(release);});
                waitFor(entered);
                for(int i=0;i<1000;i++)q.submit(1,oldQueries::incrementAndGet);
                generation.set(2);
                if(explicitlyDiscard)q.discardObsolete();
                q.submit(1,oldQueries::incrementAndGet);
                q.submit(2,current::countDown);
                release.countDown();waitFor(current);
                assertEquals(0,oldQueries.get());
            }finally{release.countDown();}
        }
    }

    @Test public void closeDropsPendingQueries(){
        AtomicInteger generation=new AtomicInteger(1),oldQueries=new AtomicInteger();
        CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1),finished=new CountDownLatch(1);
        HomePreviewQueue q=new HomePreviewQueue(generation::get);
        try{
            q.submit(1,()->{
                entered.countDown();
                try{release.await();}catch(InterruptedException expected){Thread.currentThread().interrupt();}
                finally{finished.countDown();}
            });
            waitFor(entered);
            for(int i=0;i<100;i++)q.submit(1,oldQueries::incrementAndGet);
            q.close();waitFor(finished);
            q.submit(1,oldQueries::incrementAndGet);
            assertEquals(0,oldQueries.get());
        }finally{release.countDown();q.close();}
    }
}
