package org.openarchive.telegram;
import java.util.*;
public final class FollowupRankHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        String topic="Анна Борис Виктор Галина Дмитрий Елена Жанна Константин";
        List<String> terms=AnalystRanker.terms(topic+"\nКогда состоялась встреча в библиотеке 17?");
        check(terms.containsAll(List.of("встреча","библиотеке","17")),"latest clarification must survive budget: "+terms);
        check(terms.contains("анна")&&terms.size()<=7,"topic retained and bounded");
        check(AnalystRanker.terms(topic).equals(List.of("анна","борис","виктор","галина","дмитрий","елена","жанна")),"single-line unchanged");
        check(AnalystRanker.terms(topic+"\n\u00a0\n").equals(AnalystRanker.terms(topic)),"blank suffix ignored");
        check(AnalystRanker.terms("Кто такой Раскольников?").equals(List.of("раскольников")),"existing filler handling");
        check(AnalystRanker.terms("Кто\nГде").isEmpty(),"no invented words");
        Random r=new Random(156);
        for(int i=0;i<5000;i++){
            String anchor="target"+r.nextInt(10000000);
            List<String> words=AnalystRanker.terms(topic+"\r\n"+anchor+" встреча １７\n\u00a0");
            check(words.containsAll(List.of(anchor,"встреча","17")),"latest anchors");
            check(words.contains("анна"),"topic remains");
            check(words.size()<=7&&new HashSet<>(words).size()==words.size(),"unique bounded");
            check(AnalystRanker.query(topic+"\n"+anchor).contains("body:"+anchor),"FTS anchor");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized follow-ups");
    }
}
