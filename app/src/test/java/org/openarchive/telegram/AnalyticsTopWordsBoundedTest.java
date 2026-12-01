package org.openarchive.telegram;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class AnalyticsTopWordsBoundedTest {
    @Test public void boundedRankMatchesReferenceWithTies(){
        ChatAnalytics.Accumulator stats=new ChatAnalytics.Accumulator();
        Map<String,Integer> counts=new HashMap<>();
        Random random=new Random(42);
        for(int i=0;i<5000;i++){
            String word="word"+random.nextInt(500);
            stats.message("Test","2026-01-01",word);
            counts.put(word,counts.getOrDefault(word,0)+1);
        }
        List<String> expected=new ArrayList<>(counts.keySet());
        expected.sort((a,b)->{int n=Integer.compare(counts.get(b),counts.get(a));return n!=0?n:a.compareTo(b);});
        ChatAnalytics.Snapshot result=stats.snapshot();
        assertEquals(5000,result.totalMessages);
        assertEquals(20,result.topWords.size());
        for(int i=0;i<20;i++){
            assertEquals(expected.get(i),result.topWords.get(i).word);
            assertEquals(counts.get(expected.get(i)).longValue(),result.topWords.get(i).count);
        }
    }
}
