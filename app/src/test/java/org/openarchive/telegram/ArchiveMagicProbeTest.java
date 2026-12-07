package org.openarchive.telegram;
import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ArchiveMagicProbeTest {
    private static final byte[][] HEADERS={
        {0x37,0x7a,(byte)0xbc,(byte)0xaf,0x27,0x1c,0,4},
        {'P','K',3,4,0,0,0,0},{'P','K',5,6,0,0,0,0},{'P','K',7,8,0,0,0,0},
        {'R','a','r','!',0x1a,7,0,0},{'R','a','r','!',0x1a,7,1,0}
    };
    private static final String[] FORMATS={"7z","zip","zip","zip","rar","rar"};
    @Test public void supportsAllExistingMagicSignaturesAndShortReads()throws Exception{
        for(int i=0;i<HEADERS.length;i++)for(int size=1;size<=8;size++){
            final int max=size;
            ByteArrayInputStream in=new ByteArrayInputStream(HEADERS[i]){
                @Override public synchronized int read(byte[] b,int off,int len){return super.read(b,off,Math.min(max,len));}
            };
            assertEquals(FORMATS[i],ArchiveMagicProbe.detect(in));
        }
    }
    @Test public void nonProgressingSourceFailsOnFirstZeroWithoutSpinning()throws Exception{
        AtomicInteger calls=new AtomicInteger();
        ByteArrayInputStream stalled=new ByteArrayInputStream(HEADERS[1]){
            @Override public synchronized int read(byte[] b,int off,int len){
                if(calls.incrementAndGet()==1)return 0;
                return super.read(b,off,len);
            }
        };
        try{ArchiveMagicProbe.detect(stalled);fail("Invalid zero-progress source accepted");}
        catch(IOException expected){assertTrue(expected.getMessage().contains("Нет прогресса"));}
        assertEquals(1,calls.get());
    }
    @Test public void interruptDuringReadPreservesInterruptAndRejectsSuccess()throws Exception{
        ByteArrayInputStream source=new ByteArrayInputStream(HEADERS[1]){
            @Override public synchronized int read(byte[] b,int off,int len){
                int n=super.read(b,off,len);Thread.currentThread().interrupt();return n;
            }
        };
        try{
            try{ArchiveMagicProbe.detect(source);fail("Interrupt ignored");}
            catch(InterruptedIOException expected){assertTrue(Thread.currentThread().isInterrupted());}
        }finally{Thread.interrupted();}
    }
    @Test public void truncatedAndUnsupportedSourcesFail()throws Exception{
        for(byte[] b:new byte[][]{{},{'P'},{'P','K',3},{'R','a','r','!',0x1a,7},{0,1,2,3,4,5,6,7}}){
            try{ArchiveMagicProbe.detect(new ByteArrayInputStream(b));fail("Invalid signature accepted");}
            catch(IOException expected){}
        }
        try{ArchiveMagicProbe.detect(null);fail("Null source accepted");}catch(IOException expected){}
    }
}
