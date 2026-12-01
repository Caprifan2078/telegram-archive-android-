package org.openarchive.telegram;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Deterministic stress of actual production policies, not mock algorithms. */
public final class StateMachineStress {
    public static void main(String[] args)throws Exception{
        Random rng=new Random(582026);
        for(int i=0;i<1000000;i++){
            boolean search=rng.nextBoolean();
            int total=rng.nextInt(Integer.MAX_VALUE);
            int offset=total==0?0:rng.nextInt(total);
            int loaded=rng.nextInt(HistoryPagePolicy.cap(search)+1);
            int page=1+rng.nextInt(80);
            int got=HistoryPagePolicy.remaining(offset,loaded,total,search,page);
            long expected=Math.max(0,Math.min((long)page,Math.min((long)total-offset-loaded,HistoryPagePolicy.cap(search)-loaded)));
            if(got!=expected)throw new AssertionError("Page arithmetic "+i);
        }
        AtomicInteger epoch=new AtomicInteger(),stale=new AtomicInteger(),fresh=new AtomicInteger();
        MediaWorkQueue queue=new MediaWorkQueue(2,epoch::get);
        CountDownLatch occupied=new CountDownLatch(2),release=new CountDownLatch(1);
        try{
            for(int i=0;i<2;i++)queue.execute(()->{
                occupied.countDown();
                try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}
            });
            if(!occupied.await(5,TimeUnit.SECONDS))throw new AssertionError("Workers not started");
            for(int generation=0;generation<100;generation++){
                epoch.set(generation);
                for(int i=0;i<1000;i++)queue.execute(stale::incrementAndGet);
            }
            epoch.incrementAndGet();
            CountDownLatch urgent=new CountDownLatch(1),done=new CountDownLatch(1);
            queue.executeInteractive(urgent::countDown);
            if(!urgent.await(5,TimeUnit.SECONDS))throw new AssertionError("Interactive worker blocked");
            queue.execute(()->{fresh.incrementAndGet();done.countDown();});
            release.countDown();
            if(!done.await(5,TimeUnit.SECONDS)||stale.get()!=0||fresh.get()!=1)
                throw new AssertionError("Stale work executed: "+stale.get());
        }finally{release.countDown();queue.shutdown();}
        System.out.println("PASS: 1000000 randomized window cases, 100000 stale media submissions, 100 generations, independent interactive worker");
    }
}
