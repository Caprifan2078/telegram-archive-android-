package org.openarchive.telegram;
import java.util.concurrent.atomic.*;
public final class AnswerRecoveryHostCheck {
    static int checks;
    static void check(boolean yes){checks++;if(!yes)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        String p="Источники:\n[#1] Анна | Встреча в 17:45\n[#2] Борис | Хорошо\nВопрос: Во сколько встреча?";
        String echo="[#1] Анна | Встреча в 17:45\n[#2] Борис | Хорошо\nИтог:\n[#1] Анна | Встреча в 17:45\n[#2] Борис | Хорошо";
        if(args.length>0){check(AnalystPartEvidence.ids(echo,false).isEmpty()||!AnalystPartEvidence.unknownIds(echo,p).isEmpty());return;}
        check(AnalystAnswerRecovery.repeatedSources(echo));check(!AnalystAnswerRecovery.usable(echo,p));
        check(AnalystAnswerRecovery.usable("В 17:45 [#1].",p));check(!AnalystAnswerRecovery.usable("[#1]",p));
        check(!AnalystAnswerRecovery.usable("В 17:45 [#999]",p));check(AnalystAnswerRecovery.abstains("Недостаточно сведений."));
        check(!AnalystAnswerRecovery.repeatedSources("[#1] Встреча\n[#1] Встреча\n[#2] Хорошо"));
        check(!AnalystAnswerRecovery.repeatedSources(echo+"\nВстреча в 17:45."));
        for(int i=0;i<2000;i++){
            AtomicInteger calls=new AtomicInteger();AtomicBoolean cancel=new AtomicBoolean();
            String result=AnalystAnswerRecovery.answer(p,true,cancel,q->{int n=calls.incrementAndGet();check(n==1?q.equals(p):q.startsWith(p)&&!q.contains("Итог:")&&q.length()<=1500);return n==1?echo:"17:45 [#1]";});
            check(result.equals("17:45 [#1]")&&calls.get()==2);
            calls.set(0);result=AnalystAnswerRecovery.answer(p,true,cancel,q->{calls.incrementAndGet();return "17:45 [#1]";});check(result.equals("17:45 [#1]")&&calls.get()==1);
            calls.set(0);result=AnalystAnswerRecovery.answer(p,true,cancel,q->{calls.incrementAndGet();return "Недостаточно сведений.";});check(calls.get()==1&&AnalystAnswerRecovery.abstains(result));
            calls.set(0);result=AnalystAnswerRecovery.answer(p,false,cancel,q->{calls.incrementAndGet();return echo;});check(calls.get()==1&&result.equals(echo));
            calls.set(0);result=AnalystAnswerRecovery.answer(p,true,cancel,q->{calls.incrementAndGet();return echo;});check(calls.get()==2&&result.equals(echo));
            calls.set(0);try{AnalystAnswerRecovery.answer(p,true,cancel,q->{calls.incrementAndGet();cancel.set(true);return echo;});throw new AssertionError("cancel ignored");}catch(InterruptedException expected){check(calls.get()==1);}
        }
        System.out.println("PASS "+checks+" recovery checks; 2000 scenarios");
    }
}
