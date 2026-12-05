package org.openarchive.telegram;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class ImportCancellationHostCheck {
    public static void main(String[] args)throws Exception{
        ExecutorService worker=Executors.newSingleThreadExecutor();
        int passed=0;
        try{
            for(int i=0;i<1000;i++){
                ImportCancellation first=new ImportCancellation(),next=new ImportCancellation();
                CountDownLatch ready=new CountDownLatch(1),proceed=new CountDownLatch(1);
                Future<Boolean> f=worker.submit(()->{
                    first.check();ready.countDown();
                    if(!proceed.await(5,TimeUnit.SECONDS))throw new AssertionError("handoff timed out");
                    try{first.check();return false;}catch(CancellationException expected){return true;}
                });
                if(!ready.await(5,TimeUnit.SECONDS))throw new AssertionError("worker timed out");
                first.cancel();first.cancel();proceed.countDown();
                if(!f.get(5,TimeUnit.SECONDS)||!first.cancelled()||next.cancelled())throw new AssertionError("token isolation");
                worker.submit(()->{next.check();return true;}).get(5,TimeUnit.SECONDS);
                try{ImportCancellation.rethrowIfCancelled(new java.io.IOException("decoder",new CancellationException("cancel")));throw new AssertionError("lost cancellation");}
                catch(CancellationException expected){}
                ImportCancellation.rethrowIfCancelled(new java.io.IOException("wrong password"));
                passed++;
            }
        }finally{worker.shutdownNow();}
        System.out.println("Cancellation isolation stress: "+passed+"/1000");
    }
}
