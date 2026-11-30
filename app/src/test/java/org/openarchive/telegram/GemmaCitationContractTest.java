package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class GemmaCitationContractTest {
    @Test public void sourcePromptRemainsIntactAndReceivesReminder(){
        String original="Данные: [#92] Игорь: Код 9137. Вопрос: Назови код и [#ID].";
        String prepared=GemmaCitationContract.prepare(original);
        assertTrue(prepared.startsWith(original+"\n"));
        assertTrue(prepared.contains("квадратные скобки"));
        assertTrue(prepared.contains("[#число]"));
        assertEquals(prepared,GemmaCitationContract.prepare(prepared));
    }
    @Test public void unrelatedPromptIsNotChanged(){
        assertEquals("Привет!",GemmaCitationContract.prepare("Привет!"));
        assertEquals("",GemmaCitationContract.prepare(""));
        assertNull(GemmaCitationContract.prepare(null));
    }
}
