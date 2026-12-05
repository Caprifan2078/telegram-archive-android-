package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Select an original, contiguous excerpt with more distinct query anchors.
 * Intended for already bounded source snippets, not scanning entire archives. */
final class AnalystCompactExcerpt {
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");
    private final List<String> roots=new ArrayList<>();
    private final List<Boolean> prefixes=new ArrayList<>();
    AnalystCompactExcerpt(String question){
        for(String word:AnalystRanker.terms(question)){
            String root=fold(AnalystRanker.root(word));
            if(!roots.contains(root)){
                roots.add(root);prefixes.add(root.length()>=4&&root.matches("[а-я]+"));
            }
        }
    }
    private static String fold(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("(?<=[а-я])\\u0301", "");}
    private static final class Hit {
        final int start,end,mask;
        Hit(int start,int end,int mask){this.start=start;this.end=end;this.mask=mask;}
    }
    private static int start(String raw,int at){return at>0&&at<raw.length()&&Character.isLowSurrogate(raw.charAt(at))?at-1:at;}
    private static int end(String raw,int from,int budget){
        int to=Math.min(raw.length(),from+budget-(from>0?1:0));
        if(to<raw.length())to--;
        return Math.max(from,start(raw,to));
    }
    private static int score(List<Hit> hits,int from,int to){
        int mask=0;
        for(Hit h:hits)if(h.start>=from&&h.end<=to)mask|=h.mask;
        return Integer.bitCount(mask);
    }
    String select(String raw,int budget){
        if(budget<8)throw new IllegalArgumentException("Invalid excerpt budget");
        if(raw==null)return "";
        if(raw.length()<=budget)return raw;
        List<Hit> hits=new ArrayList<>();
        Matcher words=WORD.matcher(raw);
        while(!roots.isEmpty()&&words.find()){
            String token=fold(words.group());int mask=0;
            for(int i=0;i<roots.size();i++)if(prefixes.get(i)?token.startsWith(roots.get(i)):token.equals(roots.get(i)))mask|=1<<i;
            if(mask!=0)hits.add(new Hit(words.start(),words.end(),mask));
        }
        int best=0,bestScore=score(hits,0,end(raw,0,budget));
        for(Hit h:hits){
            for(int padding:new int[]{24,0}){
                int from=start(raw,Math.max(0,h.start-padding));
                int points=score(hits,from,end(raw,from,budget));
                if(points>bestScore){best=from;bestScore=points;}
            }
        }
        int to=end(raw,best,budget);
        return (best>0?"…":"")+raw.substring(best,to)+(to<raw.length()?"…":"");
    }
}
