package org.openarchive.telegram;

import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Bounded-progress streaming copy. The caller owns the source; the destination is opened only after a successful nonempty read. */
final class MediaCopyStream {
    interface Destination { OutputStream open() throws IOException; }
    private MediaCopyStream(){}
    static void check(AtomicBoolean cancel)throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted()||(cancel!=null&&cancel.get()))
            throw new InterruptedIOException("Сохранение отменено");
    }
    private static int read(InputStream source,byte[] buffer,AtomicBoolean cancel)throws IOException{
        check(cancel);
        int n=source.read(buffer,0,buffer.length);
        check(cancel);
        if(n==0||n< -1||n>buffer.length)throw new IOException("Некорректное чтение медиа: нет прогресса");
        return n;
    }
    static long copy(InputStream source,Destination destination,byte[] buffer,AtomicBoolean cancel)throws IOException{
        if(buffer==null||buffer.length==0)throw new IllegalArgumentException("Empty copy buffer");
        int n=read(source,buffer,cancel);
        if(n==-1)return 0;
        check(cancel);
        long total=0;
        try(OutputStream output=destination.open()){
            if(output==null)throw new IOException("Нет доступа к файлу назначения");
            do{
                check(cancel);
                output.write(buffer,0,n);
                total+=n;
                n=read(source,buffer,cancel);
            }while(n!=-1);
            check(cancel);
            output.flush();
            check(cancel);
        }
        check(cancel);
        return total;
    }
}
