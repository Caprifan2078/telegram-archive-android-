package org.openarchive.telegram;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class AnalystSessionHistoryTest {
    @Test public void reviewWarningsSurviveHistoryWithoutCrossArchiveLeak(){
        AnalystSessionHistory h=new AnalystSessionHistory("a","b");
        String warning="Проверь числа: 70000.\nПроверь цитаты: 1.";
        assertTrue(h.add("a","b","Q","Ответ требует проверки","Текст [#1]",Collections.emptyList(),Collections.emptyMap(),true,warning));
        assertEquals(warning,h.snapshot("a","b").get(0).reviewWarning);
        assertTrue(h.snapshot("b","a").isEmpty());
        assertFalse(h.add("b","a","Q","Ответ","Текст",Collections.emptyList(),Collections.emptyMap(),true,warning));
        h.add("a","b","Q","Источники","Текст",Collections.emptyList(),Collections.emptyMap(),false,warning);
        assertEquals("",h.snapshot("a","b").get(0).reviewWarning);
        assertEquals(warning,h.snapshot("a","b").get(1).reviewWarning);
        h.add("a","b","Q","Ответ","Текст",Collections.emptyList(),Collections.emptyMap(),true,"я".repeat(2000));
        assertTrue(h.snapshot("a","b").get(0).reviewWarning.length()<=1200);
        h.clear();assertTrue(h.snapshot("a","b").isEmpty());
    }
    @Test public void orderedScopeAndBoundedHistory(){
        AnalystSessionHistory h=new AnalystSessionHistory("a","b");
        assertFalse(h.add("b","a","q","t","answer",Collections.emptyList(),Collections.emptyMap(),true));
        for(int i=0;i<20;i++)assertTrue(h.add("a","b","Q"+i,"t","answer",Collections.emptyList(),Collections.emptyMap(),false));
        assertEquals(8,h.snapshot("a","b").size());
        assertEquals("Q19",h.snapshot("a","b").get(0).question);
        assertEquals("Q12",h.snapshot("a","b").get(7).question);
        assertTrue(h.snapshot("a",null).isEmpty());
        h.clear();assertTrue(h.snapshot("a","b").isEmpty());
    }
    @Test public void lateCitationsSurviveBoundAndDuplicatesDoNotConsumeSlots(){
        List<DeepChatContext.Source> sources=new ArrayList<>();
        for(int i=1;i<=200;i++){
            DeepChatContext.Source row=new DeepChatContext.Source(i,"Автор","date","body");
            sources.add(row);sources.add(row);
        }
        AnalystSessionHistory h=new AnalystSessionHistory("a",null);
        h.add("a",null,"q","t","[#200] [#199] [#999]",sources,Collections.emptyMap(),true);
        AnalystSessionHistory.Entry e=h.snapshot("a",null).get(0);
        assertEquals(128,e.sources.size());
        assertEquals(199,e.sources.get(0).id);
        assertEquals(200,e.sources.get(1).id);
        assertEquals(1,e.missingCitations);
        assertEquals(400,e.inputSourceCount);
        Set<Long> seen=new HashSet<>();
        for(DeepChatContext.Source row:e.sources)assertTrue(seen.add(row.id));
        h.add("a",null,"q","t","[#200]",sources,Collections.emptyMap(),false);
        assertEquals(1,h.snapshot("a",null).get(0).sources.get(0).id);
    }
    @Test public void clippedHistoryRetainsOriginalReferencesWithoutBreakingVisibleCitations(){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=200;i++)rows.add(new DeepChatContext.Source(i,"Автор","date","body"));
        AnalystSessionHistory h=new AnalystSessionHistory("a",null);
        h.add("a",null,"q","t","[#199] "+"я".repeat(15990)+" [#200] [#999]",rows,Collections.emptyMap(),true);
        AnalystSessionHistory.Entry e=h.snapshot("a",null).get(0);
        assertTrue(e.answerTruncated);
        assertTrue(e.answer.length()<=AnalystSessionHistory.MAX_ANSWER);
        assertFalse(AnalystPartEvidence.invalidSyntax(e.answer));
        assertEquals(199,e.sources.get(0).id);
        assertEquals(200,e.sources.get(1).id);
        assertEquals(1,e.missingCitations);
        assertEquals(128,e.sources.size());
        assertFalse(AnalystPartEvidence.ids(e.answer,false).contains(200L));
    }
    @Test public void immutableSourcesKeepOnlyMatchingLinks(){
        AnalystSessionHistory h=new AnalystSessionHistory("a","b");
        List<DeepChatContext.Source> sources=new ArrayList<>();
        sources.add(new DeepChatContext.Source(1,"А","date","body"));
        Map<Long,DualAnalystContext.Link> links=new HashMap<>();
        links.put(1L,new DualAnalystContext.Link(1,81,"b","Б"));
        links.put(2L,new DualAnalystContext.Link(2,82,"a","А"));
        h.add("a","b","Q","t","а".repeat(20000),sources,links,true);
        sources.clear();links.clear();
        AnalystSessionHistory.Entry entry=h.snapshot("a","b").get(0);
        assertEquals(1,entry.sources.size());assertEquals(1,entry.links.size());
        assertEquals("b",entry.links.get(1L).archive);
        assertEquals(81,entry.links.get(1L).messageId);
        assertTrue(entry.answer.length()<=AnalystSessionHistory.MAX_ANSWER);
        try{entry.sources.clear();fail("Mutable snapshot");}catch(UnsupportedOperationException expected){}
    }
}
