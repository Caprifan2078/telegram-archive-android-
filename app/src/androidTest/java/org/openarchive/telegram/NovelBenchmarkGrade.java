package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** QA-only grader. A citation cannot substitute for a factual answer. */
final class NovelBenchmarkGrade {
    private static final Pattern CITATION=Pattern.compile("\\[#([0-9]{1,18})\\]");
    private static final Pattern HEADER=Pattern.compile("^\\[#([0-9]{1,18})\\]\\s+");
    private NovelBenchmarkGrade(){}
    static String fold(String value){
        // Android ICU rejects Java's (?U) regex flag. Fold code points portably.
        String normalized=Normalizer.normalize(value==null?"":value,Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("(?<=[а-я])\\u0301", "");
        StringBuilder out=new StringBuilder(normalized.length());
        boolean pending=false;
        for(int i=0;i<normalized.length();){
            int cp=normalized.codePointAt(i);i+=Character.charCount(cp);
            if(Character.isWhitespace(cp)||Character.isSpaceChar(cp)||cp==0x85){
                pending=out.length()>0;
            }else{
                if(pending)out.append(' ');
                pending=false;out.appendCodePoint(cp);
            }
        }
        return out.toString();
    }
    // Only strip a standalone answer label. Never discard arbitrary prose or
    // negations to make a wrong answer match an expected fact.
    static String answerValue(String answer){
        return fold(CITATION.matcher(answer==null?"":answer).replaceAll(""))
            .replaceAll("^[\\s:;,.—–-]+|[\\s:;,.—–-]+$","").trim()
            .replaceFirst("^(?:ответ|время):\\s*","");
    }
    static boolean exactFact(String answer,String accepted){
        return Pattern.matches(accepted,answerValue(answer));
    }
    static Set<Long> citations(String answer){
        Set<Long> ids=new LinkedHashSet<>();
        Matcher m=CITATION.matcher(answer==null?"":answer);
        while(m.find())ids.add(Long.parseLong(m.group(1)));
        return ids;
    }
    static Map<Long,String> sources(String prompt){
        Map<Long,String> result=new LinkedHashMap<>();
        for(String line:(prompt==null?"":prompt).split("\\r?\\n")){
            Matcher m=HEADER.matcher(line);
            if(m.find())result.put(Long.parseLong(m.group(1)),line.substring(m.end()));
        }
        return result;
    }
    static final class Result {
        final boolean fact,retrieved,cited,known;
        final Set<Long> evidenceIds,citedIds;
        Result(boolean fact,Set<Long> evidence,Set<Long> cited,Set<Long> all){
            this.fact=fact;retrieved=!evidence.isEmpty();
            evidenceIds=evidence;citedIds=cited;this.cited=!Collections.disjoint(evidence,cited);
            known=!cited.isEmpty()&&all.containsAll(cited);
        }
        boolean pass(){return fact&&retrieved&&cited&&known;}
        String status(){return !retrieved?"RETRIEVAL_MISS":!fact?"WRONG_FACT":!known?"MISSING_OR_UNKNOWN_CITATION":!cited?"WRONG_SOURCE":"PASS";}
    }
    static Result grade(String answer,String prompt,String accepted,String evidencePattern){
        Map<Long,String> all=sources(prompt);Set<Long> evidence=new LinkedHashSet<>();
        Pattern expected=Pattern.compile(evidencePattern);
        for(Map.Entry<Long,String> e:all.entrySet())if(expected.matcher(fold(e.getValue())).find())evidence.add(e.getKey());
        return new Result(exactFact(answer,accepted),evidence,citations(answer),all.keySet());
    }
}
