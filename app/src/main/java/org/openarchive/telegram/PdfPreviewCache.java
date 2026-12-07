package org.openarchive.telegram;

import java.util.LinkedHashMap;
import java.util.Map;

/** Per-export weighted LRU. Eviction drops references, never recycles native PDF pixels. */
final class PdfPreviewCache<K,V> {
    private static final class Entry<V> {
        final V value;final long bytes;
        Entry(V value,long bytes){this.value=value;this.bytes=bytes;}
    }
    private final long limit;
    private final int entries;
    private long used;
    private final LinkedHashMap<K,Entry<V>> map=new LinkedHashMap<>(16,0.75f,true);
    PdfPreviewCache(long limit,int entries){
        if(limit<0||entries<0)throw new IllegalArgumentException("Invalid cache limits");
        this.limit=limit;this.entries=entries;
    }
    V get(K key){Entry<V> found=map.get(key);return found==null?null:found.value;}
    void put(K key,V value,long bytes){
        if(key==null||value==null||bytes<=0||bytes>limit||entries==0)return;
        Entry<V> old=map.remove(key);if(old!=null)used-=old.bytes;
        while(!map.isEmpty()&&(map.size()>=entries||bytes>limit-used)){
            Map.Entry<K,Entry<V>> first=map.entrySet().iterator().next();
            used-=first.getValue().bytes;map.remove(first.getKey());
        }
        map.put(key,new Entry<>(value,bytes));used+=bytes;
    }
    long bytes(){return used;}
    int size(){return map.size();}
    void clear(){map.clear();used=0;}
}
