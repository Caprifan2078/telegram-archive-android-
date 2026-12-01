package org.openarchive.telegram;
import org.junit.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class MediaWorkQueueTest {
    @Test public void obsoletePageDoesNotDecodeAfterNavigation()throws Exception{
        AtomicInteger epoch=new AtomicInteger(1),stale=new AtomicInteger(),fresh=new AtomicInteger();
        CountDownLatch occupied=new CountDownLatch(1),release=new CountDownLatch(1),done=new CountDownLatch(1);
        MediaWorkQueue queue=new MediaWorkQueue(1,epoch::get);
        try{
            queue.execute(()->{occupied.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            assertTrue(occupied.await(5,TimeUnit.SECONDS));
            for(int i=0;i<1000;i++)queue.execute(stale::incrementAndGet);
            epoch.incrementAndGet();
            queue.execute(()->{fresh.incrementAndGet();done.countDown();});
            release.countDown();
            assertTrue(done.await(5,TimeUnit.SECONDS));
            assertEquals(0,stale.get());assertEquals(1,fresh.get());
        }finally{release.countDown();queue.shutdown();}
        queue.execute(()->fail("Closed queue accepted work"));
    }
    @Test public void playbackCanStartWhilePreviewWorkerIsBlocked()throws Exception{
        AtomicInteger epoch=new AtomicInteger(1);
        CountDownLatch occupied=new CountDownLatch(1),release=new CountDownLatch(1),playback=new CountDownLatch(1);
        MediaWorkQueue queue=new MediaWorkQueue(1,epoch::get);
        try{
            queue.execute(()->{occupied.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            assertTrue(occupied.await(5,TimeUnit.SECONDS));
            for(int i=0;i<1000;i++)queue.execute(()->{});
            queue.executeInteractive(playback::countDown);
            assertTrue("Playback must bypass pending previews",playback.await(5,TimeUnit.SECONDS));
        }finally{release.countDown();queue.shutdown();}
    }
    @Test public void stalePrefetchSubmissionCannotBecomeCurrent(){
        AtomicInteger epoch=new AtomicInteger(2),ran=new AtomicInteger();
        CountDownLatch done=new CountDownLatch(1);
        MediaWorkQueue queue=new MediaWorkQueue(1,epoch::get);
        try{
            queue.execute(1,ran::incrementAndGet);
            queue.execute(done::countDown);
            assertTrue(done.await(5,TimeUnit.SECONDS));
            assertEquals(0,ran.get());
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
        finally{queue.shutdown();}
    }
}
