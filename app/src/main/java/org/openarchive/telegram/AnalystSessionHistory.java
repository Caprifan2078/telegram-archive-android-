package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Ephemeral, archive-scoped result workspace. Never feeds generated answers into
 * future prompts. UI-thread owned, bounded, and not persisted or copied to disk. */
final class AnalystSessionHistory {
    static final int CAPACITY=8, MAX_ANSWER=16000, MAX_SOURCES=128;
    static final class Entry {
        final String question,title,answer,reviewWarning;
        final List<DeepChatContext.Source> sources;
        final Map<Long,DualAnalystContext.Link> links;
        final boolean modelAnswer, answerTruncated;
        final int inputSourceCount, missingCitations;
        Entry(String question,String title,String answer,List<DeepChatContext.Source> sources,
                Map<Long,DualAnalystContext.Link> links,boolean modelAnswer){
            this(question,title,answer,sources,links,modelAnswer,"");
        }
        Entry(String question,String title,String answer,List<DeepChatContext.Source> sources,
                Map<Long,DualAnalystContext.Link> links,boolean modelAnswer,String reviewWarning){
            this.reviewWarning=modelAnswer?AnalystNoteLimit.clip(reviewWarning==null?"":reviewWarning,1200):"";
            this.question=question;this.title=title;this.answer=AnalystNoteLimit.clip(answer,MAX_ANSWER);
            answerTruncated=answer!=null&&answer.length()>MAX_ANSWER;
            inputSourceCount=sources.size();
            Set<Long> visible=modelAnswer?AnalystPartEvidence.ids(this.answer,false):Collections.emptySet();
            Set<Long> cited=modelAnswer&&answerTruncated?AnalystPartEvidence.ids(answer,false):visible;
            // Preserve cited rows before filling unused slots; never invent missing rows.
            Map<Long,DeepChatContext.Source> kept=new LinkedHashMap<>();
            for(DeepChatContext.Source src:sources){
                if(kept.size()>=MAX_SOURCES)break;
                if(visible.contains(src.id))kept.putIfAbsent(src.id,src);
            }
            if(answerTruncated&&modelAnswer)for(DeepChatContext.Source src:sources){
                if(kept.size()>=MAX_SOURCES)break;
                if(cited.contains(src.id))kept.putIfAbsent(src.id,src);
            }
            for(DeepChatContext.Source src:sources){
                if(kept.size()>=MAX_SOURCES)break;
                kept.putIfAbsent(src.id,src);
            }
            int missing=0;
            for(long id:cited)if(!kept.containsKey(id))missing++;
            missingCitations=missing;
            this.sources=Collections.unmodifiableList(new ArrayList<>(kept.values()));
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
        return add(a,b,q,title,answer,sources,links,modelAnswer,"");
    }
    boolean add(String a,String b,String q,String title,String answer,List<DeepChatContext.Source> sources,
            Map<Long,DualAnalystContext.Link> links,boolean modelAnswer,String reviewWarning){
        if(!matches(a,b)||q==null||q.trim().isEmpty())return false;
        entries.add(0,new Entry(DeepChatContext.clip(q,360),title,answer,sources,links,modelAnswer,reviewWarning));
        if(entries.size()>CAPACITY)entries.remove(entries.size()-1);
        return true;
    }
    List<Entry> snapshot(String a,String b){
        return matches(a,b)?Collections.unmodifiableList(new ArrayList<>(entries)):Collections.emptyList();
    }
    void clear(){entries.clear();}
}
