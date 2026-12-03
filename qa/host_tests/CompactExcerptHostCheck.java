package org.openarchive.telegram;
import java.util.*;
public final class CompactExcerptHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    static String old(String raw,int max){if(raw.length()<=max)return raw;int end=max;if(Character.isHighSurrogate(raw.charAt(end-1)))end--;return raw.substring(0,end)+"…";}
    static void valid(String raw,String result,int max){
        check(result.length()<=max,"strict budget");
        for(int i=0;i<result.length();i++){
            char ch=result.charAt(i);
            if(Character.isHighSurrogate(ch))check(++i<result.length()&&Character.isLowSurrogate(result.charAt(i)),"surrogate pair");
            else check(!Character.isLowSurrogate(ch),"unpaired low surrogate");
        }
        String fragment=result;
        if(fragment.startsWith("…"))fragment=fragment.substring(1);
        if(fragment.endsWith("…"))fragment=fragment.substring(0,fragment.length()-1);
        check(raw.contains(fragment),"excerpt must be original text");
    }
    public static void main(String[] args){
        String raw="Наташа "+"обычный текст ".repeat(12)+"Наташа вышла замуж в 1813 году.";
        String q="Когда Наташа вышла замуж?";
        if(args.length>0){check(old(raw,140).contains("1813"),"old compact prompt loses relevant fact");return;}
        var selector=new AnalystCompactExcerpt(q);
        String result=selector.select(raw,140);
        check(result.contains("1813")&&result.contains("вышла замуж"),"late evidence");valid(raw,result,140);
        check(selector.select("Наташа вышла замуж",140).equals("Наташа вышла замуж"),"short unchanged");
        check(selector.select(null,140).isEmpty(),"null");
        String no="обычный текст ".repeat(20);
        check(selector.select(no,140).equals(no.substring(0,139)+"…"),"no anchors: prefix fallback");
        Random r=new Random(159);
        for(int i=0;i<3000;i++){
            String anchor="target"+r.nextInt(10000000);
            String body="Анна "+"😀 фон ".repeat(20+r.nextInt(10))+" Анна "+anchor+" договор подписан.";
            String excerpt=new AnalystCompactExcerpt("Анна "+anchor+" договор").select(body,140);
            check(excerpt.contains(anchor)&&excerpt.contains("договор"),"compound anchors survive");
            valid(body,excerpt,140);
        }
        System.out.println("PASS "+checks+" checks; 3000 randomized excerpts");
    }
}
