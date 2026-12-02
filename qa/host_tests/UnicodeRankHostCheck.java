package org.openarchive.telegram;
import java.text.Normalizer;
import java.util.*;
public final class UnicodeRankHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        if(args.length>0){System.out.println(AnalystRanker.query(args[0]));return;}
        check(AnalystRanker.query("Кто такой Андрей?").equals(AnalystRanker.query("Кто такои\u0306 Андреи\u0306?")),"canonical Cyrillic question");
        check(AnalystRanker.query("ёлка").equals(AnalystRanker.query("е\u0308лка")),"decomposed yo");
        check(AnalystRanker.query("ｌａｐｔｏｐ").equals("body:ｌａｐｔｏｐ"),"keep raw compatibility spelling");
        check(AnalystRanker.query("foo \" OR *").equals("body:foo"),"normalization cannot inject FTS syntax");
        String[] words={"Андрей","Сергей","Наташей","ёлка","ёжик","семьёй","майский","кофейный","café","Ångström","cœur","Москва","ноутбук"};
        Random rng=new Random(153);
        for(int i=0;i<5000;i++){
            String q=words[rng.nextInt(words.length)]+" "+words[rng.nextInt(words.length)]+" "+rng.nextInt(3000);
            check(AnalystRanker.query(q).equals(AnalystRanker.query(Normalizer.normalize(q,Normalizer.Form.NFD))),"canonical equivalent "+i);
            check(AnalystRanker.terms(q).size()<=AnalystRanker.MAX_TERMS,"bounded terms");
        }
        System.out.println("PASS "+checks+" checks");
    }
}
