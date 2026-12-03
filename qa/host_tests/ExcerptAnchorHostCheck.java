package org.openarchive.telegram;
import java.util.*;
public final class ExcerptAnchorHostCheck {
    static int checks;
    static void eq(int expected,int actual){checks++;if(expected!=actual)throw new AssertionError("Expected "+expected+", actual "+actual);}
    static int old(long[] hits){int best=-1;for(int i=0;i<hits.length;i++)if(hits[i]>0&&(best<0||hits[i]<hits[best]))best=i;return best;}
    static int oracle(long[] hits){
        TreeSet<Long> unique=new TreeSet<>();for(long h:hits)if(h>0)unique.add(h);
        long best=0;int score=0;
        for(long h:unique){int count=0;for(long x:unique.tailSet(h))if(x-h<=180)count++;
            if(count>score){best=h;score=count;}}
        if(best==0)return -1;for(int i=0;i<hits.length;i++)if(hits[i]==best)return i;throw new AssertionError();
    }
    public static void main(String[] args){
        long[] distant={1,0,5001,5020};
        if(args.length>0){eq(2,old(distant));return;}
        eq(2,AnalystExcerptAnchor.choose(distant));
        eq(0,AnalystExcerptAnchor.choose(new long[]{1,400,900}));
        eq(-1,AnalystExcerptAnchor.choose(new long[]{0,-1}));
        eq(-1,AnalystExcerptAnchor.choose(new long[0]));
        eq(3,AnalystExcerptAnchor.choose(new long[]{1,1,1,600,610}));
        eq(1,AnalystExcerptAnchor.choose(new long[]{500,1,510,11}));
        eq(1,AnalystExcerptAnchor.choose(new long[]{1,Long.MAX_VALUE-2,Long.MAX_VALUE}));
        Random r=new Random(159);
        for(int i=0;i<10000;i++){
            long[] hits=new long[r.nextInt(13)];for(int j=0;j<hits.length;j++)hits[j]=r.nextBoolean()?r.nextInt(600):r.nextInt(100000);
            eq(oracle(hits),AnalystExcerptAnchor.choose(hits));
        }
        System.out.println("PASS "+checks+" checks; 10000 randomized anchor sets");
    }
}
