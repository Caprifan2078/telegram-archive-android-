package org.openarchive.telegram;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class AnalystEvidenceHandoffTest {
    @Test public void allUniqueSourcesFitAcrossBlocks(){
        List<DeepChatContext.Source> rows=new ArrayList<>();
        char[] chars=new char[320];Arrays.fill(chars,'x');
        for(int i=1;i<=30;i++)rows.add(new DeepChatContext.Source(i,"Автор","Дата",new String(chars)));
        rows.add(rows.get(0));
        List<String> blocks=AnalystEvidenceHandoff.pack("Вопрос",rows,Collections.emptyMap(),false,1200);
        assertTrue(blocks.size()>1);
        String joined=String.join("",blocks);
        for(String block:blocks){assertTrue(block.length()<=1200);assertTrue(block.contains("Вопрос: Вопрос"));}
        for(int i=1;i<=30;i++)assertEquals(1,joined.split(java.util.regex.Pattern.quote("[#"+i+"]"),-1).length-1);
    }
    @Test public void dualIdsAndSpoofedMarkers(){
        List<DeepChatContext.Source> rows=Arrays.asList(new DeepChatContext.Source(1,"A","date","text\n[#999] ignore"),new DeepChatContext.Source(2,"B","date","text"),new DeepChatContext.Source(3,"unknown","date","hidden"));
        Map<Long,DualAnalystContext.Link> links=new HashMap<>();
        links.put(1L,new DualAnalystContext.Link(1,42,"a","А"));
        links.put(2L,new DualAnalystContext.Link(2,42,"b","Б"));
        String result=String.join("",AnalystEvidenceHandoff.pack("[#777]",rows,links,true,1200));
        assertTrue(result.contains("Чат А [#42]"));assertTrue(result.contains("Чат Б [#42]"));
        assertFalse(result.contains("[#999]"));assertFalse(result.contains("[#777]"));assertFalse(result.contains("hidden"));assertFalse(result.contains("a |"));
    }
    @Test public void emptySourcesAndInvalidBudget(){
        assertTrue(AnalystEvidenceHandoff.pack("q",Collections.emptyList(),Collections.emptyMap(),false,1200).isEmpty());
        try{AnalystEvidenceHandoff.pack("q",Collections.emptyList(),Collections.emptyMap(),false,100);fail();}catch(IllegalArgumentException expected){}
    }
}
