package org.openarchive.telegram;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import static org.junit.Assert.*;

public final class AnalystSourcePagesTest {
    @Test public void citedFirstStableWithoutMutatingInput(){
        List<Long> original=Arrays.asList(1L,2L,3L,4L,5L);
        assertEquals(Arrays.asList(2L,4L,1L,3L,5L),
            AnalystSourcePages.order(original,new HashSet<>(Arrays.asList(4L,2L,999L)),Long::longValue));
        assertEquals(Arrays.asList(1L,2L,3L,4L,5L),original);
    }
    @Test public void noCitationsKeepsEverySourceInOriginalOrder(){
        List<Long> original=Arrays.asList(9L,2L,9L);
        assertEquals(original,AnalystSourcePages.order(original,Collections.emptySet(),Long::longValue));
    }
    @Test public void pagesAreBoundedAndCoverAllItems(){
        int size=29,seen=0;
        for(int page=0;page<size;page+=AnalystSourcePages.PAGE_SIZE){
            int start=AnalystSourcePages.start(page,size),end=AnalystSourcePages.end(start,size);
            assertEquals(seen,start);assertTrue(end-start<=12);seen=end;
        }
        assertEquals(size,seen);
        assertEquals(24,AnalystSourcePages.start(Integer.MAX_VALUE,size));
        assertEquals(0,AnalystSourcePages.start(-1,size));
        assertEquals(0,AnalystSourcePages.start(20,0));
        assertEquals(0,AnalystSourcePages.end(0,0));
    }
    @Test public void filterIsCaseInsensitiveAndLiteralAcrossFields(){
        List<Long> rows=Arrays.asList(12L,123L,45L);
        java.util.Map<Long,String> excerpts=new java.util.HashMap<>();
        excerpts.put(12L,"Анна 2026-11-30 Встреча в 17:45 [план]");
        excerpts.put(123L,"Анна 2026-11-29 Встреча завтра");
        excerpts.put(45L,"Борис 2026-11-30 Отмена");
        assertEquals(Arrays.asList(12L),AnalystSourcePages.filter(rows,"АННА 2026-11-30 [план]",false,Collections.emptySet(),Long::longValue,excerpts::get));
        assertEquals(Arrays.asList(12L),AnalystSourcePages.filter(rows,"#12",false,Collections.emptySet(),Long::longValue,excerpts::get));
        assertEquals(Arrays.asList(123L),AnalystSourcePages.filter(rows,"[#123] анна",false,Collections.emptySet(),Long::longValue,excerpts::get));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,"#1",false,Collections.emptySet(),Long::longValue,excerpts::get));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,".*",false,Collections.emptySet(),Long::longValue,excerpts::get));
    }
    @Test public void filterCitedOnlyAndEmptyQueryDoNotLoseOrMutateRows(){
        List<Long> rows=Arrays.asList(12L,123L,45L);
        java.util.Set<Long> cited=new HashSet<>(Arrays.asList(45L,12L,999L));
        assertEquals(Arrays.asList(12L,45L),AnalystSourcePages.filter(rows," ",true,cited,Long::longValue,x->""));
        assertEquals(rows,AnalystSourcePages.filter(rows,null,false,cited,Long::longValue,x->null));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,"#123",true,cited,Long::longValue,x->""));
        assertEquals(Arrays.asList(12L,123L,45L),rows);
    }
    @Test public void idOnlyFilteringNeverBuildsSearchableText(){
        List<Long> rows=Arrays.asList(12L,123L,45L);
        assertEquals(Arrays.asList(12L),AnalystSourcePages.filter(rows,"#12",false,Collections.emptySet(),Long::longValue,x->{throw new AssertionError("Unnecessary text allocation");}));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,"#12 #123",false,Collections.emptySet(),Long::longValue,x->{throw new AssertionError("Conflicting IDs");}));
        assertEquals(rows,AnalystSourcePages.filter(rows,"",false,Collections.emptySet(),Long::longValue,x->{throw new AssertionError("Empty query");}));
    }

    @Test public void russianUnicodeAndCanonicalIdsFindSameSources(){
        List<Long> rows=Arrays.asList(12L,123L);
        java.util.function.Function<Long,String> texts=id->id==12L?"Ёлка\n\u00a0встреча":"Другое";
        assertEquals(Arrays.asList(12L),AnalystSourcePages.filter(rows,"елка встреча",false,Collections.emptySet(),Long::longValue,texts));
        assertEquals(Arrays.asList(12L),AnalystSourcePages.filter(rows,"[#00012] #12",false,Collections.emptySet(),Long::longValue,texts));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,"#999999999999999999999999999",false,Collections.emptySet(),Long::longValue,texts));
        assertEquals(Collections.emptyList(),AnalystSourcePages.filter(rows,"#12]",false,Collections.emptySet(),Long::longValue,texts));
    }
}
