package org.openarchive.telegram;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnalystEvidenceWindowTest {
    @Test public void actualCompactPromptRetainsRelevantLatePassageAndOriginalId(){
        String body="— Как не скучно, соколик. Меня Платоном звать; Каратаевы прозвище, — прибавил он, видимо, с тем, чтобы облегчить Пьеру обращение к нему. — Соколиком на службе прозвали. Как не скучать, соколик! Москва, она городам мать. Как не скучать на это смотреть.";
        DeepChatContext context=new DeepChatContext(Collections.singletonList(new DeepChatContext.Source(9073,"Том 4, строка 332","",body)),11247,"","test");
        assertFalse(body.substring(0,140).contains("Москва"));
        String prompt=context.compactPrompt("Какой город Каратаев назвал городам матью?",false);
        assertTrue(prompt,prompt.contains("Москва, она городам мать"));
        assertTrue(DeepChatContext.sentSource(prompt,9073));
        assertEquals(body,context.sources.get(0).body);
        for(String line:prompt.split("\\n"))if(line.startsWith("[#9073]")){
            String excerpt=line.substring(line.indexOf(" | ")+3);
            assertTrue(excerpt.length()<=140);
            assertTrue(body.contains(excerpt.replaceFirst("^…","").replaceFirst("…$","")));
        }
    }
}
