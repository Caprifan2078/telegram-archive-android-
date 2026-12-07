package org.openarchive.telegram;
import org.junit.Test;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;
public class MediaPreviewWorkTest {
    @Test public void obsoletePreviewsAreRemovedButOtherMediaWorkSurvives(){
        LinkedBlockingQueue<Runnable> queue=new LinkedBlockingQueue<>();
        AtomicInteger played=new AtomicInteger(),decoded=new AtomicInteger();
        Runnable player=played::incrementAndGet;
        queue.add(new MediaPreviewWork(1,()->{throw new AssertionError("obsolete");}));
        queue.add(player);
        queue.add(new MediaPreviewWork(2,decoded::incrementAndGet));
        queue.add(new MediaPreviewWork(1,()->{throw new AssertionError("obsolete");}));
        assertEquals(2,MediaPreviewWork.discardObsolete(queue,2));
        assertEquals(2,queue.size());assertSame(player,queue.poll());
        player.run();queue.poll().run();
        assertEquals(1,played.get());assertEquals(1,decoded.get());
    }
    @Test public void cancellingOneBindingDoesNotCancelReplacement(){
        MediaPreviewWork.Lease old=new MediaPreviewWork.Lease(),current=new MediaPreviewWork.Lease();
        old.cancel();old.cancel();
        assertFalse(old.active());assertTrue(current.active());
    }
    @Test public void cacheIdentitySeparatesSourcesDecodersAndSizes(){
        String original=MediaPreviewWork.cacheKey("archive","file:///one","photo.png","image",270);
        assertEquals(original,MediaPreviewWork.cacheKey("archive","file:///one","photo.png","image",270));
        assertNotEquals(original,MediaPreviewWork.cacheKey("archive","file:///two","photo.png","image",270));
        assertNotEquals(original,MediaPreviewWork.cacheKey("archive","file:///one","photo.png","video",270));
        assertNotEquals(original,MediaPreviewWork.cacheKey("archive","file:///one","photo.png","image",720));
        assertNotEquals(
            MediaPreviewWork.cacheKey("archive","file:///one","photo.png|inline720","image",270),
            MediaPreviewWork.cacheKey("archive","file:///one","photo.png","image",720));
        assertNotEquals(
            MediaPreviewWork.cacheKey("a|b","root","c","image",270),
            MediaPreviewWork.cacheKey("a","root","b|c","image",270));
    }
    @Test public void invalidDimensionsNeverTriggerFullDecode(){
        assertEquals(0,MediaPreviewWork.sampleSize(-1,500,270));
        assertEquals(0,MediaPreviewWork.sampleSize(0,500,270));
        assertEquals(0,MediaPreviewWork.sampleSize(100,100,0));
        assertEquals(1,MediaPreviewWork.sampleSize(100,200,270));
        assertEquals(8,MediaPreviewWork.sampleSize(4000,3000,270));
        assertEquals(16,MediaPreviewWork.sampleSize(8000,6000,270));
        assertEquals(4,MediaPreviewWork.sampleSize(4000,3000,720));
    }
    @Test public void fastNavigationRemovesThousandsOfQueuedDecodes(){
        LinkedBlockingQueue<Runnable> queue=new LinkedBlockingQueue<>();
        for(int i=0;i<5000;i++)queue.add(new MediaPreviewWork(i%5,()->{}));
        assertEquals(4000,MediaPreviewWork.discardObsolete(queue,4));
        assertEquals(1000,queue.size());
        for(Runnable r:queue)assertEquals(4,((MediaPreviewWork)r).generation);
    }
}
