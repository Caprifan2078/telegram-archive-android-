package org.openarchive.telegram;
import java.util.*;
public final class EscapedCitationHostCheck {
    private static int checks;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
    public static void main(String[] args){
        Set<Long> allowed=Collections.singleton(7L);
        String prompt="[#7] source";
        String[] invalid={"[\\#9999999999999999999]","[\\#999","[\\#0]","[\\#0007]","[\\#-7]","[\\#+7]","[\\#7 text]"};
        for(String marker:invalid){
            String result=AnalystFinalAnswer.clean("[#7] valid "+marker);
            check(!AnalystPartEvidence.unknownIds(result,prompt).isEmpty(),"escaped malformed marker bypass: "+result);
            check(!new AnalystPartEvidence().record(prompt,result),"record rejects malformed escaped marker");
            check(AnalystPartEvidence.ids(AnalystPartEvidence.sanitize(result,allowed),false).equals(allowed),"no invented id");
        }
        check(AnalystFinalAnswer.clean("[\\#7]").equals("[#7]"),"valid escaped marker");
        check(AnalystFinalAnswer.clean("[\\#word]").equals("[\\#word]"),"literal escaped hashtag preserved");
        Random rng=new Random(152);
        for(int i=0;i<5000;i++){
            StringBuilder id=new StringBuilder("9");
            for(int j=0;j<18+rng.nextInt(20);j++)id.append(rng.nextInt(10));
            String result=AnalystFinalAnswer.clean("[#7] факт [\\#"+id+(i%2==0?"]":""));
            check(!AnalystPartEvidence.unknownIds(result,prompt).isEmpty(),"reject overflow and incomplete marker");
            check(!new AnalystPartEvidence().record(prompt,result),"record rejects random invalid marker");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized scenarios");
    }
}
