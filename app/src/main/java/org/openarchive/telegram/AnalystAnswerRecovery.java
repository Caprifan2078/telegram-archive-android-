package org.openarchive.telegram;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Structural answer checks, not a semantic verifier. Never feed bad output back to the model. */
final class AnalystAnswerRecovery {
    interface Generator { String generate(String prompt)throws Exception; }
    private static final String RETRY="\nНе повторяй список исходных реплик. Дай только краткий ответ на вопрос с исходным номером сообщения, либо: Недостаточно сведений.";
    private AnalystAnswerRecovery(){}
    static boolean repeatedSources(String answer){
        if(answer==null)return false;
        Set<String> seen=new HashSet<>(),repeated=new HashSet<>();
        boolean other=false;int citedLines=0;
        for(String row:answer.split("\\r\\n|\\r|\\n")){
            String line=row.trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
            if(line.isEmpty()||line.equals("итог:")||line.equals("ответ:")||line.equals("источники:"))continue;
            if(AnalystPartEvidence.ids(line,false).isEmpty()){other=true;continue;}
            citedLines++;
            if(!seen.add(line))repeated.add(line);
        }
        return !other&&repeated.containsAll(seen)&&(seen.size()>=2||seen.size()==1&&citedLines>=3);
    }
    static boolean abstains(String answer){
        if(answer==null)return false;
        String a=answer.trim().toLowerCase(Locale.ROOT).replaceFirst("[.!]+$","");
        return a.equals("недостаточно сведений")||a.equals("недостаточно информации")||a.equals("нет сведений")||a.equals("нет информации");
    }
    /** Detect an answer consisting only of copied prompt lines or the
     * known citation-format reminder. A short actual answer, including a
     * number or time with a citation, must remain usable. This is not a
     * factual entailment check; copied rows remain visible as sources. */
    static boolean echoOnly(String answer,String prompt){
        if(answer==null||prompt==null)return false;
        Set<String> input=new HashSet<>();
        for(String row:prompt.split("\\r\\n|\\r|\\n")){
            String line=echoKey(row);
            if(!line.isEmpty())input.add(line);
        }
        boolean copied=false;
        for(String row:answer.split("\\r\\n|\\r|\\n")){
            String line=echoKey(row);
            if(line.isEmpty())continue;
            if(input.contains(line)||line.equals("сохраняй квадратные скобки и знак # в каждом номере источника")){
                copied=true;continue;
            }
            return false;
        }
        return copied;
    }
    private static String echoKey(String line){
        return line.replaceAll("\\[#(?:[1-9][0-9]{0,17}|число)\\]","")
            .replaceAll("(?iu)^\\s*(ответ|итог|конспект|краткий ответ|источники|вопрос)\\s*:\\s*","")
            .trim().replaceAll("\\s+"," ").replaceFirst("[.!:;]+$","").trim().toLowerCase(Locale.ROOT);
    }
    static boolean usable(String answer,String prompt){
        if(answer==null||answer.trim().isEmpty()||repeatedSources(answer)||echoOnly(answer,prompt))return false;
        if(AnalystPartEvidence.ids(answer,false).isEmpty()||!AnalystPartEvidence.unknownIds(answer,prompt).isEmpty())return false;
        return AnalystPartEvidence.hasProse(answer)&&!AnalystPartEvidence.hasSanitizedMarker(answer);
    }
    static String answer(String prompt,boolean lightweight,AtomicBoolean cancel,Generator generator)throws Exception{
        if(cancel.get())throw new InterruptedException();
        String first=generator.generate(prompt);
        if(cancel.get())throw new InterruptedException();
        if(!lightweight||usable(first,prompt)||abstains(first)||AnalystPartEvidence.ids(prompt,true).isEmpty())return first;
        // Same question and sources. The failed output is never sent back as evidence.
        if(prompt.length()+RETRY.length()>1500)return first;
        String second=generator.generate(AnalystPromptTail.insert(prompt,RETRY));
        if(cancel.get())throw new InterruptedException();
        return usable(second,prompt)||abstains(second)?second:first;
    }
}
