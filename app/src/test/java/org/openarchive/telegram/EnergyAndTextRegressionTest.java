package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;

public class EnergyAndTextRegressionTest {
    @Test public void prefetchRespectsEnergyAndMemory(){
        assertFalse(MediaPrefetchPolicy.allowed(true,0));
        assertFalse(MediaPrefetchPolicy.allowed(true,1));
        assertFalse(MediaPrefetchPolicy.allowed(false,2));
        assertTrue(MediaPrefetchPolicy.allowed(false,0));
        assertTrue(MediaPrefetchPolicy.allowed(false,1));
    }
    @Test public void combinedTextScanPreservesParticipantCounts(){
        ChatAnalytics.Accumulator stats=new ChatAnalytics.Accumulator();
        stats.message(" A ","2026-01-01 12:00","hello 😀 https://example.org?");
        stats.message("A","2026-01-01 12:01","😀 ?");
        stats.message("B","2026-01-01 12:02","😀 😃");
        ChatAnalytics.Snapshot s=stats.snapshot();
        assertEquals(3L,s.totalMessages);
        assertEquals(2,s.people.size());
        assertEquals(2L,s.trends.all.questions);
        assertEquals(1L,s.trends.all.linkMessages);
        assertEquals(Long.valueOf(3),s.trends.all.emojis.get("😀"));
        assertEquals(Long.valueOf(2),s.trends.forPerson("a").emojis.get("😀"));
        assertEquals(Long.valueOf(1),s.trends.forPerson("b").emojis.get("😀"));
        assertEquals(3L,s.trends.all.validDate);
    }
}
