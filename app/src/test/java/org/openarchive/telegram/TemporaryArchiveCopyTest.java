package org.openarchive.telegram;

import java.io.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TemporaryArchiveCopyTest {
    private static final long M=TemporaryArchiveCopy.MIB;
    private static class Source extends InputStream {
        long remaining;int reads;
        Source(long size){remaining=size;}
        @Override public int read(){throw new AssertionError("single-byte read");}
        @Override public int read(byte[] b,int off,int length){
            reads++;if(remaining==0)return -1;
            int n=(int)Math.min(length,remaining);remaining-=n;return n;
        }
    }
    private static class Sink extends OutputStream {
        long size;
        @Override public void write(int b){size++;}
        @Override public void write(byte[] b,int off,int count){size+=count;}
    }
    @Test public void originalReserveRetainedAndExternalStorageDropStopsCopy()throws Exception{
        Sink output=new Sink();
        try{
            TemporaryArchiveCopy.copy(new Source(64*M),output,()->output.size>=16*M?256*M:2048*M-output.size,
                ()->{},n->assertEquals(output.size,n),"space");
            fail("outdated free space accepted");
        }catch(IOException expected){assertEquals("space",expected.getMessage());}
        assertEquals(16*M,output.size);
        assertTrue("Old initial cap alone would allow unsafe writes",TemporaryArchiveCopy.maxBytesForFree(2048*M)>64*M);
    }
    @Test public void retainsTenPercentOfOriginalFreeSpaceAndSixtyGiBCap()throws Exception{
        AtomicLong written=new AtomicLong();
        TemporaryArchiveCopy.Budget b=new TemporaryArchiveCopy.Budget(()->100L*1024*M-written.get());
        for(int i=0;i<60*1024/16;i++){b.accept((int)(16*M),"space");written.addAndGet(16*M);}
        assertEquals(TemporaryArchiveCopy.MAX_BYTES,b.written());
        try{b.accept(1,"space");fail("cap exceeded");}catch(IOException expected){}
        AtomicLong free=new AtomicLong(10L*1024*M);
        TemporaryArchiveCopy.Budget reserve=new TemporaryArchiveCopy.Budget(free::get);
        reserve.accept((int)(16*M),"space");free.set(1024*M);
        try{reserve.accept(1,"space");fail("initial reserve shrank");}catch(IOException expected){}
    }
    @Test public void exactBytesAndProgressOnShortReads()throws Exception{
        byte[] expected=new byte[131073];
        new java.util.Random(12).nextBytes(expected);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        assertEquals(expected.length,TemporaryArchiveCopy.copy(new ByteArrayInputStream(expected),out,
            ()->2048*M-out.size(),()->{},n->assertEquals(out.size(),n),"space"));
        assertArrayEquals(expected,out.toByteArray());
    }
    @Test public void cancelBeforeOpeningReadAndRejectZeroProgress()throws Exception{
        Source source=new Source(12);
        try{TemporaryArchiveCopy.copy(source,new Sink(),()->2048*M,()->{throw new CancellationException();},
            n->{}, "space");fail("cancel ignored");}catch(CancellationException expected){}
        assertEquals(0,source.reads);
        Source broken=new Source(12){@Override public int read(byte[] b,int o,int n){return 0;}};
        try{TemporaryArchiveCopy.copy(broken,new Sink(),()->2048*M,()->{},n->{}, "space");
            fail("zero-progress stream accepted");}catch(IOException expected){}
    }
    @Test public void cancellationArrivingAtEofIsNotReportedAsSuccessfulCopy()throws Exception{
        java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        Source source=new Source(12){
            @Override public int read(byte[] b,int o,int n){
                int count=super.read(b,o,n);
                if(count<0)cancelled.set(true);
                return count;
            }
        };
        Sink output=new Sink();
        try{
            TemporaryArchiveCopy.copy(source,output,()->2048*M,()->{
                if(cancelled.get())throw new CancellationException();
            },n->{}, "space");
            fail("EOF cancellation treated as completed copy");
        }catch(CancellationException expected){}
        assertEquals(12,output.size);
        assertEquals(2,source.reads);
    }
    @Test public void noConfirmedSpaceDoesNotWriteAnyBytes()throws Exception{
        for(long free:new long[]{-1,0,256*M}){
            Sink output=new Sink();
            try{TemporaryArchiveCopy.copy(new Source(1),output,()->free,()->{},n->{}, "space");
                fail("no free space accepted");}catch(IOException expected){assertEquals("space",expected.getMessage());}
            assertEquals(0,output.size);
        }
    }
}
