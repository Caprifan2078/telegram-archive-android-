package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class SmoothChatWindowPolicyTest {
    @Test public void earlyPaginationStartsBeforeEndOfViewport(){
        assertTrue(ChatWindowPolicy.shouldAppend(0,40,1000,1300,600,2700,80));
        assertFalse(ChatWindowPolicy.shouldAppend(0,40,1000,100,600,2700,80));
        assertFalse(ChatWindowPolicy.shouldAppend(0,40,1000,1300,600,2700,-80));
    }
    @Test public void distantWindowUsesAbsoluteEndNotLocalCount(){
        assertFalse(ChatWindowPolicy.shouldAppend(960,40,1000,1000,600,1800,80));
        assertFalse(ChatWindowPolicy.shouldAppend(999,1,1000,0,600,100,1));
        assertTrue(ChatWindowPolicy.shouldAppend(920,40,1000,1000,600,1800,80));
    }
    @Test public void pruningCannotRemoveVisibleRows(){
        assertEquals(0,ChatWindowPolicy.safeTrim(40,0));
        assertEquals(7,ChatWindowPolicy.safeTrim(40,7));
        assertEquals(40,ChatWindowPolicy.safeTrim(40,80));
    }
    @Test public void scrubTargetsAreClamped(){
        assertEquals(0,ChatWindowPolicy.scrubPosition(-.1f,10001));
        assertEquals(5000,ChatWindowPolicy.scrubPosition(.5f,10001));
        assertEquals(10000,ChatWindowPolicy.scrubPosition(1.1f,10001));
        assertEquals(0,ChatWindowPolicy.scrubPosition(.5f,0));
        assertEquals(0,ChatWindowPolicy.scrubPosition(Float.NaN,10001));
    }
}
