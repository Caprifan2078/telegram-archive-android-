package org.openarchive.telegram;
import java.util.*;
import java.util.function.Predicate;

public final class QuerySlicesHostCheck {
    private static int checks;
    private static final Predicate<String> USEFUL=s->s.length()>=3&&s.length()<=40&&!Set.of("когда","кто","где").contains(s);
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    // Exact ordering of the previous long-question fallback (same token limit and split).
    static List<String> old(String q){
        Set<String> words=new LinkedHashSet<>();
        for(String word:q.split("[^\\p{L}\\p{N}]+")){
            String normalized=word.toLowerCase(Locale.ROOT).trim();
            if(!USEFUL.test(normalized))continue;
            words.add(word);if(words.size()>=14)break;
        }
        return new ArrayList<>(words);
    }
    public static void main(String[] args){
        String topic="Анна Борис Виктор Галина Дмитрий Елена Жанна Константин Леонид Марина Николай Олег Павел Роман Сергей";
        String latest="Когда встреча в библиотеке?";
        if(args.length>0){check(old(topic+"\n"+latest).contains("библиотеке"),"old fallback loses latest anchor");return;}
        List<String> q=AnalystQuerySlices.candidates(topic+"\n"+latest,USEFUL);
        check(q.get(0).equals(latest),"full latest question first");
        check(q.contains("библиотеке")&&q.contains("встреча"),"independent latest anchors");
        check(q.contains("Анна")&&q.size()<=14,"topic retained and bounded");
        check(AnalystQuerySlices.candidates("Анна АННА анна Борис",USEFUL).equals(List.of("Анна","Борис")),"case dedup and name case");
        check(AnalystQuerySlices.candidates(topic+"\n\u00a0\n",USEFUL).equals(AnalystQuerySlices.candidates(topic,USEFUL)),"trailing blank lines");
        check(AnalystQuerySlices.candidates("Кто\nГде",USEFUL).isEmpty(),"no filler candidates");
        check(AnalystQuerySlices.candidates(null,USEFUL).isEmpty(),"null");
        Random r=new Random(157);
        for(int i=0;i<5000;i++){
            String anchor="target"+r.nextInt(10000000);
            String tail="Когда "+anchor+" встреча?";
            List<String> rows=AnalystQuerySlices.candidates(topic+"\r\n"+tail+"\n\u00a0",USEFUL);
            check(rows.get(0).equals(tail),"latest complete");
            check(rows.contains(anchor),"latest anchor");
            check(rows.contains("Анна"),"previous topic");
            check(rows.size()<=14,"cap");
            check(new HashSet<>(rows).size()==rows.size(),"unique candidates");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized queries");
    }
}
