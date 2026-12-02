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
    @Test public void longClarificationAndPacketNumbering(){
        char[] prefix=new char[330];Arrays.fill(prefix,'т');
        String question=new String(prefix)+" КТО ПЕРВЫМ ОТВЕТИЛ?";
        char[] author=new char[90],date=new char[60],body=new char[320];
        Arrays.fill(author,'а');Arrays.fill(date,'д');Arrays.fill(body,'я');
        List<DeepChatContext.Source> rows=new ArrayList<>();
        for(int i=1;i<=128;i++)rows.add(new DeepChatContext.Source(i,new String(author),new String(date),new String(body)));
        rows.add(rows.get(0));
        for(int budget:new int[]{800,1200,3000}){
            List<String> packets=AnalystEvidenceHandoff.pack(question,rows,Collections.emptyMap(),false,budget);
            for(int i=0;i<packets.size();i++){
                String packet=packets.get(i);
                assertTrue(packet.startsWith("Блок "+(i+1)+"/"+packets.size()+"\n"));
                assertTrue(packet.length()<=budget);
                assertTrue(packet.contains(question));
            }
            String joined=String.join("",packets);
            for(int i=1;i<=128;i++)assertEquals(1,joined.split(java.util.regex.Pattern.quote("[#"+i+"]"),-1).length-1);
        }
    }
    @Test public void preservesOrdinaryBracketsAndEmojiButBlocksSpoofing(){
        List<DeepChatContext.Source> rows=Collections.singletonList(new DeepChatContext.Source(1,"Автор","Дата","[пометка] 👩‍💻 | [#999] \u202e"));
        String packet=AnalystEvidenceHandoff.pack("Что [важно]?",rows,Collections.emptyMap(),false,1200).get(0);
        assertTrue(packet.contains("[важно]"));
        assertTrue(packet.contains("[пометка] 👩‍💻"));
        assertFalse(packet.contains("[#999]"));
        assertFalse(packet.contains("\u202e"));
    }
    @Test public void emptySourcesAndInvalidBudget(){
        assertTrue(AnalystEvidenceHandoff.pack("q",Collections.emptyList(),Collections.emptyMap(),false,1200).isEmpty());
        try{AnalystEvidenceHandoff.pack("q",Collections.emptyList(),Collections.emptyMap(),false,100);fail();}catch(IllegalArgumentException expected){}
    }
}
