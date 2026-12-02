package org.openarchive.telegram;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.*;

/** Bounded map-only summaries: no second model rewrites or invented cross-block citations. */
final class AnalystBlockAnswer {
    static final int MAX_BLOCKS=3, SOURCES_PER_BLOCK=4;
    interface Generator {String generate(String prompt)throws Exception;}
    interface Progress {void update(int completed,int total);}
    private static final Pattern HEADER=Pattern.compile("(?m)^\\[#([0-9]{1,18})\\] ");
    private static final Pattern REF=Pattern.compile("\\[#([0-9]{1,18})\\]");
    static Set<Long> ids(String text,boolean headers){
        Set<Long> ids=new LinkedHashSet<>();Matcher m=(headers?HEADER:REF).matcher(text==null?"":text);
        while(m.find())ids.add(Long.parseLong(m.group(1)));return ids;
    }
    static final class Result {
        final Set<Long> sent=new LinkedHashSet<>(),cited=new LinkedHashSet<>();
        final List<String> notes=new ArrayList<>();int accepted;boolean unknown,incomplete;
        String answer(){return String.join("\n\n",notes);}
    }
    static Result run(List<String> prompts,AtomicBoolean cancel,Generator generator,Progress progress)throws Exception{
        if(prompts==null||prompts.isEmpty()||prompts.size()>MAX_BLOCKS)throw new IllegalArgumentException("Invalid block plan");
        Set<Long> all=new LinkedHashSet<>();
        for(String prompt:prompts){Set<Long> refs=ids(prompt,true);if(prompt==null||prompt.length()>1300||refs.isEmpty()||refs.size()>SOURCES_PER_BLOCK||!Collections.disjoint(all,refs))throw new IllegalArgumentException("Invalid or repeated block evidence");all.addAll(refs);}
        Result r=new Result();
        for(int i=0;i<prompts.size();i++){
            if(cancel.get())throw new InterruptedException("Cancelled");
            String prompt=prompts.get(i);Set<Long> allowed=ids(prompt,true);r.sent.addAll(allowed);
            String answer=generator.generate(prompt);if(cancel.get())throw new InterruptedException("Cancelled");
            Set<Long> actual=ids(answer,false);boolean known=allowed.containsAll(actual);
            boolean ok=answer!=null&&!answer.trim().isEmpty()&&answer.length()<=1800&&!actual.isEmpty()&&known;
            r.unknown|=!known;r.incomplete|=!ok;
            if(ok){r.accepted++;r.cited.addAll(actual);}
            r.notes.add("Блок "+(i+1)+"/"+prompts.size()+"\n"+(ok?answer.trim():"Нет ответа с допустимой ссылкой на источник этого блока."));
            progress.update(i+1,prompts.size());
        }
        return r;
    }
    private AnalystBlockAnswer(){}
}
