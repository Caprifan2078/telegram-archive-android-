package org.openarchive.telegram;
import java.util.*;

/** Differential access-order reference plus large folder prefix stress. */
public final class FolderIdCacheHostCheck {
    private static long checks;
    private static void check(boolean yes){if(!yes)throw new AssertionError("case "+checks);checks++;}
    public static void main(String[] args){
        FolderIdCache actual=new FolderIdCache();
        LinkedHashMap<String,String> ref=new LinkedHashMap<>(16,.75f,true);
        Random r=new Random(326);
        long weight=0;
        for(int i=0;i<100_000;i++){
            String key="photos/"+r.nextInt(4096);
            if(r.nextInt(3)==0)check(Objects.equals(actual.get(key),ref.get(key)));
            else {
                String value="id/"+i+"x".repeat(r.nextInt(1024));
                String old=ref.remove(key);
                if(old!=null)weight-=key.length()+old.length();
                long add=key.length()+value.length();
                while(!ref.isEmpty()&&(ref.size()>=FolderIdCache.MAX_ENTRIES||weight+add>FolderIdCache.MAX_CHARS)){
                    Iterator<Map.Entry<String,String>> it=ref.entrySet().iterator();Map.Entry<String,String> e=it.next();
                    weight-=e.getKey().length()+e.getValue().length();it.remove();
                }
                ref.put(key,value);weight+=add;actual.put(key,value);
            }
            check(actual.size()==ref.size());check(actual.retainedChars()==weight);
            check(actual.size()<=FolderIdCache.MAX_ENTRIES&&actual.retainedChars()<=FolderIdCache.MAX_CHARS);
        }
        actual=new FolderIdCache();actual.put("hot","retained");
        for(int i=0;i<200_000;i++){
            actual.put("folder/"+i,"document/"+i);check("retained".equals(actual.get("hot")));
        }
        check(actual.size()==FolderIdCache.MAX_ENTRIES);check(actual.get("folder/0")==null);
        check("document/199999".equals(actual.get("folder/199999")));
        actual.put("hot","x".repeat(FolderIdCache.MAX_CHARS+1));check(actual.get("hot")==null);
        check(actual.retainedChars()<=FolderIdCache.MAX_CHARS);
        System.out.println("PASS "+checks+" checks; 200000 folders, retained="+actual.size()+", chars="+actual.retainedChars());
    }
}
