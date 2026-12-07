package org.openarchive.telegram;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;

/** Fixed public model only. No chat, question, token, or user data enters network request. */
final class AnalystModelDownload {
    static final String URL="https://huggingface.co/litert-community/Qwen3-0.6B/resolve/dd97997951bb15a2a71f539ba17f604707c0b11a/Qwen3-0.6B.litertlm";
    static final long SIZE=614236160L;
    static final String SHA="555579ff2f4fd13379abe69c1c3ab5200f7338bc92471557f1d6614a6e5ab0b4";
    static boolean allowed(URI u){
        String h=u.getHost();
        return "https".equalsIgnoreCase(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&h!=null&&
            (h.equals("huggingface.co")||h.equals("cdn-lfs.huggingface.co")||h.equals("cdn-lfs-us-1.huggingface.co")||
             h.equals("cdn-lfs.hf.co")||h.equals("cdn-lfs-us-1.hf.co")||h.equals("cas-bridge.xethub.hf.co")||h.equals("cas-bridge.xethub-eu.hf.co")||
             h.equals("cdn-lfs-eu-1.hf.co")||h.equals("us.aws.cdn.hf.co")||h.equals("us.gcp.cdn.hf.co")||
             h.equals("transfer.xethub.hf.co")||h.equals("transfer.xethub-eu.hf.co")||
             h.equals("cas-server.xethub.hf.co")||h.equals("cas-server.xethub-eu.hf.co"));
    }
    private static boolean stopped(AtomicBoolean cancel){
        return cancel.get()||Thread.currentThread().isInterrupted();
    }
    private static void checkCancelled(AtomicBoolean cancel)throws InterruptedIOException{
        if(stopped(cancel))throw new InterruptedIOException("Cancelled");
    }
    /** Revalidate installed catalog models on the worker thread before native inference. */
    static boolean matches(File file,long expectedSize,String expectedSha,AtomicBoolean cancel)throws IOException{
        if(stopped(cancel)||!file.isFile()||expectedSize<=0||file.length()!=expectedSize)return false;
        final MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException impossible){throw new IOException(impossible);}
        byte[] buffer=new byte[262144];long total=0;
        try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
            int n;
            while(!stopped(cancel)&&(n=in.read(buffer))!=-1){
                total+=n;if(total>expectedSize)return false;digest.update(buffer,0,n);
            }
        }
        if(stopped(cancel)||total!=expectedSize||file.length()!=expectedSize)return false;
        StringBuilder hex=new StringBuilder(64);
        for(byte b:digest.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        return expectedSha.equals(hex.toString());
    }
    interface ConnectionOpener {HttpURLConnection open(URI uri)throws IOException;}
    interface RetryPause {void waitFor(long millis,AtomicBoolean cancel)throws IOException;}
    static long retryDelay(int failure){return 1000L<<Math.max(0,Math.min(2,failure));}
    private static void pauseRetry(long millis,AtomicBoolean cancel)throws IOException{
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(millis);
        while(!stopped(cancel)){
            long left=deadline-System.nanoTime();
            if(left<=0)return;
            try{java.util.concurrent.TimeUnit.NANOSECONDS.sleep(Math.min(left,100_000_000L));}
            catch(InterruptedException e){Thread.currentThread().interrupt();InterruptedIOException failure=new InterruptedIOException("Cancelled");failure.initCause(e);throw failure;}
        }
        throw new InterruptedIOException("Cancelled");
    }
    private static final class ProtocolFailure extends IOException {
        ProtocolFailure(String message){super(message);}
    }
    static void fetch(AnalystModelCatalog.Model spec,File model,AtomicBoolean cancel,LongConsumer progress)throws Exception{
        fetch(spec,model,cancel,progress,u->(HttpURLConnection)u.toURL().openConnection());
    }
    /** Keep a partial file within this download operation. Retry at most three
     * times, from the original pinned URL, including on expired CDN redirects.
     * Never publish anything until the complete file passes size and SHA-256. */
    static void fetch(AnalystModelCatalog.Model spec,File model,AtomicBoolean cancel,LongConsumer progress,ConnectionOpener opener)throws Exception{
        fetch(spec,model,cancel,progress,opener,AnalystModelDownload::pauseRetry);
    }
    static void fetch(AnalystModelCatalog.Model spec,File model,AtomicBoolean cancel,LongConsumer progress,ConnectionOpener opener,RetryPause pause)throws Exception{
        fetchPinned(spec.url,spec.size,spec.sha,model,cancel,progress,opener,pause);
    }
    /** Shared exact-length SHA-256 transfer for pinned public Hugging Face assets. */
    static void fetchPinned(String url,long size,String sha,File model,AtomicBoolean cancel,LongConsumer progress)throws Exception{
        fetchPinned(url,size,sha,model,cancel,progress,u->(HttpURLConnection)u.toURL().openConnection(),AnalystModelDownload::pauseRetry);
    }
    static void fetchPinned(String url,long size,String sha,File model,AtomicBoolean cancel,LongConsumer progress,
            ConnectionOpener opener,RetryPause pause)throws Exception{
        File dir=model.getParentFile();
        if(size<=0||size>Long.MAX_VALUE-128L*1024*1024||dir==null||dir.getUsableSpace()<size+128L*1024*1024)
            throw new IOException("Not enough storage");
        File tmp=File.createTempFile("analyst-download-",".tmp",dir);
        try{
            for(int attempt=0;tmp.length()<size;attempt++){
                checkCancelled(cancel);
                try{
                    transfer(url,size,tmp,cancel,progress,opener);
                }catch(ProtocolFailure invalid){
                    throw invalid;
                }catch(IOException transientFailure){
                    checkCancelled(cancel);
                    if(attempt>=3)throw transientFailure;
                    // Do not retry a permanently incomplete download indefinitely.
                    // A new request starts at the exact number of bytes written.
                    if(tmp.length()>size)throw new IOException("Size overflow",transientFailure);
                    // Avoid exhausting all retries during a brief DNS or CDN outage.
                    pause.waitFor(retryDelay(attempt),cancel);
                }
            }
            checkCancelled(cancel);
            boolean verified=matches(tmp,size,sha,cancel);
            checkCancelled(cancel);
            if(!verified)throw new IOException("Integrity check failed");
            try(RandomAccessFile saved=new RandomAccessFile(tmp,"rw")){saved.getFD().sync();}
            checkCancelled(cancel);
            java.nio.file.Files.move(tmp.toPath(),model.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            progress.accept(size);
        }finally{if(tmp.exists())tmp.delete();}
    }
    static boolean validRange(String header,long offset,long size){
        return offset>0&&offset<size&&("bytes "+offset+"-"+(size-1)+"/"+size).equals(header);
    }
    private static void transfer(String address,long size,File tmp,AtomicBoolean cancel,LongConsumer progress,ConnectionOpener opener)throws IOException{
        long offset=tmp.length();
        HttpURLConnection conn=null;
        try{
            URI url=URI.create(address);int code;
            for(int redirects=0;;redirects++){
                checkCancelled(cancel);
                if(redirects>10)throw new ProtocolFailure("Too many redirects");
                if(!allowed(url))throw new ProtocolFailure("Blocked redirect host");
                conn=opener.open(url);
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(20000);conn.setReadTimeout(30000);
                conn.setRequestMethod("GET");conn.setRequestProperty("Accept-Encoding","identity");
                if(offset>0)conn.setRequestProperty("Range","bytes="+offset+"-");
                code=conn.getResponseCode();
                if(code>=300&&code<400){
                    String target=conn.getHeaderField("Location");conn.disconnect();conn=null;
                    if(target==null)throw new ProtocolFailure("Missing redirect");
                    url=url.resolve(target);continue;
                }
                break;
            }
            if(code==206){
                if(!validRange(conn.getHeaderField("Content-Range"),offset,size))throw new ProtocolFailure("Unexpected Content-Range");
            }else if(code==200){
                // Servers may ignore Range. Restart rather than append a full copy.
                offset=0;
            }else if(code==408||code==429||code==500||code==502||code==503||code==504){
                throw new IOException("HTTP "+code);
            }else throw new ProtocolFailure("HTTP "+code);
            String encoding=conn.getHeaderField("Content-Encoding");
            if(encoding!=null&&!encoding.equalsIgnoreCase("identity"))throw new ProtocolFailure("Unexpected content encoding");
            long expected=conn.getContentLengthLong();
            if(expected>=0&&expected!=size-offset)throw new ProtocolFailure("Wrong size");
            try(RandomAccessFile out=new RandomAccessFile(tmp,"rw");InputStream in=new BufferedInputStream(conn.getInputStream())){
                out.setLength(offset);out.seek(offset);
                byte[] buffer=new byte[262144];long total=offset,last=offset;
                progress.accept(total);
                // Stop at the verified expected length. A server that stalls
                // after the last byte cannot force another read to wait for EOF.
                while(total<size){
                    checkCancelled(cancel);
                    int n=in.read(buffer,0,(int)Math.min(buffer.length,size-total));
                    if(n<0)throw new EOFException("Incomplete");
                    if(n==0)throw new IOException("No download progress");
                    out.write(buffer,0,n);total+=n;
                    if(total-last>=2L*1024*1024){progress.accept(total);last=total;}
                }
            }
        }finally{if(conn!=null)conn.disconnect();}
    }
}
