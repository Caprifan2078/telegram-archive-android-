package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded local navigation of completed summaries. Does not call the model. */
final class AnalystBlockNavigator {
    static final int PAGE_SIZE=8;
    private static final Pattern REF=Pattern.compile("\\[#(\\d{1,18})\\]");
    private static final Pattern QUERY_REF=Pattern.compile("(?:#(\\d{1,18})|\\[#(\\d{1,18})\\])");
    private AnalystBlockNavigator(){}
    static Set<Long> references(String note){
        Set<Long> result=new LinkedHashSet<>();
        Matcher m=REF.matcher(note==null?"":note);
        while(m.find()){long id=Long.parseLong(m.group(1));if(id>0)result.add(id);}
        return result;
    }
    private static String normalize(String value){
        return value==null?"":value.toLowerCase(Locale.ROOT).replace('ё','е');
    }
    /** Returns original zero-based block indices, in chronological order. */
    static List<Integer> filter(List<String> notes,String query,boolean citedOnly){
        List<Integer> matches=new ArrayList<>();
        List<String> words=new ArrayList<>();
        Set<Long> requested=new LinkedHashSet<>();
        String normalized=normalize(query).trim();
        if(!normalized.isEmpty())for(String term:normalized.split("\\s+")){
            Matcher m=QUERY_REF.matcher(term);
            if(m.matches())requested.add(Long.parseLong(m.group(1)!=null?m.group(1):m.group(2)));
            else words.add(term);
        }
        for(int i=0;i<notes.size();i++){
            String note=notes.get(i);
            if(citedOnly||!requested.isEmpty()){
                Set<Long> ids=references(note);
                if(citedOnly&&ids.isEmpty()||!ids.containsAll(requested))continue;
            }
            if(!words.isEmpty()){
                String text=normalize(note);
                boolean all=true;
                for(String word:words)if(!text.contains(word)){all=false;break;}
                if(!all)continue;
            }
            matches.add(i);
        }
        return matches;
    }
    static int start(int offset,int size){
        return size<=0?0:Math.min(Math.max(0,offset)/PAGE_SIZE*PAGE_SIZE,(size-1)/PAGE_SIZE*PAGE_SIZE);
    }
    static int end(int offset,int size){
        int start=start(offset,size);
        return start+Math.min(PAGE_SIZE,Math.max(0,size-start));
    }
}
