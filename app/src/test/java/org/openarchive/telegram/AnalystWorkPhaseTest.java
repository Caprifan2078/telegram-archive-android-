package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class AnalystWorkPhaseTest {
    @Test public void pollOnlyWhileJobExistsAndRuns(){
        assertFalse(AnalystWorkPhase.pollAgain(false,false));
        assertTrue(AnalystWorkPhase.pollAgain(true,false));
        assertFalse(AnalystWorkPhase.pollAgain(true,true));
    }
    @Test public void elapsedUsesActualMonotonicTime(){
        assertEquals("0:00",AnalystWorkPhase.elapsed(1000,1000));
        assertEquals("0:00",AnalystWorkPhase.elapsed(1000,999));
        assertEquals("1:05",AnalystWorkPhase.elapsed(1000,66500));
        assertEquals("60:00",AnalystWorkPhase.elapsed(1000,3601000));
    }
}
