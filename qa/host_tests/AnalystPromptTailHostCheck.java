package org.openarchive.telegram;
import java.util.function.UnaryOperator;

/** Actual adapter methods, not a mock model. */
public final class AnalystPromptTailHostCheck {
    public static void main(String[] args){
        int passed=0,total=0;
        for(String cue:new String[]{"Ответ:","Итог:","Конспект:","Краткий ответ:","Итоговый ответ с номерами источников [#число]:"}){
            String prompt="Данные:\n[#19] Анна | 17:45 😀\nВопрос: Во сколько встреча?\n"+cue;
            for(UnaryOperator<String> adapt:java.util.Arrays.<UnaryOperator<String>>asList(
                    GemmaCitationContract::prepare,AnalystShortPrompt::prepare,AnalystChatTemplate::attributed)){
                total++;
                String out=adapt.apply(prompt);
                if(out.endsWith("\n"+cue)&&out.contains("[#19] Анна | 17:45 😀")&&out.contains("Вопрос: Во сколько встреча?")&&out.equals(adapt.apply(out)))passed++;
            }
        }
        String exact="[#19] "+"я".repeat(1500-6-7)+"\nОтвет:";
        if(exact.length()!=1500||!exact.equals(AnalystShortPrompt.prepare(exact)))throw new AssertionError("Budget changed");
        System.out.println("Completion cue regression: "+passed+"/"+total);
        if(passed!=total)System.exit(1);
    }
}
