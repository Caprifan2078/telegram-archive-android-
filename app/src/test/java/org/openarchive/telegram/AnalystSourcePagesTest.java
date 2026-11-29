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
}
