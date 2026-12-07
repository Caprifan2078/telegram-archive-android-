package org.openarchive.telegram;

import java.util.LinkedHashMap;
import java.util.Map;

/** Access-ordered folder prefix cache, owned by DocumentFolder's synchronized resolver.
 * Character budget bounds retained string payload, not measured Java heap bytes. */
final class FolderIdCache {
    static final int MAX_ENTRIES=2048, MAX_CHARS=512*1024;
    private final LinkedHashMap<String,String> ids=new LinkedHashMap<>(16,.75f,true);
    private long chars;
    String get(String path){return ids.get(path);}
    void put(String path,String id){
        if(path==null||id==null)return;
        String old=ids.remove(path);
        if(old!=null)chars-=weight(path,old);
        long incoming=weight(path,id);
        if(incoming>MAX_CHARS)return;
        while(!ids.isEmpty()&&(ids.size()>=MAX_ENTRIES||chars+incoming>MAX_CHARS)){
            Map.Entry<String,String> first=ids.entrySet().iterator().next();
            chars-=weight(first.getKey(),first.getValue());
            ids.remove(first.getKey());
        }
        ids.put(path,id);chars+=incoming;
    }
    private static long weight(String path,String id){return (long)path.length()+id.length();}
    int size(){return ids.size();}
    long retainedChars(){return chars;}
}
