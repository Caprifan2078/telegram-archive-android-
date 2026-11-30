package org.openarchive.telegram;

import java.util.Objects;

/** Explicit continuation of a user question, never of generated claims.
 * Kept only in the current Activity's result controls; no disk or network. */
final class AnalystFollowup {
    static final int MAX_CHARS=360;
    final String archive,compare,previous;
    AnalystFollowup(String archive,String compare,String previous){
        this.archive=archive;this.compare=compare;this.previous=previous==null?"":previous.trim();
    }
    boolean matches(String a,String b){
        return archive!=null&&Objects.equals(archive,a)&&Objects.equals(compare,b);
    }
    String compose(String a,String b,String topic,String clarification){
        if(!matches(a,b))throw new IllegalArgumentException("Переписка изменилась");
        String t=topic==null?"":topic.trim(),q=clarification==null?"":clarification.trim();
        if(t.isEmpty()||q.isEmpty())throw new IllegalArgumentException("Укажи тему и уточнение");
        // Preserve user-written text; never silently truncate a question or append an AI answer.
        String combined=t+"\n"+q;
        if(combined.length()>MAX_CHARS)throw new IllegalArgumentException("Тема и уточнение вместе: максимум 360 символов");
        return combined;
    }
}
