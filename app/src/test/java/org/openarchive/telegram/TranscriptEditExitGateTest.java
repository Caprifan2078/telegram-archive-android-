package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class TranscriptEditExitGateTest {
    @Test public void normalExitIsAllowed(){
        TranscriptEditExitGate gate=new TranscriptEditExitGate();
        assertEquals(TranscriptEditExitGate.Exit.ALLOW,gate.requestExit());
    }
    @Test public void backWaitsForSuccessfulCommit(){
        TranscriptEditExitGate gate=new TranscriptEditExitGate();
        gate.beginWrite();
        assertTrue(gate.unsaved());
        assertEquals(TranscriptEditExitGate.Exit.WAIT,gate.requestExit());
        assertEquals(TranscriptEditExitGate.Exit.WAIT,gate.requestExit());
        assertTrue(gate.completed(true));
        assertFalse(gate.unsaved());
        assertFalse(gate.completed(true));
        assertEquals(TranscriptEditExitGate.Exit.ALLOW,gate.requestExit());
    }
    @Test public void failedCommitNeverClosesEditor(){
        TranscriptEditExitGate gate=new TranscriptEditExitGate();
        gate.beginWrite();
        assertEquals(TranscriptEditExitGate.Exit.WAIT,gate.requestExit());
        assertFalse(gate.completed(false));
        assertTrue(gate.unsaved());
        assertEquals(TranscriptEditExitGate.Exit.CONFIRM_DISCARD,gate.requestExit());
        gate.beginWrite();
        assertFalse(gate.completed(true));
        assertFalse(gate.unsaved());
        assertEquals(TranscriptEditExitGate.Exit.ALLOW,gate.requestExit());
    }
    @Test public void retryCanHonorNewBackRequest(){
        TranscriptEditExitGate gate=new TranscriptEditExitGate();
        gate.beginWrite();
        assertFalse(gate.completed(false));
        gate.beginWrite();
        assertEquals(TranscriptEditExitGate.Exit.WAIT,gate.requestExit());
        assertTrue(gate.completed(true));
    }
    @Test(expected=IllegalStateException.class) public void duplicateWriteIsRejected(){
        TranscriptEditExitGate gate=new TranscriptEditExitGate();
        gate.beginWrite();gate.beginWrite();
    }
}
