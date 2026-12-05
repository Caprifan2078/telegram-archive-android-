package org.openarchive.telegram;

import java.util.*;
import java.util.regex.*;

/** Each independent question owns its own evidence. Do not validate against a
 * union of other questions' prompts, or count IDs copied from the question. */
final class AnalystPartEvidence {
    private static final Pattern HEADER=Pattern.compile("(?m)^\\[#([1-9][0-9]{0,17})\\] ");
    private static final Pattern CITE=Pattern.compile("\\[#([1-9][0-9]{0,17})\\]");
    private static final Pattern MARKER=Pattern.compile("\\[#([^\\[\\]\\r\\n]*)(\\])?");
    private static final Pattern VALID=Pattern.compile("[1-9][0-9]{0,17}");
    final Set<Long> sent=new LinkedHashSet<>(),cited=new LinkedHashSet<>();
    boolean incomplete=false,unknown=false;
    static Set<Long> ids(String text,boolean headers){
        Set<Long> result=new LinkedHashSet<>();
        Matcher m=(headers?HEADER:CITE).matcher(text==null?"":text);
        while(m.find())result.add(Long.parseLong(m.group(1)));
        return result;
    }
    static boolean hasSanitizedMarker(String text){
        return text!=null&&(text.contains("[неизвестный источник]")||text.contains("[неполная ссылка]"));
    }
    static boolean hasProse(String text){
        if(text==null)return false;
        String prose=CITE.matcher(text).replaceAll("").replace("[неизвестный источник]","").replace("[неполная ссылка]","");
        return prose.codePoints().anyMatch(Character::isLetterOrDigit);
    }
    static boolean invalidSyntax(String text){
        Matcher m=MARKER.matcher(text==null?"":text);
        while(m.find())if(m.group(2)==null||!VALID.matcher(m.group(1)).matches())return true;
        return false;
    }
    static List<Long> unknownIds(String answer,String prompt){
        Set<Long> bad=ids(answer,false);
        bad.removeAll(ids(prompt,true));
        // Zero cannot be an original positive message ID. It flags malformed markers.
        if(invalidSyntax(answer))bad.add(0L);
        return new ArrayList<>(bad);
    }
    static String sanitize(String answer,Set<Long> allowed){
        Matcher m=MARKER.matcher(answer==null?"":answer);
        StringBuffer clean=new StringBuffer();
        while(m.find()){
            String raw=m.group(1);
            boolean closed=m.group(2)!=null;
            boolean ok=closed&&VALID.matcher(raw).matches()&&allowed.contains(Long.parseLong(raw));
            // Preserve prose after an unfinished marker, but never leave an active citation.
            String replacement=ok?m.group():closed?"[неизвестный источник]":"[неполная ссылка] "+raw;
            m.appendReplacement(clean,Matcher.quoteReplacement(replacement));
        }
        m.appendTail(clean);
        return clean.toString();
    }
    boolean record(String prompt,String answer){
        Set<Long> allowed=ids(prompt,true),actual=ids(answer,false);
        sent.addAll(allowed);
        boolean invalid=invalidSyntax(answer)||hasSanitizedMarker(answer)||!allowed.containsAll(actual);
        unknown|=invalid;
        boolean ok=!invalid&&AnalystAnswerRecovery.usable(answer,prompt);
        if(ok)cited.addAll(actual);
        incomplete|=!ok;
        return ok;
    }
}
