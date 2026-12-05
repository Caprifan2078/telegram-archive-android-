package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class AnalystQuotationEvidenceTest {
    private static final String PROMPT="Источники:\n[#1] Анна | 2026-02-01 17:45 | Ноутбук стоит пятьдесят тысяч рублей. Встреча будет завтра.\n[#2] Борис | Телефон стоит семьдесят тысяч рублей. Я не приду сегодня.\nВопрос: «Я согласен на сделку»?\nИтог:";
    private static int check(String text){return AnalystQuotationEvidence.unsupportedCount(text,PROMPT);}
    @Test public void actualQuotedPhrasesAllowWhitespaceAndCase(){
        assertEquals(0,check("Анна: «НОУТБУК  СТОИТ пятьдесят тысяч рублей» [#1]"));
        assertEquals(0,check("Борис: “Я не приду сегодня” [#2]"));
        assertEquals(0,check("Анна: \"Встреча будет завтра.\" [#1]"));
    }
    @Test public void inventedOrMisattributedQuotesAreFlagged(){
        assertEquals(1,check("Анна: «Ноутбук стоит семьдесят тысяч рублей» [#1]"));
        assertEquals(1,check("Анна: «Я согласен на сделку» [#1]"));
        assertEquals(2,check("Анна: «Я не приду сегодня» [#1]. Борис: «Встреча будет завтра» [#2]."));
        assertEquals(2,check("Анна: «Я не приду сегодня» [#1]\nБорис: «Встреча будет завтра» [#2]"));
    }
    @Test public void jointCitationsAndFollowingCitationLineRemainAdvisory(){
        assertEquals(0,check("«Я не приду сегодня» [#1] [#2]"));
        assertEquals(0,check("«Встреча будет завтра»\n[#1]"));
        assertEquals(0,check("Тема «ноутбук» [#1]"));
        assertEquals(0,check("«Ноутбук стоит … рублей» [#1]"));
        assertEquals(0,check("Нет прямой цитаты."));
    }
    @Test public void sourceWordsMustBeContiguousAndNotMetadata(){
        String prompt="Источники:\n[#9] Анна Мария Иванова | Встреча была давно.\nВопрос: что сказано?";
        assertEquals(1,AnalystQuotationEvidence.unsupportedCount("«Анна Мария Иванова» [#9]",prompt));
        assertEquals(1,AnalystQuotationEvidence.unsupportedCount("«стреча была давно» [#9]",prompt));
        assertEquals(0,AnalystQuotationEvidence.unsupportedCount("«Встреча была давно» [#9]",prompt));
    }
}
