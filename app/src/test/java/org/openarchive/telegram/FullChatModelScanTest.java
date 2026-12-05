package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class FullChatModelScanTest {
    @Test public void sameSourceLateFactRemainsVisibleEvenIfFinalMergeLosesIt()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        String first="[#1] Первый факт "+"а".repeat(240),late="[#1] Поздний факт "+"б".repeat(240);
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Что произошло?",true,false,true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->{
                if(p.contains("Объедини два конспекта"))return first;
                return p.contains("ПОЗДНИЙ_МАРКЕР")?late:first;
            },(a,b,c)->{});
        String body="НАЧАЛО "+"а".repeat(445)+" ПОЗДНИЙ_МАРКЕР "+"б".repeat(400);
        s.add(1,"А","date",body);s.finish();
        assertEquals(body.codePointCount(0,body.length()),report.chars);
        assertFalse(report.notes.contains("Поздний факт"));
        assertTrue(report.sameCitationMerges>0);
        assertTrue(report.blockNotes.get(0).contains("Поздний факт"));
        assertTrue(report.expandedNotes.contains("Поздний факт"));
        assertTrue(report.expandedNotes.length()<=AnalystExpandedNotes.CAP);
        assertTrue(report.blockNotes.get(0).contains("требуют проверки"));
        assertEquals(new LinkedHashSet<>(Collections.singletonList(1L)),report.independentRefs);
    }
    @Test public void longerSanitizedNoteRemainsAccessibleBeforeFinalClipping()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Что произошло?",true,false,true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] "+"а".repeat(420)+" Поздний факт [#1] [#999]",(a,b,c)->{});
        s.add(1,"А","date","сообщение");s.finish();
        assertTrue(report.notes.length()<=400);
        assertFalse(report.notes.contains("Поздний факт"));
        assertTrue(report.blockNotes.get(0).contains("Поздний факт"));
        assertFalse(report.blockNotes.get(0).contains("[#999]"));
        assertTrue(report.unverified);
        assertEquals(1,report.passes);
    }
    @Test public void sanitizedDiagnosticNotesAreRetainedButNotPromotedAcrossLayouts()throws Exception{
        for(boolean[] layout:new boolean[][]{{false,false},{true,false},{true,true}}){
            FullChatModelScan.Report report=new FullChatModelScan.Report();
            int limit=layout[1]?400:layout[0]?280:720;
            String raw="[#1] "+"а".repeat(limit+5)+" Сохранённый факт [#1] [#999]";
            FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Что произошло?",layout[0],true,layout[1],
                new java.util.concurrent.atomic.AtomicBoolean(),p->raw,(a,b,c)->{});
            s.add(1,"А","date","сообщение");s.finish();
            assertTrue(report.unverified);
            assertTrue(report.blockNotes.get(0).contains("Сохранённый факт"));
            assertFalse(report.blockNotes.get(0).contains("[#999]"));
            assertTrue(report.blockNotes.get(0).contains("[неизвестный источник]"));
            assertFalse(report.notes.contains("Сохранённый факт"));
            assertFalse(report.expandedNotes.contains("Сохранённый факт"));
            assertFalse(report.expandedNotes.contains("[неизвестный источник]"));
            assertFalse(report.independentRefs.contains(999L));
        }
    }
    @Test public void wideInt4LayoutPreservesExactInputAndBudgets()throws Exception{
        List<String> prompts=new ArrayList<>();
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Что произошло?",true,false,true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->{prompts.add(p);assertTrue(p.length()<=1300);return "[#1] факт";},(a,b,c)->{});
        String body="Наташа вышла замуж в 1813 году. 😀 ".repeat(480);
        s.add(1,"А","date",body);s.finish();
        assertEquals(body.codePointCount(0,body.length()),report.chars);
        assertEquals(460,s.partLimit);assertEquals(640,s.microLimit);assertEquals(400,s.noteLimit);
        assertTrue(prompts.stream().anyMatch(p->p.contains("Наташа вышла замуж в 1813 году.")));
        assertTrue(report.notes.contains("[#1]"));
        FullChatModelScan.Session legacy=new FullChatModelScan.Session(new FullChatModelScan.Report(),"q",true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->"НЕТ",(a,b,c)->{});
        assertEquals(280,legacy.partLimit);assertEquals(280,legacy.noteLimit);
    }
    @Test public void rawAndMergePromptsHaveDifferentMetadataRules()throws Exception{
        List<String> prompts=new ArrayList<>();
        FullChatModelScan.Session s=new FullChatModelScan.Session(new FullChatModelScan.Report(),"Вопрос",true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->{prompts.add(p);return "[#1] факт";},(a,b,c)->{});
        s.add(1,"Анна","date","сообщение");s.finish();
        s.merge("[#1] "+"а".repeat(200),"[#2] "+"б".repeat(200));
        assertEquals(2,prompts.size());
        assertTrue(prompts.get(0).contains("автор сообщения"));
        assertTrue(prompts.get(1).contains("Это конспекты, не реплики"));
        assertFalse(prompts.get(1).contains("автор сообщения"));
        assertFalse(prompts.get(0).contains("[#ID]"));
        assertFalse(prompts.get(1).contains("[#ID]"));
        for(String p:prompts)assertTrue(p.length()<=1300);
    }
    @Test public void attachmentOnlyHistoryPublishesBoundedBlocks()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session session=new FullChatModelScan.Session(report,"Вложения",false,true,new java.util.concurrent.atomic.AtomicBoolean(),
            p->{Set<Long> refs=FullChatModelScan.ids(p);return refs.isEmpty()?"НЕТ":"[#"+refs.iterator().next()+"]";},(a,b,c)->{});
        for(int i=1;i<=FullChatModelScan.MAX_BLOCK_FRAGMENTS*2+1;i++)session.add(i,"А","date","");
        session.finish();
        assertEquals(0,report.chars);assertEquals(3,report.blocks);assertEquals(3,report.blockNotes.size());
    }
    @Test public void fullScanPreservesFollowupWithinSmallBudget(){
        String topic="а".repeat(300),last="Кто первым предложил встречу?";
        FullChatModelScan.Session s=new FullChatModelScan.Session(new FullChatModelScan.Report(),topic+"\n"+last,true,
            new java.util.concurrent.atomic.AtomicBoolean(),p->"НЕТ",(a,b,c)->{});
        assertTrue(s.question.endsWith(last));assertTrue(s.question.length()<=140);
    }
    @Test public void longBodiesAreSplitWithoutLosingTextAndBlocksAreBounded()throws Exception{
        List<String> out=new ArrayList<>();FullChatModelScan.Chunks chunks=new FullChatModelScan.Chunks(out::add);
        String raw=String.join("",Collections.nCopies(2500,"я"))+"😀конец";
        chunks.add(1,"A","date",raw);chunks.add(2,"B","date","следующее");chunks.flush();
        String joined=String.join("",out);
        assertEquals(2500,joined.chars().filter(c->c=='я').count());
        assertTrue(joined.contains("😀конец"));assertTrue(joined.contains("следующее"));
        for(String block:out)assertTrue(block.length()<=FullChatModelScan.BLOCK);
        assertEquals(new LinkedHashSet<>(Arrays.asList(1L,2L)),FullChatModelScan.ids(joined));
    }
    @Test public void lightweightReadsEveryLogicalBlockAndKeepsIndependentNotes()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        List<String> seen=new ArrayList<>();
        FullChatModelScan.Session session=new FullChatModelScan.Session(report,"Что произошло?",true,new java.util.concurrent.atomic.AtomicBoolean(),prompt->{
            assertTrue(prompt.length()<=1300);seen.add(prompt);
            // deterministic fake generator: preserve all distinct source references.
            StringBuilder result=new StringBuilder();
            for(Long id:FullChatModelScan.ids(prompt))result.append("[#").append(id).append("] ");
            return result.toString();
        },(a,b,c)->{});
        String body=String.join("",Collections.nCopies(10000,"я"));
        session.add(1,"Анна","2026-01-01",body);
        session.add(2,"Борис","2026-01-02",body);
        session.add(3,"Анна","2026-01-03","😀конец");
        session.finish();
        assertEquals(20006,report.chars);
        assertEquals(3,report.blocks);
        assertEquals(3,report.blockNotes.size());
        assertTrue(report.blockNotes.get(0).contains("10000 знаков"));
        assertTrue(report.blockNotes.get(1).contains("[#2]"));
        assertTrue(report.blockNotes.get(2).contains("6 знаков"));
        assertEquals(new LinkedHashSet<>(Arrays.asList(1L,2L,3L)),FullChatModelScan.ids(report.notes));
        assertTrue(report.passes>report.blocks);
        assertTrue(seen.stream().anyMatch(s->s.contains("😀конец")));
    }
    @Test public void explicitEmptyNotesCannotEraseCitedFactsOrWasteMergeCalls()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->{throw new AssertionError("Neutral merge must not call model");},(a,b,c)->{});
        assertEquals("[#8] факт",s.merge("[#8] факт","- Нет подходящих фактов — НЕТ."));
        assertEquals("[#9] другой факт",s.merge("НЕТ","[#9] другой факт"));
        assertEquals("НЕТ",s.merge("НЕТ","Нет подходящих фактов."));
        assertEquals("[#8] факт",s.merge("[#8] факт","[#8] факт"));
        assertFalse(FullChatModelScan.Session.noFacts("Нет согласия [#8]"));
        assertFalse(FullChatModelScan.Session.noFacts("Нет подходящих фактов. Но есть важное событие."));
        assertEquals(0,report.passes);
    }
    @Test public void explicitEmptyChunkRetainsUncertaintyWithoutFabricatingFacts()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->"НЕТ",(a,b,c)->{});
        s.add(1,"А","date","сообщение");s.finish();
        assertEquals("НЕТ",report.notes);
        assertEquals(1,report.passes);
        assertTrue(report.unverified);
    }
    @Test public void emptyNativeAnswerRetriesCompleteEvidenceWithFinalAnswerCueOnlyOnce()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        List<String> prompts=new ArrayList<>();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->{
            prompts.add(p);return prompts.size()==1?"":"[#1] факт";
        },(a,b,c)->{});
        s.add(1,"А","date","сообщение");s.finish();
        assertEquals(2,report.passes);assertTrue(prompts.get(1).startsWith(prompts.get(0)));assertTrue(prompts.get(1).contains("без рассуждений"));
        assertEquals("[#1] факт",report.notes);assertTrue(report.unverified);
        assertEquals("сообщение".length(),report.chars);
    }
    @Test public void recoveryNeverTruncatesLongEvidence(){
        String longPrompt=String.join("",Collections.nCopies(1300,"я"));
        assertEquals(longPrompt,FullChatModelScan.Session.recoveryPrompt(longPrompt));
        String shortPrompt="[#7] Текст сообщения 😀";
        String retry=FullChatModelScan.Session.recoveryPrompt(shortPrompt);
        assertTrue(retry.startsWith(shortPrompt));
        assertTrue(retry.length()<=1300);
    }
    @Test public void repeatedEmptyNativeAnswerRemainsFailure()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->" ",(a,b,c)->{});
        s.add(1,"А","date","сообщение");
        try{s.finish();fail("Empty native inference must fail");}catch(java.io.IOException expected){}
        assertEquals(2,report.passes);assertEquals(0,report.chars);assertFalse(report.complete);
    }
    @Test public void fabricatedReferenceIsNotCarriedIntoSummary()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session session=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#999] [#1]",(a,b,c)->{});
        session.add(1,"А","date","текст");session.finish();
        assertTrue(report.unverified);
        assertFalse(FullChatModelScan.ids(report.notes).contains(999L));
    }
    @Test public void shortCitedNotesAreCombinedVerbatimWithoutAnotherNativeCall()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->{throw new AssertionError("Do not regenerate notes that fit");},(a,b,c)->{});
        String first="[#1] Анна: начало",second="[#2] Борис: конец";
        assertEquals(first+"\n"+second,s.merge(first,second));
        assertEquals(0,report.passes);
        assertEquals(0,report.mergeStepsWithLostRefs);
        assertFalse(report.unverified);
    }
    @Test public void gemmaModePreservesShortCitedNotesWithoutAnotherNativeCall()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",false,true,new java.util.concurrent.atomic.AtomicBoolean(),p->{throw new AssertionError("Short cited facts must not be regenerated");},(a,b,c)->{});
        String first="[#41] Вера: согласилась",second="[#42] Игорь: подтвердил";
        assertEquals(first+"\n"+second,s.merge(first,second));
        assertEquals(first,s.merge(first,"НЕТ"));
        assertEquals(second,s.merge("Нет подходящих фактов.",second));
        assertEquals(0,report.passes);
        assertEquals(0,report.mergeStepsWithLostRefs);
    }
    @Test public void gemmaModeStillReportsLossForOversizedMerge()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",false,true,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] факт",(a,b,c)->{});
        String first="[#1] "+"а".repeat(400),second="[#2] "+"б".repeat(400);
        assertEquals("[#1] факт",s.merge(first,second));
        assertEquals(1,report.passes);
        assertEquals(1,report.mergeStepsWithLostRefs);
        assertTrue(report.unverified);
    }
    @Test public void missingReferenceInMergeIsReportedEvenWithValidRemainingCitation()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Что произошло?",false,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] Анна", (a,b,c)->{});
        String merged=s.merge("[#1] Анна","[#2] Борис");
        assertEquals(new LinkedHashSet<>(Arrays.asList(1L,2L)),FullChatModelScan.ids(merged));
        assertTrue(merged.contains("[#2] Борис"));
        assertEquals(1,report.mergeFallbacks);
        assertEquals(1,report.mergeStepsWithLostRefs);
        assertTrue(report.unverified);
    }
    @Test public void oversizedNotesDoNotInventAssociationsOrExceedBudget()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] Первый", (a,b,c)->{});
        String first="[#1] "+String.join("",Collections.nCopies(200,"а"));
        String second="[#2] "+String.join("",Collections.nCopies(200,"б"));
        String merged=s.merge(first,second);
        assertTrue(merged.length()<=s.noteLimit);
        assertEquals(1,report.mergeStepsWithLostRefs);
        assertEquals(0,report.mergeFallbacks);
        assertTrue(report.unverified);
    }
    @Test public void retainingAllDistinctReferencesDoesNotFlagCompression()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] начало [#2] конец",(a,b,c)->{});
        s.merge("[#1] начало [#1] продолжение","[#2] конец");
        assertEquals(0,report.mergeStepsWithLostRefs);
        assertFalse(report.unverified);
    }
    @Test public void clippedNotesNeverCarryHalfOfCitationOrExceedBudget()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session session=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),
            p->"[#1] "+"я".repeat(270)+" [#2] конец",(a,b,c)->{});
        String result=session.merge("[#1] "+"а".repeat(150),"[#2] "+"б".repeat(150));
        assertTrue(result.length()<=session.noteLimit);
        assertFalse(AnalystPartEvidence.invalidSyntax(result));
        assertTrue(report.unverified);
        assertEquals(1,report.mergeStepsWithLostRefs);
    }
    @Test public void clippedMicroNotePreservesValidatedOriginalReferenceLedger()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session session=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),
            p->"[#1] "+"я".repeat(300)+" [#2] [#999]",(a,b,c)->{});
        session.add(1,"А","date","первое");
        session.add(2,"Б","date","второе");
        session.finish();
        assertEquals(new LinkedHashSet<>(Arrays.asList(1L,2L)),report.independentRefs);
        assertFalse(FullChatModelScan.ids(report.notes).contains(2L));
        assertFalse(report.independentRefs.contains(999L));
        assertTrue(report.unverified);
        assertEquals(1,report.passes);
    }
    @Test public void clippingModelOutputCannotHideDroppedReference()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",true,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] "+String.join("",Collections.nCopies(350,"я"))+" [#2]",(a,b,c)->{});
        s.merge("[#1] "+String.join("",Collections.nCopies(150,"а")),"[#2] "+String.join("",Collections.nCopies(150,"б")));
        assertEquals(1,report.mergeStepsWithLostRefs);
        assertTrue(report.unverified);
    }
    @Test public void failedMergeDoesNotErasePublishedBlockNotes()throws Exception{
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        List<String> published=new ArrayList<>();
        FullChatModelScan.Session s=new FullChatModelScan.Session(report,"Вопрос",false,new java.util.concurrent.atomic.AtomicBoolean(),p->{
            if(p.contains("УНИКАЛЬНО_ПЕРВЫЙ")&&p.contains("УНИКАЛЬНО_ВТОРОЙ"))throw new java.io.IOException("Synthetic reduction failure");
            return FullChatModelScan.ids(p).contains(2L)?"[#2] УНИКАЛЬНО_ВТОРОЙ":"[#1] УНИКАЛЬНО_ПЕРВЫЙ";
        },new FullChatModelScan.Progress(){
            public void update(long a,long b,long c){}
            public void block(long index,String note){published.add(note);}
        });
        s.add(1,"А","date",String.join("",Collections.nCopies(10000,"я")));
        s.add(2,"Б","date","конец");
        try{s.finish();fail("Expected reduction failure");}catch(java.io.IOException expected){}
        assertEquals(2,report.blocks);
        assertEquals(2,published.size());
        assertTrue(published.get(0).contains("[#1]"));
        assertTrue(published.get(1).contains("[#2]"));
        assertFalse(report.complete);
    }

    @Test public void exactRepeatedMergeReusesOnlyCompleteCitationPreservingAnswer()throws Exception{
        FullChatModelScan.Report r=new FullChatModelScan.Report();
        java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean();
        FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Вопрос",false,cancel,p->"[#1] начало [#2] конец",(a,b,c)->{});
        assertEquals("[#1] начало [#2] конец",s.merge("[#1] A","[#2] B"));
        assertEquals("[#1] начало [#2] конец",s.merge("[#1] A","[#2] B"));
        assertEquals(1,r.passes);assertEquals(1,r.memoHits);
        s.merge("[#1] A","[#2] Changed");
        assertEquals(2,r.passes);assertEquals(1,r.memoHits);
        cancel.set(true);
        try{s.merge("[#1] A","[#2] B");fail("Cancellation must beat cache hit");}
        catch(InterruptedException expected){}
        assertEquals(1,r.memoHits);
    }
    @Test public void lostOrFabricatedReferencesNeverEnterMemo()throws Exception{
        FullChatModelScan.Report r=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Вопрос",false,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] [#999]",(a,b,c)->{});
        s.merge("[#1] A","[#2] B");s.merge("[#1] A","[#2] B");
        assertEquals(2,r.passes);assertEquals(0,r.memoHits);assertTrue(r.unverified);
    }
    @Test public void separateSessionsNeverShareMemo()throws Exception{
        for(int i=0;i<2;i++){
            FullChatModelScan.Report r=new FullChatModelScan.Report();
            FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Вопрос",false,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] [#2]",(a,b,c)->{});
            s.merge("[#1] A","[#2] B");
            assertEquals(1,r.passes);assertEquals(0,r.memoHits);
        }
    }
    @Test public void referenceOnlyAnswerNeverEntersMemo()throws Exception{
        FullChatModelScan.Report r=new FullChatModelScan.Report();
        FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Вопрос",false,new java.util.concurrent.atomic.AtomicBoolean(),p->"[#1] [#2]",(a,b,c)->{});
        s.merge("[#1] A","[#2] B");s.merge("[#1] A","[#2] B");
        assertEquals(2,r.passes);assertEquals(0,r.memoHits);assertTrue(r.unverified);
    }
    @Test public void memoNeverExceedsMemoryBudgetAndEvictsLeastRecentlyUsed(){
        ScanPromptMemo m=new ScanPromptMemo();
        m.put("first","value");
        for(int i=0;i<31;i++)m.put("key"+i,"v");
        assertEquals("value",m.get("first"));
        m.put("newest","v");
        assertNull(m.get("key0"));assertEquals("value",m.get("first"));
        m.put("oversize","я".repeat(ScanPromptMemo.MAX_CHARS));
        assertNull(m.get("oversize"));
        for(int i=0;i<5000;i++){
            m.put("large"+i,"я".repeat(4000));
            assertTrue(m.size()<=ScanPromptMemo.MAX_ENTRIES);
            assertTrue(m.chars()<=ScanPromptMemo.MAX_CHARS);
        }
        assertNotNull(m.get("large4999"));assertNull(m.get("large0"));
    }
}
