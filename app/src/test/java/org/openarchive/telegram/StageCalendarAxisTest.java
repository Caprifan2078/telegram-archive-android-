package org.openarchive.telegram;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class StageCalendarAxisTest {
    private static ConversationPeriods.Stats stats(String first,String last,long dated){
        return new ConversationPeriods.Stats(10,dated,dated,0,first,last,new long[12]);
    }
    @Test public void sharedAxisPreservesGapsOverlapAndInclusiveDays(){
        ConversationPeriods.Stats a=stats("2026-01-01","2026-01-05",2);
        ConversationPeriods.Stats b=stats("2026-01-04","2026-01-10",3);
        ConversationPeriods.Stats c=stats("2026-01-20","2026-01-20",1);
        StageCalendarAxis axis=StageCalendarAxis.of(Arrays.asList(c,b,a));
        assertEquals(20,axis.days);
        assertEquals(0,axis.span(a).before);assertEquals(5,axis.span(a).inside);assertEquals(15,axis.span(a).after);
        assertEquals(3,axis.span(b).before);assertEquals(7,axis.span(b).inside);assertEquals(10,axis.span(b).after);
        assertEquals(19,axis.span(c).before);assertEquals(1,axis.span(c).inside);assertEquals(0,axis.span(c).after);
    }
    @Test public void missingAndInvalidDatesNeverInventCalendarPositions(){
        ConversationPeriods.Stats missing=stats("?","?",0),invalid=stats("2026-02-30","2026-03-01",1);
        ConversationPeriods.Stats reversed=stats("2026-03-02","2026-03-01",1);
        assertEquals(0,StageCalendarAxis.of(Arrays.asList(missing,invalid,reversed)).days);
        ConversationPeriods.Stats valid=stats("2024-02-29","2024-02-29",1);
        StageCalendarAxis axis=StageCalendarAxis.of(Arrays.asList(missing,invalid,reversed,valid));
        assertEquals(1,axis.days);assertNull(axis.span(missing));assertNull(axis.span(invalid));assertNull(axis.span(reversed));
        assertEquals(1,axis.span(valid).inside);
    }
    @Test public void longHistoryDoesNotAllocateOneObjectPerDay(){
        ConversationPeriods.Stats a=stats("1900-01-01","2026-12-31",10);
        StageCalendarAxis axis=StageCalendarAxis.of(Collections.singletonList(a));
        assertTrue(axis.days>46000);assertEquals(axis.days,axis.span(a).inside);
    }
}
