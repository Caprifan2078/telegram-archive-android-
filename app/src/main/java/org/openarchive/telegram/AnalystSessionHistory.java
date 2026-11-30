package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Ephemeral, archive-scoped result workspace. Never feeds generated answers into
 * future prompts. UI-thread owned, bounded, and not persisted or copied to disk. */
final class AnalystSessionHistory {
    static final int CAPACITY=8, MAX_ANSWER=16000, MAX_SOURCES=128;
    static final class Entry {
        final String question,title,answer;
        final List<DeepChatContext.Source> sources;
        final Map<Long,DualAnalystContext.Link> links;
        final boolean modelAnswer;
        Entry(String question,String title,String answer,List<DeepChatContext.Source> sources,
                Map<Long,DualAnalystContext.Link> links,boolean modelAnswer){
            this.question=question;this.title=title;this.answer=DeepChatContext.clip(answer,MAX_ANSWER);
            this.sources=Collections.unmodifiableList(new ArrayList<>(sources.subList(0,Math.min(MAX_SOURCES,sources.size()))));
            Map<Long,DualAnalystContext.Link> local=new LinkedHashMap<>();
            for(DeepChatContext.Source src:this.sources)if(links.containsKey(src.id))local.put(src.id,links.get(src.id));
            this.links=Collections.unmodifiableMap(local);this.modelAnswer=modelAnswer;
        }
    }
    private final String archive,compare;
    private final List<Entry> entries=new ArrayList<>();
    AnalystSessionHistory(String archive,String compare){this.archive=archive;this.compare=compare;}
    boolean matches(String a,String b){return archive!=null&&Objects.equals(archive,a)&&Objects.equals(compare,b);}
    boolean add(String a,String b,String q,String title,String answer,List<DeepChatContext.Source> sources,
            Map<Long,DualAnalystContext.Link> links,boolean modelAnswer){
        if(!matches(a,b)||q==null||q.trim().isEmpty())return false;
        entries.add(0,new Entry(DeepChatContext.clip(q,360),title,answer,sources,links,modelAnswer));
        if(entries.size()>CAPACITY)entries.remove(entries.size()-1);
        return true;
    }
    List<Entry> snapshot(String a,String b){
        return matches(a,b)?Collections.unmodifiableList(new ArrayList<>(entries)):Collections.emptyList();
    }
    void clear(){entries.clear();}
}
