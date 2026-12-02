package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class DiscoveryEvidenceRegressionTest {
    @Test public void exactMatchIsNotMislabelledAsSynonym(){
        OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make("телефон",true);
        String explanation=plan.sourceMatch("смартфон смартфона телефон");
        assertTrue(explanation,explanation.contains("телефон → телефон (точно)"));
    }
    @Test public void missingExcerptEvidenceIsNotInvented(){
        OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make("телефон",true);
        assertTrue(plan.sourceMatch("начало длинного сообщения").contains("индекс (проверь)"));
        DiscoveryRules.Hit hit=new DiscoveryRules.Hit("abc","Chat",1,"A","2026-01-01","excerpt",true);
        assertTrue(hit.truncated);
        assertEquals(4096,DiscoveryRules.PREVIEW_CHARS);
    }
    @Test public void exhaustedWindowCannotRequestMore(){
        assertEquals(0,HistoryPagePolicy.remaining(900,100,1000,false,40));
        assertEquals(0,HistoryPagePolicy.remaining(0,400,1000,false,40));
        assertEquals(0,HistoryPagePolicy.remaining(0,200,1000,true,40));
    }
}
