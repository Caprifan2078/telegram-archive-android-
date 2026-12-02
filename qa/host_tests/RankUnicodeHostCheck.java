package org.openarchive.telegram;
import java.util.*;
import java.text.Normalizer;
public final class RankUnicodeHostCheck {
    static int checks;
    static void eq(Object expected,Object actual){checks++;if(!expected.equals(actual))throw new AssertionError("Expected "+expected+", actual "+actual);}
    public static void main(String[] args){
        if(args.length>0){System.out.println(AnalystRanker.query(args[0]));return;}
        eq(AnalystRanker.query("Где кафе 17?"),AnalystRanker.query("Где кафе １７?"));
        eq(AnalystRanker.query("Кафе йод"),AnalystRanker.query("Кафе и\u0306од"));
        eq(AnalystRanker.query("Café"),AnalystRanker.query("Cafe\u0301"));
        eq(AnalystRanker.query("laptop"),AnalystRanker.query("ＬＡＰＴＯＰ"));
        eq("body:foo",AnalystRanker.query("foo ＯＲ ＂ ) *"));
        Random r=new Random(154);
        for(int i=0;i<3000;i++){
            String raw="Café йод  "+r.nextInt(100000)+" laptop";
            StringBuilder wide=new StringBuilder();
            for(char ch:raw.toCharArray())wide.append(ch>=33&&ch<=126?(char)(ch+0xfee0):ch);
            String nfd=Normalizer.normalize(wide,Normalizer.Form.NFD);
            eq(AnalystRanker.query(raw),AnalystRanker.query(nfd));
            eq(AnalystRanker.terms(raw),AnalystRanker.terms(nfd));
        }
        System.out.println("PASS "+checks+" checks; 3000 randomized queries");
    }
}
