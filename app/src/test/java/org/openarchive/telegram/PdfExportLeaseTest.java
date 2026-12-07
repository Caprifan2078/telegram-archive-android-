package org.openarchive.telegram;
import org.junit.Test;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public final class PdfExportLeaseTest {
    @Test public void staleOwnerCannotReleaseSuccessor(){
        PdfExportControl a=new PdfExportControl(),b=new PdfExportControl();
        try{
            assertTrue(PdfExportLease.acquire(a));assertSame(a,PdfExportLease.current());
            assertFalse(PdfExportLease.acquire(b));assertFalse(PdfExportLease.release(b));
            assertTrue(PdfExportLease.release(a));assertTrue(PdfExportLease.acquire(b));
            assertFalse(PdfExportLease.release(a));assertSame(b,PdfExportLease.current());
        }finally{PdfExportLease.release(a);PdfExportLease.release(b);}
        assertNull(PdfExportLease.current());
    }
    @Test public void twoCompetingActivitiesCannotBothAcquire()throws Exception{
        ExecutorService workers=Executors.newFixedThreadPool(2);
        try{
            for(int i=0;i<1000;i++){
                PdfExportControl a=new PdfExportControl(),b=new PdfExportControl();
                try{
                    CountDownLatch start=new CountDownLatch(1);
                    Future<Boolean> x=workers.submit(()->{start.await();return PdfExportLease.acquire(a);});
                    Future<Boolean> y=workers.submit(()->{start.await();return PdfExportLease.acquire(b);});
                    start.countDown();
                    boolean left=x.get(5,TimeUnit.SECONDS),right=y.get(5,TimeUnit.SECONDS);
                    assertNotEquals(left,right);assertSame(left?a:b,PdfExportLease.current());
                }finally{PdfExportLease.release(a);PdfExportLease.release(b);}
            }
        }finally{workers.shutdownNow();}
        assertNull(PdfExportLease.current());
    }
}
