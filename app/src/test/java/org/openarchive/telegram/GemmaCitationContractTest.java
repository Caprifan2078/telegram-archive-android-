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
    @Test public void adaptersKeepActualCompletionCueLast(){
        for(String cue:new String[]{"Ответ:","Итог:","Конспект:","Краткий ответ:","Итоговый ответ с номерами источников [#число]:"}){
            String original="[#92] Игорь | Код 9137.\nВопрос: Назови код.\n"+cue;
            for(java.util.function.UnaryOperator<String> adapter:java.util.Arrays.<java.util.function.UnaryOperator<String>>asList(
                    GemmaCitationContract::prepare,AnalystShortPrompt::prepare,AnalystChatTemplate::attributed)){
                String prepared=adapter.apply(original);
                assertTrue(prepared,prepared.endsWith("\n"+cue));
                assertTrue(prepared.contains("[#92] Игорь | Код 9137."));
                assertTrue(prepared.contains("Вопрос: Назови код."));
                assertEquals(prepared,adapter.apply(prepared));
            }
        }
    }
    @Test public void unrelatedPromptIsNotChanged(){
        assertEquals("Привет!",GemmaCitationContract.prepare("Привет!"));
        assertEquals("",GemmaCitationContract.prepare(""));
        assertNull(GemmaCitationContract.prepare(null));
    }
}
