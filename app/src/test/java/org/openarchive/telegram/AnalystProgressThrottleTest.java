package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class AnalystProgressThrottleTest {
    @Test public void burstCannotFloodUiQueue(){
        AnalystProgressThrottle throttle=new AnalystProgressThrottle();
        int accepted=0;
        for(long ms=0;ms<10000;ms++)if(throttle.allow(ms))accepted++;
        assertEquals(40,accepted);
    }
    @Test public void newJobReportsImmediately(){
        AnalystProgressThrottle first=new AnalystProgressThrottle();
        assertTrue(first.allow(100));assertFalse(first.allow(101));
        assertTrue(new AnalystProgressThrottle().allow(101));
        assertTrue(first.allow(350));
    }
}
