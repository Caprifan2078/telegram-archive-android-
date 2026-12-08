package org.openarchive.telegram;
import static org.junit.Assert.*;
import org.junit.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;
public class TgsPayloadTest {
    private static byte[] gz(String text)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(GZIPOutputStream g=new GZIPOutputStream(b)){g.write(text.getBytes(StandardCharsets.UTF_8));}
        return b.toByteArray();
    }
    @Test public void validLottieIsDecodedOffline()throws Exception{
        String json="{\"v\":\"5.6.6\",\"fr\":60,\"ip\":0,\"op\":120,\"layers\":[]}";
        assertEquals(json,TgsPayload.decode(new ByteArrayInputStream(gz(json))));
    }
    @Test public void stalledInputFailsBeforeSecondBulkRead()throws Exception{
        byte[] bytes=gz("{\"layers\":[]}");
        java.util.concurrent.atomic.AtomicInteger reads=new java.util.concurrent.atomic.AtomicInteger();
        ByteArrayInputStream source=new ByteArrayInputStream(bytes){
            @Override public synchronized int read(byte[] b,int o,int n){
                if(reads.incrementAndGet()==1)return 0;
                return super.read(b,o,n);
            }
        };
        try{TgsPayload.decode(source);fail("Zero-progress source accepted");}
        catch(IOException expected){assertTrue(expected.getMessage().contains("Нет прогресса"));}
        assertEquals(1,reads.get());
    }
    @Test public void interruptedReadCannotReturnSuccessfulSticker()throws Exception{
        ByteArrayInputStream source=new ByteArrayInputStream(gz("{\"layers\":[]}")){
            @Override public synchronized int read(byte[] b,int o,int n){
                Thread.currentThread().interrupt();return super.read(b,o,n);
            }
        };
        try{
            try{TgsPayload.decode(source);fail("Interrupt ignored");}
            catch(InterruptedIOException expected){assertTrue(Thread.currentThread().isInterrupted());}
        }finally{Thread.interrupted();}
    }
    @Test public void invalidGzipIsRejected()throws Exception{
        try{TgsPayload.decode(new ByteArrayInputStream(new byte[]{1,2,3}));fail();}
        catch(IOException expected){}
    }
    @Test public void decompressionBombIsRejected()throws Exception{
        String huge="x".repeat(TgsPayload.MAX_JSON+100);
        try{TgsPayload.decode(new ByteArrayInputStream(gz(huge)));fail();}
        catch(IOException expected){assertTrue(expected.getMessage().contains("слишком"));}
    }
    @Test public void rawUncompressedFileIsNotMistakenForTgs()throws Exception{
        try{TgsPayload.decode(new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8)));fail();}
        catch(IOException expected){}
    }
}
