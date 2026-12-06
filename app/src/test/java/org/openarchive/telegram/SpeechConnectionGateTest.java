package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class SpeechConnectionGateTest {
    @Test public void acceptsOnlyOneResolverAndOneConnection(){
        SpeechConnectionGate g=new SpeechConnectionGate();
        assertFalse(g.connected());
        assertTrue(g.beginBinding());
        assertFalse(g.beginBinding());
        assertFalse(g.expire(SpeechConnectionGate.Phase.RESOLVING));
        assertTrue(g.connected());
        assertTrue(g.canReceive());
        assertFalse(g.isConnected());
        assertTrue(g.accepted());
        assertFalse(g.accepted());
        assertTrue(g.isConnected());
        assertFalse(g.connected());
        assertFalse(g.beginBinding());
    }

    @Test public void resolutionTimeoutRejectsLateAudio(){
        SpeechConnectionGate g=new SpeechConnectionGate();
        assertTrue(g.expire(SpeechConnectionGate.Phase.RESOLVING));
        assertFalse(g.beginBinding());
        assertFalse(g.connected());
        assertFalse(g.expire(SpeechConnectionGate.Phase.RESOLVING));
    }

    @Test public void bindingTimeoutRejectsLateConnection(){
        SpeechConnectionGate g=new SpeechConnectionGate();
        assertTrue(g.beginBinding());
        assertTrue(g.expire(SpeechConnectionGate.Phase.BINDING));
        assertFalse(g.connected());
        assertFalse(g.isConnected());
    }

    @Test public void admissionTimeoutRejectsLateAcceptance(){
        SpeechConnectionGate g=new SpeechConnectionGate();
        assertTrue(g.beginBinding());
        assertTrue(g.connected());
        assertTrue(g.canReceive());
        assertFalse(g.expire(SpeechConnectionGate.Phase.BINDING));
        assertTrue(g.expire(SpeechConnectionGate.Phase.AWAITING_START));
        assertFalse(g.accepted());
        assertFalse(g.canReceive());
        assertFalse(g.isConnected());
    }

    @Test public void timeoutsCannotCancelActiveInference(){
        SpeechConnectionGate g=new SpeechConnectionGate();
        assertTrue(g.beginBinding());
        assertTrue(g.connected());
        assertTrue(g.accepted());
        for(SpeechConnectionGate.Phase p:SpeechConnectionGate.Phase.values())
            assertFalse(g.expire(p));
        assertTrue(g.isConnected());
    }

    @Test public void cancelledRequestCannotRestart(){
        for(int stage=0;stage<4;stage++){
            SpeechConnectionGate g=new SpeechConnectionGate();
            if(stage>=1)assertTrue(g.beginBinding());
            if(stage>=2)assertTrue(g.connected());
            if(stage>=3)assertTrue(g.accepted());
            g.close();g.close();
            assertFalse(g.isConnected());
            assertFalse(g.canReceive());
            assertFalse(g.accepted());
            assertFalse(g.beginBinding());
            assertFalse(g.connected());
            for(SpeechConnectionGate.Phase p:SpeechConnectionGate.Phase.values())
                assertFalse(g.expire(p));
        }
    }
}
