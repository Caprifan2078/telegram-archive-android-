package org.openarchive.telegram;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** Host negative controls and queue/identity policy only; actual Lottie tested on Android. */
public final class TgsPreviewPolicyHostCheck {
    private static void require(boolean value,String label){if(!value)throw new AssertionError(label);}
    public static void main(String[] args){
        final int rounds=1000, perRound=80;
        AtomicInteger discardedReads=new AtomicInteger(), keptActions=new AtomicInteger();
        long discarded=0;
        for(int i=0;i<rounds;i++){
            LinkedBlockingQueue<Runnable> queue=new LinkedBlockingQueue<>();
            // Negative control: old unclassified work was not removed at all.
            AtomicInteger oldReads=new AtomicInteger();
            for(int j=0;j<perRound;j++)queue.add(oldReads::incrementAndGet);
            require(MediaPreviewWork.discardObsolete(queue,i+1)==0,"old work unexpectedly classified");
            while(!queue.isEmpty())queue.remove().run();
            require(oldReads.get()==perRound,"old negative control");
            // New preview uses exactly the production queue wrapper.
            for(int j=0;j<perRound;j++){
                queue.add(new MediaPreviewWork(i,discardedReads::incrementAndGet));
                if(j%20==0)queue.add(keptActions::incrementAndGet);
            }
            queue.add(new MediaPreviewWork(i+1,keptActions::incrementAndGet));
            int removed=MediaPreviewWork.discardObsolete(queue,i+1);
            require(removed==perRound&&queue.size()==5,"discard/preserve count");discarded+=removed;
            while(!queue.isEmpty())queue.remove().run();
        }
        require(discardedReads.get()==0,"obsolete source accessed");
        require(keptActions.get()==5000,"unrelated work lost");
        Set<String> keys=new HashSet<>();
        for(int i=0;i<100_000;i++){
            String archive="a:"+(i%17),path="same/path:"+(i%31)+".tgs";
            String oldA=archive+":"+path,oldB=archive+":"+path;
            require(oldA.equals(oldB),"old cache key negative control");
            String a=MediaPreviewWork.cacheKey(archive,"file:///source/a/"+i,path,"tgs",0);
            String b=MediaPreviewWork.cacheKey(archive,"file:///source/b/"+i,path,"tgs",0);
            require(!a.equals(b)&&keys.add(a)&&keys.add(b),"source key collision");
        }
        System.out.printf("PASS %d queue rounds, %d discarded old previews, %d preserved current/non-preview actions, %d distinct source-aware keys%n",rounds,discarded,keptActions.get(),keys.size());
    }
}
