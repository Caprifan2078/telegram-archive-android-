package org.openarchive.telegram;
import java.util.Random;
public final class FinalAnswerHostCheck {
    static int checks;
    static void eq(String expected,String actual){checks++;if(!expected.equals(actual))throw new AssertionError("Expected: "+expected+"; actual: "+actual);}
    public static void main(String[] args){
        eq("Ответ [#2]",AnalystFinalAnswer.clean("<think>Источник [#1]</think>Ответ [#2]"));
        eq("",AnalystFinalAnswer.clean("<think>Незавершённый текст [#1]"));
        eq("Ответ",AnalystFinalAnswer.clean("</think>Ответ"));
        eq("Ответ [#3]",AnalystFinalAnswer.clean("Ответ [#3]"));
        eq("[#2]: встреча в 17:45. [#999]",AnalystFinalAnswer.clean("#2: встреча в 17:45. #999"));
        eq("abc#2 и [#1]",AnalystFinalAnswer.clean("abc#2 и [#1]"));
        eq("Ответ [#2]",AnalystFinalAnswer.clean("<think>#999</think>Ответ #2"));
        eq("Цитата [#51]",AnalystFinalAnswer.clean("Цитата [\\#51]"));
        eq("[#999]",AnalystFinalAnswer.clean("[\\#999]"));
        eq("[\\#word]",AnalystFinalAnswer.clean("[\\#word]"));
        eq("Ответ [#2]",AnalystFinalAnswer.clean("<think>outer<think>inner</think> [#999]</think>Ответ [#2]"));
        eq("Начало",AnalystFinalAnswer.clean("Начало<think><think>inner</think> [#999]"));
        eq("A B",AnalystFinalAnswer.clean("A <think>x</think>B"));
        eq("[# 29]",AnalystFinalAnswer.clean("[#<think>x</think>29]"));
        eq("до после",AnalystFinalAnswer.clean("до<think>x</think>после"));
        Random rng=new Random(149);
        for(int i=0;i<2000;i++){
            int depth=1+rng.nextInt(30);
            String raw="<think>hidden [#999]".repeat(depth)+"</think>".repeat(depth)+"Ответ [#2]";
            eq("Ответ [#2]",AnalystFinalAnswer.clean(raw));
            eq("",AnalystFinalAnswer.clean("<think>hidden [#999]".repeat(depth)+"</think>".repeat(depth-1)));
        }
        System.out.println("PASS "+checks+" checks");
    }
}
