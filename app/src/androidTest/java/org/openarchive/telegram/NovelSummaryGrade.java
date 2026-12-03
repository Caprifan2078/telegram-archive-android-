package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Diagnostic lexical coverage only. It cannot certify meaning, attribution or factuality. */
final class NovelSummaryGrade {
    private static final Pattern MARKER=Pattern.compile("\\[#([^\\[\\]\\r\\n]*)(\\])?");
    private static final Pattern ID=Pattern.compile("[1-9][0-9]{0,17}");
    static final class Result {
        final int covered,cited,total,invalid,exclusiveCited;
        Result(int covered,int cited,int total,int invalid,int exclusiveCited){this.covered=covered;this.cited=cited;this.total=total;this.invalid=invalid;this.exclusiveCited=exclusiveCited;}
    }
    private static String fold(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replace('ё','е').replaceAll("[\\p{Z}\\s]+"," ").trim();
    }
    static Result grade(String answer,String[][] units,long expectedId){
        String raw=answer==null?"":answer;
        int invalid=0;boolean[] covered=new boolean[units.length],cited=new boolean[units.length],exclusive=new boolean[units.length];
        for(String line:raw.split("\\r\\n|\\r|\\n")){
            Matcher marker=MARKER.matcher(line);boolean correct=false,other=line.contains("[неизвестный источник]")||line.contains("[неполная ссылка]");
            while(marker.find()){
                String value=marker.group(1);
                if(marker.group(2)==null||!ID.matcher(value).matches()||Long.parseLong(value)!=expectedId){invalid++;other=true;}
                else correct=true;
            }
            String normalized=fold(MARKER.matcher(line).replaceAll(" "));
            for(int i=0;i<units.length;i++){
                boolean hit=true;
                for(String pattern:units[i])if(!Pattern.compile(pattern).matcher(normalized).find()){hit=false;break;}
                if(hit){covered[i]=true;if(correct){cited[i]=true;if(!other)exclusive[i]=true;}}
            }
        }
        int a=0,b=0,e=0;for(int i=0;i<units.length;i++){if(covered[i])a++;if(cited[i])b++;if(exclusive[i])e++;}
        return new Result(a,b,units.length,invalid,e);
    }
    private NovelSummaryGrade(){}
}
