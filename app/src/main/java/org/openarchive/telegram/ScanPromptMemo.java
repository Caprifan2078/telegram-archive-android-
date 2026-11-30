package org.openarchive.telegram;

import java.util.LinkedHashMap;
import java.util.Map;

/** Session-only exact-prompt LRU; budget counts UTF-16 code units, not heap bytes. */
final class ScanPromptMemo {
    static final int MAX_ENTRIES=32, MAX_CHARS=32768;
    private final LinkedHashMap<String,String> values=new LinkedHashMap<>(16,0.75f,true);
    private int chars;
    String get(String prompt){return values.get(prompt);}
    void put(String prompt,String result){
        if(prompt==null||result==null||result.isEmpty())return;
        long weight=(long)prompt.length()+result.length();
        if(weight>MAX_CHARS)return;
        String previous=values.remove(prompt);
        if(previous!=null)chars-=prompt.length()+previous.length();
        while(values.size()>=MAX_ENTRIES||chars+weight>MAX_CHARS){
            Map.Entry<String,String> eldest=values.entrySet().iterator().next();
            chars-=eldest.getKey().length()+eldest.getValue().length();
            values.remove(eldest.getKey());
        }
        values.put(prompt,result);chars+=(int)weight;
    }
    int size(){return values.size();}
    int chars(){return chars;}
}
