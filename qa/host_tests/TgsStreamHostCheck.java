package org.openarchive.telegram;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;
public final class TgsStreamHostCheck {
    private static int checks;
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
    private static byte[] gzip(String text)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(GZIPOutputStream out=new GZIPOutputStream(bytes)){out.write(text.getBytes(StandardCharsets.UTF_8));}
        return bytes.toByteArray();
    }
    private static class Source extends ByteArrayInputStream {
        final int fragment,zeroAt,interruptAt;int calls,bulkCalls;
        Source(byte[] bytes,int fragment,int zeroAt,int interruptAt){super(bytes);this.fragment=fragment;this.zeroAt=zeroAt;this.interruptAt=interruptAt;}
        private void before(){if(++calls==interruptAt)Thread.currentThread().interrupt();}
        @Override public synchronized int read(){before();return super.read();}
        @Override public synchronized int read(byte[] b,int off,int len){before();if(++bulkCalls==zeroAt)return 0;return super.read(b,off,Math.min(fragment,len));}
    }
    public static void main(String[] args)throws Exception{
        Random random=new Random(330);
        for(int i=0;i<1000;i++){
            String text="{\"layers\":[],\"label\":\"Привет "+i+" "+"x".repeat(random.nextInt(4096))+"\"}";
            byte[] data=gzip(text);
            for(int chunk:new int[]{1,2,7,128,8192}){
                require(text.equals(TgsPayload.decode(new Source(data,chunk,-1,-1))),"round trip");
            }
        }
        String text="{\"layers\":[]}";byte[] data=gzip(text);
        Source baseline=new Source(data,1,-1,-1);
        require(text.equals(TgsPayload.decode(baseline)),"baseline");
        for(int n=1;n<=baseline.bulkCalls;n++){
            Source source=new Source(data,1,n,-1);
            try{TgsPayload.decode(source);throw new AssertionError("zero progress accepted at "+n);}
            catch(IOException expected){require(source.bulkCalls==n,"continued after stalled read");}
        }
        for(int n=1;n<=baseline.calls;n++){
            Source source=new Source(data,1,-1,n);
            try{TgsPayload.decode(source);throw new AssertionError("interrupt ignored at "+n);}
            catch(InterruptedIOException expected){require(Thread.currentThread().isInterrupted()&&source.calls==n,"continued after interrupt");}
            finally{Thread.interrupted();}
        }
        Source before=new Source(data,1,-1,-1);
        Thread.currentThread().interrupt();
        try{TgsPayload.decode(before);throw new AssertionError("pre-interrupt ignored");}
        catch(InterruptedIOException expected){require(before.calls==0&&Thread.currentThread().isInterrupted(),"pre-interrupt read");}
        finally{Thread.interrupted();}
        for(int n=0;n<data.length;n++){
            try{TgsPayload.decode(new ByteArrayInputStream(Arrays.copyOf(data,n)));throw new AssertionError("truncated gzip accepted "+n);}
            catch(IOException expected){require(true,"truncated");}
        }
        String exact="{\"a\":\""+"x".repeat(TgsPayload.MAX_JSON-8)+"\"}";
        require(exact.length()==TgsPayload.MAX_JSON&&exact.equals(TgsPayload.decode(new ByteArrayInputStream(gzip(exact)))),"exact inflated limit");
        try{TgsPayload.decode(new ByteArrayInputStream(gzip(exact.replace("\"}","x\"}"))));throw new AssertionError("inflation limit ignored");}catch(IOException expected){require(true,"inflation");}
        System.out.printf("PASS %d checks; 5000 valid fragmented gzip decodes, %d zero-progress sites, %d interruption sites, %d truncated lengths%n",checks,baseline.bulkCalls,baseline.calls,data.length);
    }
}
