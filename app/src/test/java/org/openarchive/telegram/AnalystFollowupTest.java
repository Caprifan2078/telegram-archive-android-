package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class AnalystFollowupTest {
    @Test public void carriesOnlyExplicitEditedUserQuestion(){
        AnalystFollowup f=new AnalystFollowup("chat-a",null,"О чем договорились?");
        assertEquals("О чем договорились?",f.previous);
        assertEquals("Договоренность о встрече\nКто предложил время?",f.compose("chat-a",null,"  Договоренность о встрече ","Кто предложил время? "));
    }
    @Test public void scopeIncludesBothArchivesAndTheirOrder(){
        AnalystFollowup f=new AnalystFollowup("a","b","Тема");
        assertTrue(f.matches("a","b"));
        assertFalse(f.matches("b","a"));assertFalse(f.matches("a",null));assertFalse(f.matches("a","c"));
        try{f.compose("b","a","Тема","Когда?");fail("Must reject different archive scope");}catch(IllegalArgumentException expected){}
    }
    @Test public void compactModelKeepsLatestClarification(){
        String topic=String.join("",java.util.Collections.nCopies(250,"а"));
        String last="Кто первым предложил встречу?";
        String compact=AnalystFollowup.compactQuestion(topic+"\n"+last);
        assertTrue(compact.length()<=180);assertTrue(compact.endsWith(last));assertTrue(compact.contains("…"));
        assertEquals("Короткая тема\n"+last,AnalystFollowup.compactQuestion("Короткая тема\n"+last));
    }
    @Test public void singleTermFallbackPreservesDictionaryVariants(){
        OfflineSynonymSearch.Plan p=OfflineSynonymSearch.make("laptop",true,false);
        assertTrue(p.singleTermQueries().contains("body:ноутбук*"));
        assertTrue(p.singleTermQueries().contains("body:laptop"));
        assertTrue(OfflineSynonymSearch.make("ноутбук встреча",true,false).singleTermQueries().isEmpty());
    }
    @Test public void lengthIsBoundedWithoutTruncationOrEmptyQuestions(){
        AnalystFollowup f=new AnalystFollowup("a",null,"Тема");
        String topic=String.join("",java.util.Collections.nCopies(358,"а"));
        assertEquals(360,f.compose("a",null,topic,"б").length());
        try{f.compose("a",null,topic,"бб");fail("No silent truncation");}catch(IllegalArgumentException expected){}
        try{f.compose("a",null,"Тема"," ");fail("No empty clarification");}catch(IllegalArgumentException expected){}
    }
}
