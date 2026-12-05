package org.openarchive.telegram;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public final class AnalystNumericEvidenceTest {
    private static final String PROMPT="Факты: 70000 сообщений\nИсточники:\n[#1] Анна | 2026-02-01 17:45 | Ноутбук стоит 54 000 рублей.\n[#2] Борис | 2026-02-02 | Телефон стоит 70000 рублей.\nВопрос: Стоит ли 60000?\nИтог:";
    @Test public void actualCitedNumbersAndGroupedAmountsAreAccepted(){
        assertTrue(AnalystNumericEvidence.absent("54\u00a0000 рублей [#1]",PROMPT).isEmpty());
        assertTrue(AnalystNumericEvidence.absent("2026-02-01 в 17:45 [#1]",PROMPT).isEmpty());
        assertTrue(AnalystNumericEvidence.absent("1. Стоит 54000 [#1]\n2. Телефон 70000 [#2]",PROMPT).isEmpty());
    }
    @Test public void unknownValuesNotBorrowedFromQuestionFactsOrUncitedMessage(){
        assertEquals(Arrays.asList("70000","60000","99999"),AnalystNumericEvidence.absent("70000, 60000 и 99999 [#1]",PROMPT));
        assertEquals(Collections.singletonList("2026-02-02"),AnalystNumericEvidence.absent("2026-02-02 [#1]",PROMPT));
        assertEquals(Collections.singletonList("17:46"),AnalystNumericEvidence.absent("17:46 [#1]",PROMPT));
    }
    @Test public void swappedNumbersCannotBorrowFromAnotherCitedLine(){
        assertEquals(Arrays.asList("70000","54000"),AnalystNumericEvidence.absent(
            "Ноутбук 70000 [#1]\nТелефон 54000 [#2]",PROMPT));
        assertEquals(Arrays.asList("70000","54000"),AnalystNumericEvidence.absent(
            "Ноутбук 70000 [#1]. Телефон 54000 [#2].",PROMPT));
        assertTrue(AnalystNumericEvidence.absent("Ноутбук 54000 [#1]. Телефон 70000 [#2].",PROMPT).isEmpty());
    }
    @Test public void jointCitationsAndFollowingCitationLineRemainSupported(){
        assertTrue(AnalystNumericEvidence.absent("Цены 54000 и 70000 [#1] [#2]",PROMPT).isEmpty());
        assertTrue(AnalystNumericEvidence.absent("Цена ноутбука 54000\n[#1]",PROMPT).isEmpty());
        assertEquals(Collections.singletonList("17:46"),AnalystNumericEvidence.absent(
            "Встреча в 17:46 [#1]. Телефон 70000 [#2].",PROMPT));
    }
    @Test public void citeIdIsNotNumericEvidenceAndPartsStayIndependent(){
        String prompt="Источники:\n[#12345] А | Цена 12,5\nВопрос: сколько?";
        assertEquals(Collections.singletonList("12345"),AnalystNumericEvidence.absent("Цена 12345 [#12345]",prompt));
        assertTrue(AnalystNumericEvidence.absent("12.5 [#12345]",prompt).isEmpty());
        assertEquals(Collections.singletonList("54000"),AnalystNumericEvidence.absent("54000 [#1]","Источники:\n[#1] А | Цена 70000"));
        assertTrue(AnalystNumericEvidence.absent("Недостаточно сведений.",PROMPT).isEmpty());
    }
}
