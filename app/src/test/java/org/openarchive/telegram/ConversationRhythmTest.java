package org.openarchive.telegram;
import java.time.LocalDateTime;
import org.junit.Test;
import static org.junit.Assert.*;

public class ConversationRhythmTest {
    private static final LocalDateTime ZERO=LocalDateTime.of(2026,1,1,0,0);
    @Test public void exactThresholdsAndBoundedQuantiles(){
        ConversationRhythm.Builder b=new ConversationRhythm.Builder();
        b.message("a",ZERO);
        long[] gaps={0,299,300,301,1800,1801,3600,3601,86400,86401};
        long elapsed=0;
        for(int i=0;i<gaps.length;i++){elapsed+=gaps[i];b.message(i%2==0?"b":"a",ZERO.plusSeconds(elapsed));}
        ConversationRhythm.Snapshot r=b.snapshot();
        assertEquals(9,r.all.count);assertEquals(3,r.all.within5);
        assertEquals(5,r.all.within30);assertEquals(7,r.all.within60);
        assertEquals(30,r.all.medianMinute);assertEquals(1440,r.all.p90Minute);
        assertEquals(5,r.bySender.get("b").count);assertEquals(4,r.bySender.get("a").count);
        assertEquals(86401,r.longestGapSeconds);
    }
    @Test public void sessionBoundariesAndSnapshotIsolation(){
        ConversationRhythm.Builder b=new ConversationRhythm.Builder();
        b.message("a",ZERO);b.message("a",ZERO.plusMinutes(1));
        b.message("b",ZERO.plusMinutes(5));b.message("b",ZERO.plusMinutes(365));
        ConversationRhythm.Snapshot first=b.snapshot();
        assertEquals(2,first.sessions);assertEquals(1,first.pairedSessions);
        assertEquals(300,first.sessionSpanSeconds);
        assertEquals(1L,(long)first.starts.get("a"));assertEquals(1L,(long)first.starts.get("b"));
        b.message("a",ZERO.plusMinutes(366));
        assertEquals(2,b.snapshot().pairedSessions);assertEquals(1,first.pairedSessions);
    }
    @Test public void brokenDatesDoNotCreatePhantomPairs(){
        ConversationRhythm.Builder b=new ConversationRhythm.Builder();
        b.message("a",ZERO);b.message("b",null);b.message("a",ZERO.plusMinutes(20));
        b.message("b",ZERO.plusMinutes(10));b.message("a",ZERO.plusMinutes(11));
        ConversationRhythm.Snapshot r=b.snapshot();
        assertEquals(1,r.invalidClock);assertEquals(1,r.backwards);
        assertEquals(1,r.all.count);assertEquals(1,r.all.medianMinute);
    }
    @Test public void groupsDoNotInferIndividualRecipients(){
        ConversationRhythm.Builder b=new ConversationRhythm.Builder();
        b.message("a",ZERO);b.message("b",ZERO.plusMinutes(1));b.message("c",ZERO.plusMinutes(2));
        b.message("a",ZERO.plusMinutes(3));b.message("системное сообщение",ZERO.plusMinutes(4));
        ConversationRhythm.Snapshot r=b.snapshot();
        assertEquals(3,r.all.count);assertTrue(r.bySender.isEmpty());assertTrue(r.starts.isEmpty());
        assertEquals(1,r.sessions);assertEquals(1,r.pairedSessions);
    }
    @Test public void millionMessagesKeepFixedHistogramAndCounts(){
        ConversationRhythm.Builder b=new ConversationRhythm.Builder();
        for(int i=0;i<1000000;i++)b.message(i%2==0?"a":"b",ZERO.plusSeconds(i));
        ConversationRhythm.Snapshot r=b.snapshot();
        assertEquals(999999,r.all.count);assertEquals(0,r.all.medianMinute);
        assertEquals(999999,r.sessionSpanSeconds);assertEquals(1,r.sessions);
    }
    @Test public void fullAccumulatorUsesSameParsedTimestamps(){
        ChatAnalytics.Accumulator a=new ChatAnalytics.Accumulator();
        a.message("А","24.10.2026 10:00","один");a.message("Б","2026-10-24 10:05:00","два");
        ChatAnalytics.Snapshot s=a.snapshot();
        assertEquals(1,s.rhythm.all.count);assertEquals(5,s.rhythm.all.medianMinute);
        assertEquals(2,s.trends.all.validHour);assertEquals(2,s.days.get("2026-10-24").longValue());
    }
}
