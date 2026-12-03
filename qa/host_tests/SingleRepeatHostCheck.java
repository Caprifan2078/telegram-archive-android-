package org.openarchive.telegram;
import java.util.Random;
import java.util.concurrent.atomic.*;
public final class SingleRepeatHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args)throws Exception{
        String line="[#1] Наташа вышла замуж в 1813 году.";
        String triple=line+"\n"+line+"\n"+line;
        check(AnalystAnswerRecovery.repeatedSources(triple),"single repeated line loop");
        check(!AnalystAnswerRecovery.repeatedSources(line+"\n"+line),"two duplicates alone not sufficient");
        check(!AnalystAnswerRecovery.repeatedSources(triple+"\n[#2] Пьер прочёл письмо."),"distinct fact preserved");
        check(!AnalystAnswerRecovery.repeatedSources(triple+"\nВажное уточнение."),"other prose preserved");
        Random r=new Random(165);
        for(int i=0;i<2000;i++){
            String fact="[#1] Встреча в "+r.nextInt(24)+" часов.";
            String p=fact+"\nВопрос: когда встреча?";
            String echo=fact+"\n"+fact+"\n"+fact;
            AtomicInteger calls=new AtomicInteger();
            String result=AnalystAnswerRecovery.answer(p,true,new AtomicBoolean(),q->{
                int n=calls.incrementAndGet();
                if(n==1)return echo;
                check(q.startsWith(p)&&!q.contains("[#ID]"),"no invented citation example");
                return fact;
            });
            check(result.equals(fact)&&calls.get()==2,"one recovery");
            check(!AnalystAnswerRecovery.repeatedSources(echo+"\n[#2] Отмена встречи."),"do not reject distinct claim");
            check(!AnalystAnswerRecovery.repeatedSources(fact),"single claim valid");
        }
        System.out.println("PASS "+checks+" checks; 2000 randomized loops");
    }
}
