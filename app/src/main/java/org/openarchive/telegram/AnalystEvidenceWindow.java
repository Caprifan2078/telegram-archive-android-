package org.openarchive.telegram;

import java.util.*;
import java.util.regex.*;

/** Select an original, contiguous evidence window without adding facts. */
final class AnalystEvidenceWindow {
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{N}]+");
    private AnalystEvidenceWindow(){}
    private static String fold(String s){return s.toLowerCase(Locale.ROOT).replace('ё','е');}
    private static final class Hit {
        final int start,end,term;
        Hit(int a,int b,int t){start=a;end=b;term=t;}
    }
    static String select(String raw,Collection<String> anchors,int limit){
        if(raw==null||limit<1)return "";
        if(raw.length()<=limit)return raw;
        if(limit<16)return prefix(raw,limit);
        List<String> terms=new ArrayList<>();
        for(String anchor:anchors){
            if(anchor==null||anchor.length()<3||terms.size()>=7)continue;
            String term=fold(anchor);if(!terms.contains(term))terms.add(term);
        }
        if(terms.isEmpty())return prefix(raw,limit);
        List<Hit> hits=new ArrayList<>();Matcher m=WORD.matcher(raw);
        while(m.find()&&hits.size()<256){
            String token=fold(m.group());
            for(int t=0;t<terms.size();t++){
                String term=terms.get(t);
                if(token.equals(term)||term.length()>=4&&token.startsWith(term))hits.add(new Hit(m.start(),m.end(),t));
            }
        }
        if(hits.isEmpty())return prefix(raw,limit);
        int room=limit-2,bestStart=0,bestEnd=Math.min(room,raw.length()),best=-1;
        Set<Integer> starts=new LinkedHashSet<>();starts.add(0);starts.add(Math.max(0,raw.length()-room));
        for(Hit h:hits)for(int margin:new int[]{16,room/3,room/2,room*2/3})
            starts.add(Math.max(0,Math.min(raw.length()-room,h.start-margin)));
        for(int start:starts){
            int a=start,b=Math.min(raw.length(),start+room);
            while(a<b&&a>0&&Character.isLetterOrDigit(raw.charAt(a-1))&&Character.isLetterOrDigit(raw.charAt(a)))a++;
            while(b>a&&b<raw.length()&&Character.isLetterOrDigit(raw.charAt(b-1))&&Character.isLetterOrDigit(raw.charAt(b)))b--;
            if(a<b&&Character.isLowSurrogate(raw.charAt(a)))a++;
            if(b>a&&Character.isHighSurrogate(raw.charAt(b-1)))b--;
            int mask=0,interior=0;
            for(Hit h:hits)if(h.start>=a&&h.end<=b){
                mask|=1<<h.term;
                if((a==0||h.start-a>=12)&&(b==raw.length()||b-h.end>=12))interior|=1<<h.term;
            }
            // Prefer diverse anchors safely inside a window, not a cut-off keyword.
            int score=100*Integer.bitCount(interior)+40*Integer.bitCount(mask)+(b-a)/16;
            if(score>best){best=score;bestStart=a;bestEnd=b;}
        }
        return (bestStart>0?"…":"")+raw.substring(bestStart,bestEnd)+(bestEnd<raw.length()?"…":"");
    }
    private static String prefix(String s,int limit){
        if(s.length()<=limit)return s;
        int end=limit-1;if(end>0&&Character.isHighSurrogate(s.charAt(end-1)))end--;
        return s.substring(0,end)+"…";
    }
}
