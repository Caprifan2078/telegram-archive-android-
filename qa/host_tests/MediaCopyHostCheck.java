package org.openarchive.telegram;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
public final class MediaCopyHostCheck {
    private static int checks;
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
    private static final class Source extends ByteArrayInputStream {
        final int chunk,stop,atCancel; final AtomicBoolean cancel; int reads;
        Source(byte[] data,int chunk,int stop,int atCancel,AtomicBoolean cancel){super(data);this.chunk=chunk;this.stop=stop;this.atCancel=atCancel;this.cancel=cancel;}
        @Override public synchronized int read(byte[] b,int o,int n){
            reads++;if(reads==atCancel)cancel.set(true);if(reads==stop)return 0;
            return super.read(b,o,Math.min(n,chunk));
        }
    }
    private static final class Target implements MediaCopyStream.Destination {
        int opens;final ByteArrayOutputStream out=new ByteArrayOutputStream();
        public OutputStream open(){opens++;return out;}
    }
    public static void main(String[] args)throws Exception{
        Random r=new Random(336);byte[] buffer=new byte[128];
        for(int i=0;i<500;i++){
            byte[] data=new byte[r.nextInt(8192)];r.nextBytes(data);
            for(int chunk:new int[]{1,7,128,8192}){
                Target t=new Target();AtomicBoolean c=new AtomicBoolean();
                long n=MediaCopyStream.copy(new Source(data,chunk,-1,-1,c),t,buffer,c);
                require(n==data.length&&Arrays.equals(data,t.out.toByteArray())&&t.opens==(data.length==0?0:1),"copy");
            }
        }
        byte[] data=new byte[4096];r.nextBytes(data);int chunk=17;
        int calls=(data.length+chunk-1)/chunk+1;
        for(int at=1;at<=calls;at++){
            AtomicBoolean c=new AtomicBoolean();Target t=new Target();Source source=new Source(data,chunk,at,-1,c);
            try{MediaCopyStream.copy(source,t,buffer,c);throw new AssertionError("stall accepted");}
            catch(IOException expected){require(source.reads==at&&t.opens==(at==1?0:1),"stall");}
            c=new AtomicBoolean();t=new Target();source=new Source(data,chunk,-1,at,c);
            try{MediaCopyStream.copy(source,t,buffer,c);throw new AssertionError("cancellation ignored");}
            catch(InterruptedIOException expected){require(source.reads==at&&t.opens==(at==1?0:1),"cancel");}
        }
        for(int bad:new int[]{-2,129,Integer.MAX_VALUE}){
            Target t=new Target();InputStream source=new InputStream(){public int read(){return -1;} public int read(byte[] b,int o,int n){return bad;}};
            try{MediaCopyStream.copy(source,t,buffer,null);throw new AssertionError("invalid count");}
            catch(IOException expected){require(t.opens==0,"invalid count before destination");}
        }
        Target t=new Target();AtomicBoolean c=new AtomicBoolean(true);Source source=new Source(data,1,-1,-1,c);
        try{MediaCopyStream.copy(source,t,buffer,c);throw new AssertionError("pre-cancel");}
        catch(InterruptedIOException expected){require(t.opens==0&&source.reads==0,"pre-cancel");}
        Thread.currentThread().interrupt();
        try{MediaCopyStream.copy(new ByteArrayInputStream(data),t,buffer,null);throw new AssertionError("pre-interrupt");}
        catch(InterruptedIOException expected){require(t.opens==0&&Thread.currentThread().isInterrupted(),"pre-interrupt");}
        finally{Thread.interrupted();}
        AtomicBoolean closing=new AtomicBoolean();
        try{MediaCopyStream.copy(new ByteArrayInputStream(data),()->new ByteArrayOutputStream(){public void close(){closing.set(true);}},buffer,closing);throw new AssertionError("close cancel");}
        catch(InterruptedIOException expected){require(closing.get(),"close cancel");}
        try{MediaCopyStream.copy(new ByteArrayInputStream(data),()->null,buffer,null);throw new AssertionError("null output");}
        catch(IOException expected){require(true,"null output");}
        System.out.println("PASS "+checks+" media copy checks, 2000 byte-identical copies, "+calls+" injected stalls and "+calls+" cancellations");
    }
}
