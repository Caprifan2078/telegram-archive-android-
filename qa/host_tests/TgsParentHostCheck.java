package org.openarchive.telegram;
import java.io.IOException;
import java.util.*;
public final class TgsParentHostCheck {
    private static int checks;
    private static void good(int[] ids,int[] parents)throws Exception{TgsParentBudget.validate(ids,parents);checks++;}
    private static void bad(int[] ids,int[] parents)throws Exception{
        try{TgsParentBudget.validate(ids,parents);throw new AssertionError("unsafe graph accepted");}
        catch(IOException expected){checks++;}
    }
    private static boolean reference(int[] parents){
        for(int i=0;i<parents.length;i++){
            Set<Integer> seen=new HashSet<>();int n=i,edges=0;
            while(n>=0&&n<parents.length){
                if(!seen.add(n)||edges++>64)return false;
                n=parents[n];
            }
        }
        return true;
    }
    public static void main(String[] args)throws Exception{
        good(new int[]{},new int[]{});
        good(new int[]{0,0,2},new int[]{-1,-1,999});
        good(new int[]{10,20,30},new int[]{20,30,-1});
        bad(new int[]{1},new int[]{1});
        bad(new int[]{1,2},new int[]{2,1});
        bad(new int[]{1,2,3},new int[]{2,3,1});
        bad(new int[]{0,0,2},new int[]{-1,-1,0});
        bad(new int[]{-1},new int[]{-1});
        bad(new int[]{1},new int[]{-2});
        bad(new int[]{1},new int[]{});
        for(int n:new int[]{64,65,66,8192}){
            int[] ids=new int[n],p=new int[n];
            for(int i=0;i<n;i++){ids[i]=i;p[i]=i-1;}
            if(n<=65)good(ids,p);else bad(ids,p);
            for(int i=0;i<n;i++)p[i]=i+1<n?i+1:-1;
            if(n<=65)good(ids,p);else bad(ids,p);
        }
        Random r=new Random(335);
        for(int trial=0;trial<10000;trial++){
            int n=1+r.nextInt(128);int[] ids=new int[n],p=new int[n];
            for(int i=0;i<n;i++){ids[i]=i;p[i]=trial%2==0?r.nextInt(i+1)-1:r.nextInt(n+2)-1;}
            if(reference(p))good(ids,p);else bad(ids,p);
        }
        System.out.println("PASS "+checks+" TGS parent checks, 10000 differential graphs");
    }
}
