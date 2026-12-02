package org.openarchive.telegram;
import java.util.*;
public final class AnalystPartEvidenceHostCheck {
    static int count;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        String a="Источники:\n[#18] Аня | Встреча в 17:45.\nВопрос: Когда встреча?";
        String b="Источники:\n[#29] Борис | Билет стоит 500 рублей.\nВопрос: Сколько стоит билет?";
        AnalystPartEvidence x=new AnalystPartEvidence();
        check(x.record(a,"17:45 [#18]"),"first independent answer");
        check(x.record(b,"500 рублей [#29]"),"second independent answer");
        check(x.sent.equals(new LinkedHashSet<>(Arrays.asList(18L,29L))),"union of sent source IDs");
        check(x.cited.equals(x.sent)&&!x.incomplete&&!x.unknown,"two correct independent references");
        AnalystPartEvidence y=new AnalystPartEvidence();
        check(y.record(a,"17:45 [#18]"),"valid first answer retained");
        check(!y.record(b,"500 рублей [#18]"),"cross-question citation rejected");
        check(y.cited.equals(Collections.singleton(18L))&&y.unknown&&y.incomplete,"no cross-question acceptance");
        check(!new AnalystPartEvidence().record(b,"500 [#29] [#999]"),"mixed known and fabricated ID rejected");
        check(!new AnalystPartEvidence().record(b,"500 рублей"),"missing citation rejected");
        check(!new AnalystPartEvidence().record("",null),"no retrieved evidence does not pass");
        check(!new AnalystPartEvidence().record("Вопрос: Что значит [#29]?","500 [#29]"),"question citation is not evidence");
        check(new AnalystPartEvidence().record(b,"500 [#29] [#29]"),"duplicate citations harmless");
        System.out.println("PASS "+count+" checks");
    }
}
