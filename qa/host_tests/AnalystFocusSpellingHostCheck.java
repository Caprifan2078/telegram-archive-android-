package org.openarchive.telegram;
import java.util.*;

public final class AnalystFocusSpellingHostCheck {
    public static void main(String[] args) {
        int passed=0,total=0;
        String[] forms={"трехмерный","трёхмерный","трехмёрный","трёхмёрный"};
        String[] roots={"трехмерн","трёхмерн","трехмёрн","трёхмёрн"};
        for(String form:forms){
            String q=AnalystRankFocus.query(form+" объект");
            for(String root:roots){total++;if(q.contains("body:"+root+"*"))passed++;}
        }
        total++;
        if(AnalystRankFocus.query("трехмерный трёхмёрный").isEmpty())passed++;
        total++;
        if(AnalystRankFocus.query("Пье́р Карата́ев").equals(AnalystRankFocus.query("Пьер Каратаев")))passed++;
        System.out.println("Focused spelling regression: "+passed+"/"+total);
        if(passed!=total)System.exit(1);
    }
}
