package org.openarchive.telegram;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Bounded streaming copy for decoders that require a private seekable source. */
final class TemporaryArchiveCopy {
    static final long MIB=1024L*1024L, MAX_BYTES=60L*1024L*MIB;
    private static final long CHECK_INTERVAL=16L*MIB;
    static long maxBytesForFree(long free){
        if(free<=0)return 0;
        return Math.min(MAX_BYTES,Math.max(0,free-Math.max(256L*MIB,free/10L)));
    }
    static final class Budget {
        private final LongSupplier free;
        private final long reserve,limit;
        private long written,remaining,nextCheck=CHECK_INTERVAL;
        Budget(LongSupplier free){
            this.free=free;
            long initial=free.getAsLong();
            reserve=Math.max(256L*MIB,Math.max(0,initial)/10L);
            limit=maxBytesForFree(initial);
            remaining=limit;
        }
        void accept(int bytes,String error)throws IOException{
            if(bytes<=0)throw new IOException("Нет прогресса чтения архива");
            if(bytes>limit-written)throw new IOException(error);
            if(written>=nextCheck||bytes>remaining){
                long current=free.getAsLong();
                // Keep the original reserve, even after space has been consumed.
                remaining=Math.min(limit-written,current<=reserve?0:current-reserve);
                nextCheck=written+CHECK_INTERVAL;
            }
            if(bytes>remaining)throw new IOException(error);
            written+=bytes;remaining-=bytes;
        }
        long written(){return written;}
    }
    /** The output must be unbuffered (the caller supplies FileOutputStream).
     * Recheck space at most every 16 MiB, or before exhausting the known allowance.
     * Other processes may still consume storage between checks. */
    static long copy(InputStream in,OutputStream out,LongSupplier free,Runnable checkpoint,
            LongConsumer progress,String spaceError)throws IOException{
        Budget budget=new Budget(free);
        byte[] buffer=new byte[128*1024];
        while(true){
            checkpoint.run();
            int n=in.read(buffer);
            checkpoint.run();
            if(n<0)break;
            budget.accept(n,spaceError);
            out.write(buffer,0,n);
            progress.accept(budget.written());
        }
        return budget.written();
    }
    private TemporaryArchiveCopy(){}
}
