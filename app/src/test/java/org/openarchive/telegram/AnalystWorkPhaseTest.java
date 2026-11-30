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
    @Test public void finishingBetweenPollAndNextTickCannotDiscardTheResult(){
        // The old loop rendered a running job and then consulted a second,
        // newer done flag. That incorrectly stopped polling before final UI.
        boolean observedRunning=true;
        boolean completedAfterRender=true;
        assertFalse(AnalystWorkPhase.pollAgain(true,completedAfterRender));
        assertTrue(AnalystWorkPhase.pollAgain(true,!observedRunning,false));
        assertTrue(AnalystWorkPhase.pollAgain(true,true,false));
        assertFalse(AnalystWorkPhase.pollAgain(true,true,true));
        assertFalse(AnalystWorkPhase.pollAgain(false,false,false));
    }
}
