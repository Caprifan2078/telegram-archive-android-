package org.openarchive.telegram;

import java.io.*;
import java.util.Arrays;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PdfExportGateTest {
    private static final class Fake implements PdfExportGate.Target {
        final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        int writes,reads,mode;
        Fake(int mode){this.mode=mode;}
        public OutputStream openWrite(){writes++;return bytes;}
        public InputStream openRead()throws IOException{
            reads++;
            byte[] data=bytes.toByteArray();
            if(mode==1)data=Arrays.copyOf(data,data.length-1);
            if(mode==2)data[data.length/2]^=1;
            if(mode==3)data=Arrays.copyOf(data,data.length+1);
            if(mode==4)throw new IOException("Provider refused read");
            if(mode==5)return null;
            final ByteArrayInputStream raw=new ByteArrayInputStream(data);
            if(mode==6)return new InputStream(){
                int calls;
                @Override public int read(){return raw.read();}
                @Override public int read(byte[] b,int off,int len){
                    if(++calls%3==0)return 0;
                    return raw.read(b,off,Math.min(len,101));
                }
            };
            return raw;
        }
    }
    private void run(int mode,boolean good)throws Exception{
        File file=File.createTempFile("qa289-", ".pdf");
        try{
            byte[] original=new byte[PdfExportGate.BUFFER*2+37];
            new Random(289).nextBytes(original);
            try(FileOutputStream out=new FileOutputStream(file)){out.write(original);}
            Fake provider=new Fake(mode);
            PdfExportControl control=new PdfExportControl();
            try{
                PdfExportGate.saveAndVerify(file,provider,control,null);
                assertTrue("Unexpected verified result",good);
            }catch(IOException ex){
                if(good)throw ex;
                assertTrue(ex.getMessage().contains("целостность"));
            }
            assertEquals(1,provider.writes);assertEquals(1,provider.reads);
            assertFalse(control.canCancel());
            assertArrayEquals(original,provider.bytes.toByteArray());
            assertArrayEquals(original,java.nio.file.Files.readAllBytes(file.toPath()));
        }finally{file.delete();}
    }
    @Test public void exactReadback()throws Exception{run(0,true);}
    @Test public void truncatedDestination()throws Exception{run(1,false);}
    @Test public void sameLengthCorruption()throws Exception{run(2,false);}
    @Test public void staleSuffix()throws Exception{run(3,false);}
    @Test public void unreadableDestination()throws Exception{run(4,false);}
    @Test public void nullReadStream()throws Exception{run(5,false);}
    @Test public void shortAndZeroReads()throws Exception{run(6,true);}
    @Test public void cancellationNeverOpensProvider()throws Exception{
        File file=File.createTempFile("qa289-", ".pdf");
        try{
            try(FileOutputStream out=new FileOutputStream(file)){out.write(7);}
            Fake provider=new Fake(0);
            PdfExportControl control=new PdfExportControl();
            assertTrue(control.cancel());
            try{PdfExportGate.saveAndVerify(file,provider,control,null);fail("Expected cancellation");}
            catch(InterruptedIOException expected){}
            assertEquals(0,provider.writes);assertEquals(0,provider.reads);
        }finally{file.delete();}
    }
    @Test public void emptyStageNeverOpensProvider()throws Exception{
        File file=File.createTempFile("qa289-", ".pdf");
        try{
            Fake provider=new Fake(0);
            try{PdfExportGate.saveAndVerify(file,provider,new PdfExportControl(),null);fail("Empty stage");}
            catch(IOException expected){}
            assertEquals(0,provider.writes);assertEquals(0,provider.reads);
        }finally{file.delete();}
    }
}
