package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stable cited-first ordering; bounded UI pages, no modification of source data. */
final class AnalystSourcePages {
    static final int PAGE_SIZE=12, PREVIEW_SIZE=4;
    private static final Pattern ID=Pattern.compile("(?:#([0-9]+)|\\[#([0-9]+)\\])");
    private static final Pattern SCOPED_ID=Pattern.compile("([абab]):(?:#([0-9]+)|\\[#([0-9]+)\\])");
    private AnalystSourcePages(){}
    private static String side(String value){
        String s=AnalystLiteralSearch.fold(value);
        return "a".equals(s)?"а":"b".equals(s)?"б":s;
    }
    static <T> List<T> order(List<T> sources,Set<Long> cited,ToLongFunction<T> id){
        List<T> result=new ArrayList<>(sources.size());
        for(T source:sources)if(cited.contains(id.applyAsLong(source)))result.add(source);
        for(T source:sources)if(!cited.contains(id.applyAsLong(source)))result.add(source);
        return result;
    }
    /** Literal, case-insensitive AND matching on displayed excerpts only. */
    static <T> List<T> filter(List<T> sources,String query,boolean citedOnly,Set<Long> cited,
            ToLongFunction<T> id,Function<T,String> searchable){
        return filter(sources,query,citedOnly,cited,id,searchable,null,null);
    }
    /** In comparisons, A:#123 and Б:#123 select original IDs in distinct archives.
     * Plain #123 continues to select the displayed prompt-local ID. */
    static <T> List<T> filter(List<T> sources,String query,boolean citedOnly,Set<Long> cited,
            ToLongFunction<T> id,Function<T,String> searchable,Function<T,String> sourceSide,ToLongFunction<T> originalId){
        String normalized=AnalystLiteralSearch.fold(query);
        String[] terms=normalized.isEmpty()?new String[0]:normalized.split("\\s+");
        List<String> words=new ArrayList<>();
        Long exactId=null,scopedId=null;
        String scope=null;
        for(String term:terms){
            Matcher local=ID.matcher(term),scoped=SCOPED_ID.matcher(term);
            boolean qualified=sourceSide!=null&&originalId!=null&&scoped.matches();
            if(qualified||local.matches()){
                String digits=qualified?(scoped.group(2)!=null?scoped.group(2):scoped.group(3)):
                    (local.group(1)!=null?local.group(1):local.group(2));
                long number;
                try{number=Long.parseLong(digits);}catch(NumberFormatException tooLarge){return new ArrayList<>();}
                if(number<=0)return new ArrayList<>();
                if(qualified){
                    String requested=side(scoped.group(1));
                    if(scopedId!=null&&(scopedId.longValue()!=number||!scope.equals(requested)))return new ArrayList<>();
                    scopedId=number;scope=requested;
                }else{
                    if(exactId!=null&&exactId.longValue()!=number)return new ArrayList<>();
                    exactId=number;
                }
            }else words.add(term);
        }
        List<T> result=new ArrayList<>();
        for(T source:sources){
            long number=id.applyAsLong(source);
            if(citedOnly&&!cited.contains(number))continue;
            if(exactId!=null&&exactId.longValue()!=number)continue;
            if(scopedId!=null&&(!scope.equals(side(sourceSide.apply(source)))||scopedId.longValue()!=originalId.applyAsLong(source)))continue;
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
