package org.openarchive.telegram;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;
public class AnalystBlockDialogueTest {
    @Test public void actualContextPartitionsTopTwelveWithBoundedPrompts()throws Exception{
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=28;i++)rows.add(new DeepChatContext.Source(i,"Анна","2026-01-01","Встреча "+i+" "+"я".repeat(300)));
        DeepChatContext c=new DeepChatContext(rows,28,"","test",Arrays.asList(28L,27L),true);
        List<String> prompts=c.blockPrompts("Когда встреча?");
        assertEquals(3,prompts.size());
        assertTrue(DeepChatContext.sentSource(prompts.get(0),28));
        Set<Long> all=new LinkedHashSet<>();
        for(String p:prompts){
            assertTrue(p.length()<=1300);Set<Long> ids=AnalystBlockAnswer.ids(p,true);
            assertEquals(4,ids.size());assertTrue(Collections.disjoint(all,ids));all.addAll(ids);
        }
        assertEquals(12,all.size());
        AnalystBlockAnswer.Result answer=AnalystBlockAnswer.run(prompts,new AtomicBoolean(),p->"Факт [#"+AnalystBlockAnswer.ids(p,true).iterator().next()+"]",(d,t)->{});
        assertEquals(3,answer.accepted);assertEquals(all,answer.sent);assertFalse(answer.incomplete);
        assertEquals(28,c.sources.size());
    }
}
