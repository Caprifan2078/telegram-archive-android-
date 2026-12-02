package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToLongFunction;

/** Stable cited-first ordering; bounded UI pages, no modification of source data. */
final class AnalystSourcePages {
    static final int PAGE_SIZE=12, PREVIEW_SIZE=4;
    private AnalystSourcePages(){}
    static <T> List<T> order(List<T> sources,Set<Long> cited,ToLongFunction<T> id){
        List<T> result=new ArrayList<>(sources.size());
        for(T source:sources)if(cited.contains(id.applyAsLong(source)))result.add(source);
        for(T source:sources)if(!cited.contains(id.applyAsLong(source)))result.add(source);
        return result;
    }
    /** Literal, case-insensitive AND matching on displayed excerpts only. */
    static <T> List<T> filter(List<T> sources,String query,boolean citedOnly,Set<Long> cited,
            ToLongFunction<T> id,java.util.function.Function<T,String> searchable){
        String normalized=AnalystLiteralSearch.fold(query);
        String[] terms=normalized.isEmpty()?new String[0]:normalized.split("\\s+");
        List<String> words=new ArrayList<>();
        Long exactId=null;
        for(String term:terms){
            if(term.matches("(?:#[0-9]+|\\[#[0-9]+\\])")){
                String digits=term.replaceAll("[^0-9]","");
                long number;
                try{number=Long.parseLong(digits);}catch(NumberFormatException tooLarge){return new ArrayList<>();}
                if(exactId!=null&&exactId.longValue()!=number)return new ArrayList<>();
                exactId=number;
            }else words.add(term);
        }
        List<T> result=new ArrayList<>();
        for(T source:sources){
            long number=id.applyAsLong(source);
            if(citedOnly&&!cited.contains(number))continue;
            if(exactId!=null&&exactId.longValue()!=number)continue;
            if(words.isEmpty()){result.add(source);continue;}
            String value=searchable.apply(source);
            String haystack=AnalystLiteralSearch.fold(value);
            boolean matches=true;
            for(String term:words)if(!haystack.contains(term)){matches=false;break;}
            if(matches)result.add(source);
        }
        return result;
    }
    static int start(int requested,int size){
        if(size<=0)return 0;
        return Math.min(Math.max(0,requested)/PAGE_SIZE*PAGE_SIZE,(size-1)/PAGE_SIZE*PAGE_SIZE);
    }
    static int end(int start,int size){return start+Math.min(PAGE_SIZE,Math.max(0,size-start));}
}
