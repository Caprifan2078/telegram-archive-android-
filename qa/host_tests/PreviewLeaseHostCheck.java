package org.openarchive.telegram;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
public final class PreviewLeaseHostCheck {
    public static void main(String[] args) throws Exception {
        ExecutorService workers=Executors.newFixedThreadPool(2);
        int rounds=1000, perRound=32;
        long obsolete=0,live=0;
        try {
            for(int i=0;i<rounds;i++) {
                CountDownLatch start=new CountDownLatch(1), done=new CountDownLatch(perRound);
                AtomicInteger reads=new AtomicInteger(), wrong=new AtomicInteger();
                for(int n=0;n<perRound;n++) {
                    MediaPreviewWork.Lease lease=new MediaPreviewWork.Lease();
                    final boolean last=n==perRound-1;
                    workers.execute(()->{try {start.await();if(lease.active()){reads.incrementAndGet();if(!last)wrong.incrementAndGet();}}catch(InterruptedException e){Thread.currentThread().interrupt();}finally{done.countDown();}});
                    if(!last){lease.cancel();lease.cancel();}
                }
                start.countDown();
                if(!done.await(5,TimeUnit.SECONDS)||reads.get()!=1||wrong.get()!=0) throw new AssertionError("round "+i);
                obsolete+=perRound-1;live++;
            }
        } finally {workers.shutdownNow();}
        System.out.printf("PASS %d rounds, %d obsolete bindings rejected, %d current bindings preserved%n",rounds,obsolete,live);
    }
}
