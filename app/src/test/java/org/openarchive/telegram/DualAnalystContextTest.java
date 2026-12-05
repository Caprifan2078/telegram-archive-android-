package org.openarchive.telegram;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class DualAnalystContextTest {
    private static DeepChatContext sample(String body,int count){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=count;i++)rows.add(new DeepChatContext.Source(i,"Одинаковое имя","2026-01-01",body+" "+i));
        return new DeepChatContext(rows,count,"Всего: "+count,"test");
    }
    @Test public void identicalOriginalIdsRemainSeparateAndEvidenceBalanced(){
        DualAnalystContext d=DualAnalystContext.combine("first",sample("Первая",16),"second",sample("Вторая",16));
        assertEquals(16,d.context.sources.size());
        assertEquals(16,d.links.size());
        assertEquals(8,d.links.values().stream().filter(x->x.archive.equals("first")).count());
        assertEquals(8,d.links.values().stream().filter(x->x.archive.equals("second")).count());
        assertEquals(1,d.links.get(1L).messageId);
        assertEquals(1,d.links.get(2L).messageId);
        assertEquals("first",d.links.get(1L).archive);
        assertEquals("second",d.links.get(2L).archive);
        assertEquals(16,d.links.get(15L).messageId);
        assertEquals(16,d.links.get(16L).messageId);
        String prompt=d.prompt("Кто поддерживал собеседника?");
        assertTrue(prompt.length()<=DeepChatContext.MAX_PROMPT_CHARS);
        for(long id=1;id<=16;id++)assertTrue(DeepChatContext.sentSource(prompt,id));
        assertTrue(prompt.contains("А: Одинаковое имя"));
        assertTrue(prompt.contains("Б: Одинаковое имя"));
    }
    @Test public void smallArchiveIsNotDuplicatedToFillQuota(){
        DualAnalystContext d=DualAnalystContext.combine("first",sample("A",1),"second",sample("B",16));
        assertEquals(9,d.links.size());
        assertEquals(1,d.links.values().stream().filter(x->x.archive.equals("first")).count());
    }
    @Test(expected=IllegalArgumentException.class) public void sameArchiveRejected(){
        DualAnalystContext.combine("same",sample("A",1),"same",sample("B",1));
    }

    @Test public void compactPromptIncludesBothSidesAndHasSmallBudget(){
        DualAnalystContext d=DualAnalystContext.combine("first",sample("A",16),"second",sample("B",16));
        String prompt=d.context.compactPrompt("Сравни чаты",true);
        assertTrue(prompt.length()<1500);
        assertTrue(d.citesBoth("[#1] [#2]",prompt));
        assertFalse(d.citesBoth("[#1] [#16]",prompt));
        assertFalse(DeepChatContext.sentSource(prompt,16));
    }
    @Test public void numericEvidenceFromBothArchivesDoesNotDisplaceEitherSide(){
        List<DeepChatContext.Source> left=new ArrayList<>(),right=new ArrayList<>();
        for(int i=1;i<=8;i++){
            left.add(new DeepChatContext.Source(i,"Имя","",i==7?"Встреча в 2025 году была в мае.":"Обычная запись"));
            right.add(new DeepChatContext.Source(i,"Имя","",i==8?"Встреча в 2025 году была в июне.":"Обычная запись"));
        }
        DualAnalystContext d=DualAnalystContext.combine("a",new DeepChatContext(left,8,"","test"),
            "b",new DeepChatContext(right,8,"","test"));
        String prompt=d.context.compactPrompt("Сравни встречи в 2025 году",true);
        assertTrue(prompt,DeepChatContext.sentSource(prompt,13));
        assertTrue(prompt,DeepChatContext.sentSource(prompt,16));
        assertEquals(2,d.links.values().stream().filter(x->x.side.equals("А")&&DeepChatContext.sentSource(prompt,x.promptId)).count());
        assertEquals(2,d.links.values().stream().filter(x->x.side.equals("Б")&&DeepChatContext.sentSource(prompt,x.promptId)).count());
        assertTrue(prompt.length()<=1000);
        assertTrue(d.citesBoth("А: май [#13]; Б: июнь [#16]",prompt));
    }
    @Test public void comparativeFollowupPreservesClarificationAndRejectsMixedInvalidReferences(){
        DualAnalystContext d=DualAnalystContext.combine("first",sample("A",16),"second",sample("B",16));
        String last="Кто первым предложил встречу?";
        String prompt=d.prompt("я".repeat(300)+"\n"+last);
        assertTrue(prompt.contains(last));
        assertTrue(prompt.length()<=DeepChatContext.MAX_PROMPT_CHARS);
        assertTrue(d.citesBoth("[#1] [#2]",prompt));
        assertFalse(d.citesBoth("[#01] [#2]",prompt));
        assertFalse(d.citesBoth("[#1] [#2] [#999]",prompt));
        assertFalse(d.citesBoth("[#1] [#2] [#999",prompt));
    }
    @Test public void randomizedDualSelectionPreservesUniqueSourcesAndPriorities(){
        Random rng=new Random(154);
        for(int trial=0;trial<1000;trial++){
            int a=rng.nextInt(29),b=rng.nextInt(29);
            boolean priority=rng.nextBoolean();
            DeepChatContext left=duplicated(a,rng.nextBoolean(),priority);
            DeepChatContext right=duplicated(b,rng.nextBoolean(),priority);
            DualAnalystContext d=DualAnalystContext.combine("a",left,"b",right);
            Set<Long> first=new HashSet<>(),second=new HashSet<>();
            int number=0;
            for(DualAnalystContext.Link link:d.links.values()){
                assertEquals(++number,link.promptId);
                assertTrue(("А".equals(link.side)?first:second).add(link.messageId));
            }
            assertEquals(Math.min(8,a),first.size());
            assertEquals(Math.min(8,b),second.size());
            assertEquals(d.context.sources.size(),d.links.size());
            if(priority&&a>0)assertEquals(a,d.links.get(1L).messageId);
            String latest="Кто первым предложил встречу?";
            String q="😀".repeat(120+rng.nextInt(40))+"\n"+latest;
            assertTrue(d.prompt(q).contains(latest));
        }
    }
    private static DeepChatContext duplicated(int count,boolean duplicates,boolean priority){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=count;i++){
            DeepChatContext.Source row=new DeepChatContext.Source(i,"Имя","дата","текст "+i);
            rows.add(row);if(duplicates)rows.add(row);
        }
        return new DeepChatContext(rows,count,"facts","test",
            priority&&count>0?Collections.singletonList((long)count):Collections.emptyList(),count>0);
    }
    @Test public void comparativeAnswerMustCiteBothRealSources(){
        DualAnalystContext d=DualAnalystContext.combine("first",sample("A",1),"second",sample("B",1));
        String prompt=d.prompt("Сравни чаты");
        assertTrue(d.citesBoth("[#1] и [#2]",prompt));
        assertFalse(d.citesBoth("[#1] и [#999]",prompt));
        assertFalse(d.citesBoth("[#1] [#1]",prompt));
        assertFalse(d.citesBoth("",prompt));
    }
}
