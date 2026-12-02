package org.openarchive.telegram;

import java.util.*;
import java.util.regex.*;

/** Each independent question owns its own evidence. Do not validate against a
 * union of other questions' prompts, or count IDs copied from the question. */
final class AnalystPartEvidence {
    private static final Pattern HEADER=Pattern.compile("(?m)^\\[#([0-9]{1,18})\\] ");
    private static final Pattern CITE=Pattern.compile("\\[#([0-9]{1,18})\\]");
    final Set<Long> sent=new LinkedHashSet<>(),cited=new LinkedHashSet<>();
    boolean incomplete=false,unknown=false;
    static Set<Long> ids(String text,boolean headers){
        Set<Long> result=new LinkedHashSet<>();
        Matcher m=(headers?HEADER:CITE).matcher(text==null?"":text);
        while(m.find())result.add(Long.parseLong(m.group(1)));
        return result;
    }
    boolean record(String prompt,String answer){
        Set<Long> allowed=ids(prompt,true),actual=ids(answer,false);
        sent.addAll(allowed);
        boolean invalid=!allowed.containsAll(actual);
        unknown|=invalid;
        boolean ok=answer!=null&&!answer.trim().isEmpty()&&!actual.isEmpty()&&!invalid;
        if(ok)cited.addAll(actual);
        incomplete|=!ok;
        return ok;
    }
}
