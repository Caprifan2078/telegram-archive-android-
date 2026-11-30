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
    static int start(int requested,int size){
        if(size<=0)return 0;
        return Math.min(Math.max(0,requested)/PAGE_SIZE*PAGE_SIZE,(size-1)/PAGE_SIZE*PAGE_SIZE);
    }
    static int end(int start,int size){return start+Math.min(PAGE_SIZE,Math.max(0,size-start));}
}
