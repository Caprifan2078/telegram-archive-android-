package org.openarchive.telegram;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.*;

public final class AnalystAnswerEchoHostCheck {
    public static void main(String[] args)throws Exception{
        String prompt="Источники:\n[#1] Анна | Встреча в 17:45.\nВопрос: Во сколько встреча?\nИтог:";
        String[] bad={"Ответ: Сохраняй квадратные скобки и знак # в каждом номере источника [#1].",
            "[#1] Анна | Встреча в 17:45.",
            "Вопрос: Во сколько встреча? [#1]",
            "Источники:\n[#1] Анна | Встреча в 17:45.\nИтог:"};
        int passed=0,total=0;
        for(String answer:bad){
            total++;if(!AnalystAnswerRecovery.usable(answer,prompt))passed++;
            AnalystPartEvidence part=new AnalystPartEvidence();
            total++;if(!part.record(prompt,answer)&&part.cited.isEmpty()&&part.incomplete)passed++;
        }
        for(String good:new String[]{"17:45 [#1]","Встреча в 17:45 [#1]","Анна [#1]"}){
            total++;if(AnalystAnswerRecovery.usable(good,prompt))passed++;
        }
        List<String> calls=new ArrayList<>();
        String answer=AnalystAnswerRecovery.answer(prompt,true,new AtomicBoolean(),p->{
            calls.add(p);return calls.size()==1?bad[0]:"17:45 [#1]";
        });
        total++;if(calls.size()==2&&calls.get(1).endsWith("\nИтог:")&&calls.get(1).contains("[#1] Анна | Встреча в 17:45.")&&answer.equals("17:45 [#1]"))passed++;
        AnalystPartEvidence parts=new AnalystPartEvidence();
        parts.record(prompt,bad[0]);
        parts.record("Источники:\n[#2] Борис | Отмена.\nИтог:","Борис отменил встречу [#2]");
        total++;if(parts.cited.equals(java.util.Collections.singleton(2L))&&parts.incomplete)passed++;
        System.out.println("Echo gate regression: "+passed+"/"+total);
        if(passed!=total)System.exit(1);
    }
}
