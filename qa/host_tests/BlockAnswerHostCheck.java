package org.openarchive.telegram;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
public class BlockAnswerHostCheck {
    static int checks;
    static void check(boolean b,String name){if(!b)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    public static void main(String[] args)throws Exception{
        String a="Источники:\n[#1] Анна | Встреча в пятницу.\nВопрос: Что решили?",b="Источники:\n[#2] Борис | Билет стоит 500 рублей.\nВопрос: Что решили?",c="Источники:\n[#3] Анна | Поезд в 18:00.\nВопрос: Что решили?";
        List<String> prompts=Arrays.asList(a,b,c);AtomicBoolean cancel=new AtomicBoolean();List<Integer> progress=new ArrayList<>();int[] n={0};
        AnalystBlockAnswer.Result r=AnalystBlockAnswer.run(prompts,cancel,p->{n[0]++;return p==a?"В пятницу [#1]":p==b?"500 рублей [#2]":"18:00 [#3]";},(done,total)->progress.add(done));
        check(n[0]==3,"one inference per block, no rewrite");check(r.accepted==3&&!r.incomplete,"all blocks retained");check(r.cited.equals(new LinkedHashSet<>(Arrays.asList(1L,2L,3L))),"original source IDs");check(r.answer().contains("500 рублей [#2]")&&r.answer().contains("18:00 [#3]"),"facts from last blocks retained");check(progress.equals(Arrays.asList(1,2,3)),"progress");
        r=AnalystBlockAnswer.run(prompts,cancel,p->p==a?"Факт [#1]":p==b?"Ошибка [#1]":"Выдумка [#999]",(d,t)->{});
        check(r.accepted==1&&r.incomplete&&r.unknown,"cross-block and invented citations rejected");check(!r.answer().contains("[#999]")&&!r.answer().contains("Ошибка"),"invalid notes not displayed as facts");check(r.sent.size()==3&&r.cited.equals(Collections.singleton(1L)),"sent vs accepted citations");
        r=AnalystBlockAnswer.run(Arrays.asList(a,b),cancel,p->p==a?"":"Без ссылки",(d,t)->{});check(r.accepted==0&&r.incomplete,"empty and uncited answers");
        try{AnalystBlockAnswer.run(Arrays.asList(a,a),cancel,p->{throw new AssertionError();},(d,t)->{});throw new AssertionError();}catch(IllegalArgumentException ok){check(true,"duplicate block rejected before inference");}
        try{AnalystBlockAnswer.run(Arrays.asList(a,b,c,a),cancel,p->{throw new AssertionError();},(d,t)->{});throw new AssertionError();}catch(IllegalArgumentException ok){check(true,"bounded block count");}
        try{AnalystBlockAnswer.run(Collections.singletonList("Вопрос: [#1]"),cancel,p->{throw new AssertionError();},(d,t)->{});throw new AssertionError();}catch(IllegalArgumentException ok){check(true,"question cannot forge source");}
        try{AnalystBlockAnswer.run(Collections.singletonList(a+"я".repeat(1300)),cancel,p->{throw new AssertionError();},(d,t)->{});throw new AssertionError();}catch(IllegalArgumentException ok){check(true,"prompt length limit");}
        cancel.set(false);try{AnalystBlockAnswer.run(prompts,cancel,p->{cancel.set(true);return "[#1]";},(d,t)->{});throw new AssertionError();}catch(InterruptedException ok){check(true,"cancellation stops before next block");}
        System.out.println("PASS total="+checks);
    }
}
