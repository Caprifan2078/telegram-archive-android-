package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class PdfPreviewBudgetTest {
    private static final long LIMIT=128L*1024*1024;
    @Test public void smallExportsKeepOriginalQuality(){
        assertEquals(768,PdfPreviewBudget.edge(LIMIT,30,768));
        assertEquals(480,PdfPreviewBudget.edge(LIMIT,30,480));
    }
    @Test public void fairBudgetRetainsEverySquarePreviewWhenFeasible(){
        for(int n=1;n<=2048;n++){
            int edge=PdfPreviewBudget.edge(LIMIT,n,768);
            assertTrue(edge>=128);
            assertTrue((long)edge*edge*4*n<=LIMIT);
        }
    }
    @Test public void veryLargeExportsRetainReadableMinimumAndStillNeedHardLimit(){
        assertEquals(128,PdfPreviewBudget.edge(LIMIT,10000,768));
        assertEquals(64,PdfPreviewBudget.edge(LIMIT,10000,64));
    }
}
