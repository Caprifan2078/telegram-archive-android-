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
        for(String wrong:new String[]{"99999999999999999999999999999","0","029","-1","abc","","１２","999"}){
            String response="500 [#29] [#"+wrong+"]";
            check(!new AnalystPartEvidence().record(b,response),"reject malformed or unknown "+wrong);
            check(!AnalystPartEvidence.unknownIds(response,b).isEmpty(),"flag malformed or unknown "+wrong);
            check(AnalystPartEvidence.sanitize(response,Collections.singleton(29L)).equals("500 [#29] [неизвестный источник]"),"sanitize "+wrong);
        }
        for(String response:new String[]{"[#29]","[#29] [#29]","— [#29] !","[#29] [неизвестный источник]","500 [#29] [неизвестный источник]","500 [#29] [неполная ссылка]"}){
            AnalystPartEvidence empty=new AnalystPartEvidence();
            check(!empty.record(b,response),"reject marker-only or sanitized response: "+response);
            check(empty.cited.isEmpty()&&empty.incomplete,"no confirmed evidence for unusable answer");
        }
        check(new AnalystPartEvidence().record(b,"500 [#29]"),"numeric answer remains valid");
        Random rng=new Random(148);
        for(int i=0;i<1000;i++){
            StringBuilder fake=new StringBuilder("9");
            for(int k=0;k<18+rng.nextInt(100);k++)fake.append(rng.nextInt(10));
            String response="ok [#29] [#"+fake+"]";
            if(new AnalystPartEvidence().record(b,response)||!AnalystPartEvidence.sanitize(response,Collections.singleton(29L)).equals("ok [#29] [неизвестный источник]"))
                throw new AssertionError("oversized marker "+i);
        }
        check(true,"1000 oversized citation cases");
        System.out.println("PASS "+count+" checks");
    }
}
