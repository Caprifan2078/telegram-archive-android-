package org.openarchive.telegram;

import java.io.InterruptedIOException;
import java.util.*;
import java.util.concurrent.*;

/** Reproducible host stress of production PDF cache and cancellation control. */
public final class PdfExportHostCheck {
    private static void cache(){
        Random rng=new Random(284);long count=0;
        for(int scenario=0;scenario<100;scenario++){
            int limit=rng.nextInt(1025),capacity=rng.nextInt(17);
            PdfPreviewCache<Integer,Integer> actual=new PdfPreviewCache<>(limit,capacity);
            List<Integer> order=new ArrayList<>();
            Map<Integer,Integer> weights=new HashMap<>(),values=new HashMap<>();
            long total=0;
            for(int step=0;step<10000;step++){
                int key=rng.nextInt(64),op=rng.nextInt(25);
                if(op<13){
                    int size=rng.nextInt(2049),value=step;
                    actual.put(key,value,size);
                    if(size>0&&size<=limit&&capacity>0){
                        if(order.remove((Integer)key)){total-=weights.remove(key);values.remove(key);}
                        while(!order.isEmpty()&&(order.size()>=capacity||total+size>limit)){
                            int old=order.remove(0);total-=weights.remove(old);values.remove(old);
                        }
                        order.add(key);weights.put(key,size);values.put(key,value);total+=size;
                    }
                }else if(op<24){
                    Integer got=actual.get(key);
                    if(!Objects.equals(got,values.get(key)))throw new AssertionError("Cache value mismatch");
                    if(got!=null){order.remove((Integer)key);order.add(key);}
                }else{actual.clear();order.clear();weights.clear();values.clear();total=0;}
                if(actual.size()!=order.size()||actual.bytes()!=total||total>limit||actual.size()>capacity)
                    throw new AssertionError("Cache accounting");
                count++;
            }
        }
        System.out.println("PASS "+count+" differential weighted LRU operations across 100 budgets");
    }
    private static void cancel()throws Exception{
        ExecutorService pool=Executors.newFixedThreadPool(2);
        int cancelled=0,committed=0;
        try{
            for(int i=0;i<20000;i++){
                PdfExportControl control=new PdfExportControl();
                CyclicBarrier start=new CyclicBarrier(2);
                Future<Boolean> a=pool.submit(()->{start.await();return control.cancel();});
                Future<Boolean> b=pool.submit(()->{start.await();return control.beginCommit();});
                boolean x=a.get(5,TimeUnit.SECONDS),y=b.get(5,TimeUnit.SECONDS);
                if(x==y||control.canCancel()||control.isCancelled()!=x)throw new AssertionError("Race "+i);
                if(x){
                    cancelled++;
                    try{control.check();throw new AssertionError("Missing interrupt");}
                    catch(InterruptedIOException expected){}
                }else{
                    committed++;control.check();
                    if(control.cancel())throw new AssertionError("Commit interrupted");
                }
            }
        }finally{pool.shutdownNow();}
        System.out.println("PASS 20000 actual two-thread races; cancel wins="+cancelled+", commit wins="+committed);
    }
    public static void main(String[] args)throws Exception{cache();cancel();}
}
