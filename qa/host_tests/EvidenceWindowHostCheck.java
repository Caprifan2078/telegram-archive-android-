package org.openarchive.telegram;
import java.util.*;
public final class EvidenceWindowHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        String novel="— Как не скучно, соколик. Меня Платоном звать; Каратаевы прозвище, — прибавил он, видимо, с тем, чтобы облегчить Пьеру обращение к нему. — Соколиком на службе прозвали. Как не скучать, соколик! Москва, она городам мать. Как не скучать на это смотреть. Да червь капусту гложе, а сам прежде того пропадае: так-то старички…";
        List<String> terms=Arrays.asList("город","каратаев","назвал","мать");
        check(!novel.substring(0,140).contains("Москва"),"reproduce old missing Moscow");
        String result=AnalystEvidenceWindow.select(novel,terms,140);
        System.out.println("WINDOW "+result);
        check(result.contains("Москва, она городам мать"),"recover actual source #9073");
        check(result.length()<=140,"same compact budget");
        check(novel.contains(result.replaceFirst("^…","").replaceFirst("…$","")),"verbatim contiguous text");
        check(result.startsWith("…"),"explicit omitted prefix");
        check(AnalystEvidenceWindow.select("Привет",terms,140).equals("Привет"),"short text unchanged");
        check(AnalystEvidenceWindow.select(null,terms,140).isEmpty(),"null");
        String repeated="ноутбук "+"пусто ".repeat(35)+"ноутбук стоит 54000 рублей "+"пусто ".repeat(30);
        check(AnalystEvidenceWindow.select(repeated,Arrays.asList("ноутбук","стоит","рубл"),140).contains("54000"),"later multi-anchor passage");
        String unrelated="я".repeat(400);
        check(AnalystEvidenceWindow.select(unrelated,terms,140).equals(unrelated.substring(0,139)+"…"),"unmatched text fallback");
        String emoji="😀".repeat(100)+" ноутбук стоит 54000";
        String selected=AnalystEvidenceWindow.select(emoji,Arrays.asList("ноутбук","стоит"),70);
        check(selected.contains("54000"),"emoji surrounding source");
        for(int i=0;i<selected.length();i++)if(Character.isSurrogate(selected.charAt(i))){check(Character.isHighSurrogate(selected.charAt(i))&&i+1<selected.length()&&Character.isLowSurrogate(selected.charAt(i+1)),"valid surrogate pair");i++;}
        check(AnalystEvidenceWindow.select(novel,terms,140).equals(result),"deterministic");
        System.out.println("PASS total="+checks);
    }
}
