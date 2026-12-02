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
    /** Preserve the latest clarification in a compact model's question budget.
     * Explicit ellipses show shortened context instead of silently dropping the follow-up. */
    static String compactQuestion(String question){
        return compactQuestion(question,180);
    }
    static String compactQuestion(String question,int budget){
        if(budget<8)throw new IllegalArgumentException("Invalid question budget");
        String q=question==null?"":question;
        if(q.length()<=budget)return q;
        // Ignore trailing whitespace before choosing the last nonempty line.
        int end=q.length();
        while(end>0&&(Character.isWhitespace(q.charAt(end-1))||Character.isSpaceChar(q.charAt(end-1))))end--;
        q=q.substring(0,end);
        if(q.length()<=budget)return q;
        int split=Math.max(q.lastIndexOf('\n'),q.lastIndexOf('\r'));
        if(split<0)return DeepChatContext.clip(q,budget-1);
        String topic=q.substring(0,split).trim(),last=q.substring(split+1).trim();
        if(last.length()>=budget-5)return DeepChatContext.clip(last,budget-1);
        int room=budget-1-last.length()-1;
        return DeepChatContext.clip(topic,Math.max(1,room))+"\n"+last;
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
