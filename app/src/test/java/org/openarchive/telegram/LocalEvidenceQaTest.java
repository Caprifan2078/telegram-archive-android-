package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class LocalEvidenceQaTest {
    private DiscoveryRules.Hit hit(String body){return new DiscoveryRules.Hit("abc","Test",7,"Author","",body);}
    @Test public void extractsOriginalEvidenceAndPrefersExact(){
        OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make("телефон",true);
        DiscoveryRules.Hit source=hit("Смартфон на столе. Телефон в комнате. Это другое событие.");
        LocalEvidenceQa.Quote q=LocalEvidenceQa.best(plan,source);
        assertNotNull(q);assertEquals("Телефон в комнате.",q.text);assertSame(source,q.source);assertEquals(1,q.exact);
    }
    @Test public void neverInventsMissingRequiredTerm(){
        OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make("телефон подарок",true);
        assertNull(LocalEvidenceQa.best(plan,hit("Телефон лежит на столе.")));
    }
    @Test public void adjacentSentencesKeepSourceContext(){
        OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make("телефон подарок",true);
        DiscoveryRules.Hit source=hit("Телефон лежит на столе. Это подарок. Потом ушли.");
        LocalEvidenceQa.Quote q=LocalEvidenceQa.best(plan,source);
        assertNotNull(q);assertTrue(source.body.contains(q.text));assertTrue(q.text.length()<=700);
    }
}
