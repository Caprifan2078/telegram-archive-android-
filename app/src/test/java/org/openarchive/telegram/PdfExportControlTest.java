package org.openarchive.telegram;

import org.junit.Test;
import java.io.InterruptedIOException;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public final class PdfExportControlTest {
    @Test public void cancelBeforeCommitPreventsDestinationWrite()throws Exception{
        PdfExportControl c=new PdfExportControl();
        assertTrue(c.canCancel());assertTrue(c.cancel());assertFalse(c.beginCommit());
        assertTrue(c.isCancelled());assertTrue(c.mediaCancellation().get());assertFalse(c.canCancel());
        try{c.check();fail("Cancellation must interrupt preparation");}catch(InterruptedIOException expected){}
    }
    @Test public void afterCommitCancellationCannotInterruptDestination()throws Exception{
        PdfExportControl c=new PdfExportControl();
        assertTrue(c.beginCommit());assertFalse(c.cancel());assertFalse(c.beginCommit());
        assertFalse(c.isCancelled());assertFalse(c.canCancel());c.check();
    }
    @Test public void competingCommitAndCancellationHaveExactlyOneWinner()throws Exception{
        ExecutorService worker=Executors.newFixedThreadPool(2);
        try{
            for(int i=0;i<1000;i++){
                PdfExportControl c=new PdfExportControl();
                CountDownLatch start=new CountDownLatch(1);
                Future<Boolean> cancel=worker.submit(()->{start.await();return c.cancel();});
                Future<Boolean> commit=worker.submit(()->{start.await();return c.beginCommit();});
                start.countDown();
                boolean cancelled=cancel.get(5,TimeUnit.SECONDS),committed=commit.get(5,TimeUnit.SECONDS);
                assertNotEquals(cancelled,committed);assertEquals(cancelled,c.isCancelled());assertFalse(c.canCancel());
            }
        }finally{worker.shutdownNow();}
    }
}
