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
    @Test public void trailingBlankLinesDoNotEraseClarification(){
        String tail="Кто первым предложил встречу?";
        String topic=String.join("",java.util.Collections.nCopies(250,"а"));
        assertTrue(AnalystFollowup.compactQuestion(topic+"\n"+tail+"\n\n").endsWith(tail));
        assertTrue(AnalystFollowup.compactQuestion(topic+"\r\n"+tail+"\r\n  ").endsWith(tail));
        assertTrue(AnalystFollowup.compactQuestion(topic+"\n"+tail+"\n\u00a0").endsWith(tail));
        assertTrue(AnalystFollowup.compactQuestion(topic+"\r"+tail+"\r").endsWith(tail));
        java.util.Random r=new java.util.Random(149);
        for(int i=0;i<2000;i++){
            int budget=40+r.nextInt(141);
            String question=String.join("",java.util.Collections.nCopies(100+r.nextInt(30),"😀"))+"\n"+tail+String.join("",java.util.Collections.nCopies(1+r.nextInt(6),"\n"));
            String result=AnalystFollowup.compactQuestion(question,budget);
            assertTrue(result.length()<=budget);
            assertTrue(result.endsWith(tail));
            for(int j=0;j<result.length();j++){
                char ch=result.charAt(j);
                if(Character.isHighSurrogate(ch)){
                    assertTrue(j+1<result.length()&&Character.isLowSurrogate(result.charAt(++j)));
                }else assertFalse(Character.isLowSurrogate(ch));
            }
        }
    }
    @Test public void singleTermFallbackPreservesDictionaryVariants(){
        OfflineSynonymSearch.Plan p=OfflineSynonymSearch.make("laptop",true,false);
        assertTrue(p.singleTermQueries().contains("body:ноутбук*"));
        assertTrue(p.singleTermQueries().contains("body:laptop"));
        assertTrue(OfflineSynonymSearch.make("ноутбук встреча",true,false).singleTermQueries().isEmpty());
    }
    @Test public void unicodeBlankInputRejectedWithoutChangingInternalWhitespace(){
        AnalystFollowup f=new AnalystFollowup("a",null,"\u00a0Встреча\u202f");
        assertEquals("Встреча",f.previous);
        assertEquals("Встреча\u00a0в парке\nКогда?",f.compose("a",null,"\u00a0Встреча\u00a0в парке\u202f","\u2003Когда?\u00a0"));
        String[] blanks={" ","\t","\n","\r","\u00a0","\u202f","\u2003","\u3000","\u2028","\u2029"};
        java.util.Random r=new java.util.Random(156);
        for(int i=0;i<2000;i++){
            String padding=blanks[r.nextInt(blanks.length)]+blanks[r.nextInt(blanks.length)];
            try{f.compose("a",null,padding,"Когда?");fail("Blank topic");}catch(IllegalArgumentException expected){}
            try{f.compose("a",null,"Встреча",padding);fail("Blank clarification");}catch(IllegalArgumentException expected){}
            assertEquals("Тема\nУточнение",f.compose("a",null,padding+"Тема"+padding,padding+"Уточнение"+padding));
            assertTrue(AnalystFollowup.compactQuestion("а".repeat(200)+"\n"+padding.replace('\n',' ').replace('\r',' ')+"Когда?"+padding,40).endsWith("\nКогда?"));
        }
    }
    @Test public void lengthIsBoundedWithoutTruncationOrEmptyQuestions(){
        AnalystFollowup f=new AnalystFollowup("a",null,"Тема");
        String topic=String.join("",java.util.Collections.nCopies(358,"а"));
        assertEquals(360,f.compose("a",null,topic,"б").length());
        try{f.compose("a",null,topic,"бб");fail("No silent truncation");}catch(IllegalArgumentException expected){}
        try{f.compose("a",null,"Тема"," ");fail("No empty clarification");}catch(IllegalArgumentException expected){}
    }
}
