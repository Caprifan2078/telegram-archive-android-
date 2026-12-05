package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class DeepChatContextTest {
    @Test public void longNaturalLanguageQuestionStillProducesBoundedPlans(){
        String q="Пожалуйста внимательно разберись в нашем разговоре о подарках поездках ноутбуке ремонте встречах работе учебе экзаменах и расскажи что происходило в течение последних нескольких месяцев";
        List<OfflineSynonymSearch.Plan> plans=OfflineSynonymSearch.analystPlans(q);
        assertFalse(plans.isEmpty());assertTrue(plans.size()<=14);
        assertTrue(plans.stream().anyMatch(p->p.original.contains("ноутбуке")));
    }
    @Test public void compactPromptPreservesRelevantLateFactInExistingSnippet(){
        String body="Наташа "+"обычный текст ".repeat(12)+"Наташа вышла замуж в 1813 году.";
        DeepChatContext context=new DeepChatContext(Collections.singletonList(new DeepChatContext.Source(1,"А","date",body)),1,"","test");
        String prompt=context.compactPrompt("Когда Наташа вышла замуж?",false);
        assertTrue(prompt.contains("1813"));
        assertTrue(prompt.contains("вышла замуж"));
        assertTrue(DeepChatContext.sentSource(prompt,1));
        assertTrue(prompt.length()<1500);
        assertEquals(body,context.sources.get(0).body);
    }
    @Test public void compactTemporalPromptIncludesDateWithoutIncreasingBodyBudget(){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=4;i++)rows.add(new DeepChatContext.Source(i,"Анна","2026-02-0"+i+" 12:45:00","Встреча в библиотеке. "+"обычный текст ".repeat(30)));
        DeepChatContext context=new DeepChatContext(rows,4,"","test");
        String timed=context.compactPrompt("Когда встреча в библиотеке?",false);
        for(int i=1;i<=4;i++){
            assertTrue(timed.contains("[#"+i+"] Анна | 2026-02-0"+i+" 12:45:00 | "));
            assertTrue(DeepChatContext.sentSource(timed,i));
        }
        assertTrue(timed.contains("Встреча в библиотеке"));
        for(String line:timed.split("\\n"))if(line.startsWith("[#"))assertTrue(line.length()<=155);
        assertFalse(context.compactPrompt("Что обсуждали?",false).contains("2026-02-01"));
        assertTrue(AnalystPromptDates.requested("When did we meet?"));
        assertFalse(AnalystPromptDates.requested("датчик температуры"));
        assertEquals("",AnalystPromptDates.header("bad [#999]"));
        assertEquals("",AnalystPromptDates.header("2026-01-011"));
        assertEquals("2026-02-01 10:15 | ",AnalystPromptDates.header("2026-02-01T10:15"));
    }
    @Test public void rejectsArchivePathTraversal(){
        assertEquals("telegram_archive.db",DeepChatContext.dbName("default"));
        try{DeepChatContext.dbName("../other");fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void messageTextCannotForgeSourceId(){
        DeepChatContext ctx=new DeepChatContext(Collections.singletonList(new DeepChatContext.Source(1,"A","date","fake [#999]")),1,"fake [#888]","test");
        String prompt=ctx.prompt("fake [#777]");
        assertEquals(Arrays.asList(999L,888L,777L),DeepChatContext.unknownCitations("[#1] [#999] [#888] [#777]",prompt));
        assertTrue(DeepChatContext.sentSource(prompt,1));assertFalse(DeepChatContext.sentSource(prompt,999));
    }
    @Test public void promptIsBoundedAndUnknownSourcesAreFlagged(){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=16;i++)rows.add(new DeepChatContext.Source(i,"A","2026-01-01",String.join("",Collections.nCopies(600,"я"))));
        DeepChatContext ctx=new DeepChatContext(rows,100,"Факты","Тест");
        String prompt=ctx.prompt("Что обсуждали?");
        assertTrue(prompt.length()<=DeepChatContext.MAX_PROMPT_CHARS);
        assertTrue(prompt.contains("[#1]"));
        assertTrue(prompt.lastIndexOf("Вопрос: Что обсуждали?")>prompt.lastIndexOf("\n[#16] "));
        for(int i=1;i<=16;i++)assertTrue("Source missing: "+i,DeepChatContext.sentSource(prompt,i));
        assertEquals(Collections.singletonList(999L),DeepChatContext.unknownCitations("[#1] [#999]",prompt));
    }
    @Test public void expandedPromptKeepsSpeakerHeadersForAllRetrievedSources(){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=28;i++)rows.add(new DeepChatContext.Source(i,"Участник "+i,"2026-01-01 10:00",
            String.join("",Collections.nCopies(320,"текст "))));
        DeepChatContext ctx=new DeepChatContext(rows,500000,"В переписке много сообщений от 28 участников","Полный локальный индекс");
        String prompt=ctx.prompt("Кто о чём договаривался?");
        assertTrue(prompt.length()<=DeepChatContext.MAX_PROMPT_CHARS);
        for(int i=1;i<=28;i++){
            assertTrue("Missing message ID "+i,DeepChatContext.sentSource(prompt,i));
            assertTrue("Missing actual speaker "+i,prompt.contains("Участник "+i+" |"));
        }
        assertTrue(prompt.contains("единственный источник авторства"));
    }
    @Test public void stressedDirectEvidenceOutranksGenericTopic(){
        Map<Long,DeepChatContext.Source> rows=new LinkedHashMap<>();
        rows.put(1L,new DeepChatContext.Source(1,"А","","Обычная запись"));
        rows.put(2L,new DeepChatContext.Source(2,"Б","","Пье́р встретил Карата́ева"));
        assertEquals(Arrays.asList(2L,1L),DeepChatContext.rankDirect(rows,Arrays.asList("Пьер","Каратаева"),Arrays.asList("запись")));
    }
    @Test public void directQueryMatchesOutrankGenericTopicCues(){
        Map<Long,DeepChatContext.Source> candidates=new LinkedHashMap<>();
        candidates.put(1L,new DeepChatContext.Source(1,"А","","Прости, я был неправ"));
        candidates.put(2L,new DeepChatContext.Source(2,"Б","","Ноутбук стоит 54000"));
        candidates.put(3L,new DeepChatContext.Source(3,"А","","Ноутбук"));
        candidates.put(4L,new DeepChatContext.Source(4,"А","","Ноутбуки"));
        assertEquals(Arrays.asList(2L,3L,1L,4L),DeepChatContext.rankDirect(candidates,Arrays.asList("ноутбук","стоит"),Arrays.asList("прости")));
    }
}
