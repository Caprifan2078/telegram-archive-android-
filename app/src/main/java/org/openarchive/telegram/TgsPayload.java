package org.openarchive.telegram;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/** Telegram .tgs = GZIP-compressed Lottie JSON. Fully offline; enforce input and inflation limits. */
final class TgsPayload {
    static final int MAX_COMPRESSED=256*1024;
    static final int MAX_JSON=2*1024*1024;
    private TgsPayload(){}
    private static void checkInterrupted() throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Чтение TGS прервано");
    }
    static String decode(InputStream input) throws IOException {
        if(input==null)throw new IOException("TGS не найден");
        FilterInputStream bounded=new FilterInputStream(input){
            long readBytes=0;
            @Override public int read() throws IOException {
                checkInterrupted();
                int b=super.read();checkInterrupted();if(b>=0 && ++readBytes>MAX_COMPRESSED)throw new IOException("TGS слишком велик");return b;
            }
            @Override public int read(byte[] data,int offset,int size)throws IOException {
                if(size==0)return 0;
                checkInterrupted();
                int n=in.read(data,offset,size);
                checkInterrupted();
                if(n==0||n>size||n< -1)throw new IOException("Нет прогресса чтения TGS");
                if(n>0 && (readBytes+=n)>MAX_COMPRESSED)throw new IOException("TGS слишком велик");
                return n;
            }
        };
        try(GZIPInputStream gzip=new GZIPInputStream(bounded);
            ByteArrayOutputStream result=new ByteArrayOutputStream(64*1024)){
            byte[] block=new byte[8192];int n;
            while(true){
                checkInterrupted();
                n=gzip.read(block);
                checkInterrupted();
                if(n==-1)break;
                if(n==0)throw new IOException("Нет прогресса распаковки TGS");
                if(result.size()+n>MAX_JSON)throw new IOException("TGS распаковывается слишком сильно");
                result.write(block,0,n);
            }
            checkInterrupted();
            // ByteArrayOutputStream.toString(Charset) is absent on older Android.
            return new String(result.toByteArray(),StandardCharsets.UTF_8);
        }
    }
}
