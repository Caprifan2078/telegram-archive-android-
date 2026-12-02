package org.openarchive.telegram;
import java.util.*;
public final class TruncatedCitationHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        String prompt="Источники:\n[#29] Автор | факт\nВопрос: что?";
        Set<Long> allowed=Collections.singleton(29L);
        String[] cases={"факт [#29] [#999", "факт [#29] [#", "факт [#29] [#999\nследующая строка", "факт [#29] [#abc [#29]", "факт [#29] [#999 текст", "факт [#29] [#29"};
        for(String answer:cases){
            check(!new AnalystPartEvidence().record(prompt,answer),"reject: "+answer);
            check(AnalystPartEvidence.unknownIds(answer,prompt).contains(0L),"flag: "+answer);
            String cleaned=AnalystPartEvidence.sanitize(answer,allowed);
            check(!AnalystPartEvidence.invalidSyntax(cleaned),"clean: "+cleaned);
            check(AnalystPartEvidence.ids(cleaned,false).equals(allowed),"retain valid: "+cleaned);
        }
        check(AnalystPartEvidence.sanitize("факт [#29] [#999 текст",allowed).endsWith("999 текст"),"preserve trailing prose");
        check(new AnalystPartEvidence().record(prompt,"факт [#29] [обычная пометка]"),"valid with brackets");
        check(AnalystPartEvidence.sanitize("факт [#29] [#999]",allowed).equals("факт [#29] [неизвестный источник]"),"existing closed behavior");
        Random r=new Random(149);
        for(int i=0;i<1000;i++){
            String suffix="[#"+r.nextInt(1000000)+(i%2==0?"":"\nдругая строка");
            String answer="факт [#29] "+suffix;
            check(!new AnalystPartEvidence().record(prompt,answer),"random reject "+i);
            String cleaned=AnalystPartEvidence.sanitize(answer,allowed);
            check(!AnalystPartEvidence.invalidSyntax(cleaned),"random clean "+i);
            check(AnalystPartEvidence.ids(cleaned,false).equals(allowed),"random retain "+i);
        }
        System.out.println("PASS "+checks+" checks");
    }
}
