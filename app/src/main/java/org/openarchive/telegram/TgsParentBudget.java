package org.openarchive.telegram;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Bound the parent transforms that Lottie traverses inside each composition. */
final class TgsParentBudget {
    static final int MAX_DEPTH=64;
    private TgsParentBudget(){}
    static void validate(int[] ids,int[] parents)throws IOException{
        if(ids.length!=parents.length)throw new IOException("Некорректные слои TGS");
        Map<Integer,Integer> index=new HashMap<>();
        for(int i=0;i<ids.length;i++){
            if(ids[i]<0||parents[i]<-1)throw new IOException("Некорректный ID слоя TGS");
            // Duplicate IDs without parent references do not introduce a cycle.
            // If referenced, the renderer's choice can depend on layer type/order.
            Integer old=index.putIfAbsent(ids[i],i);
            if(old!=null)index.put(ids[i],-1);
        }
        int[] next=new int[ids.length],memo=new int[ids.length];
        for(int i=0;i<ids.length;i++){
            Integer n=index.get(parents[i]);
            if(n!=null&&n<0)throw new IOException("Неоднозначный родитель слоя TGS");
            next[i]=n==null?-1:n;
        }
        for(int i=0;i<ids.length;i++)depth(i,next,memo,0);
    }
    private static int depth(int i,int[] next,int[] memo,int traversed)throws IOException{
        if(i<0)return 0;
        if(traversed>MAX_DEPTH)throw tooDeep();
        if(memo[i]<0)throw new IOException("Циклическая связь родительских слоёв TGS");
        if(memo[i]>0){if(traversed+memo[i]-1>MAX_DEPTH)throw tooDeep();return memo[i];}
        memo[i]=-1;
        int count=1+depth(next[i],next,memo,traversed+1);
        if(traversed+count-1>MAX_DEPTH)throw tooDeep();
        return memo[i]=count;
    }
    private static IOException tooDeep(){return new IOException("Слишком глубокая цепочка родительских слоёв TGS");}
}
