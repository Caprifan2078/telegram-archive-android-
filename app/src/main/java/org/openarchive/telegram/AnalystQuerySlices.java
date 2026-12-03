package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded fallback queries for an explicit topic followed by a clarification. */
final class AnalystQuerySlices {
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{N}]+");
    private static final int MAX_WORDS=14, LATEST_WORDS=7;
    private AnalystQuerySlices(){}
    static List<String> candidates(String question,Predicate<String> useful){
        LinkedHashMap<String,String> words=new LinkedHashMap<>();
        List<String> result=new ArrayList<>();
        if(question==null)return result;
        int end=question.length();
        while(end>0&&space(question.charAt(end-1)))end--;
        int split=Math.max(question.lastIndexOf('\n',end-1),question.lastIndexOf('\r',end-1));
        if(split>=0){
            String latest=question.substring(split+1,end);
            collect(latest,words,useful,LATEST_WORDS);
            // Try the complete clarification before its independent words when it is short.
            if(!words.isEmpty()&&latest.codePointCount(0,latest.length())<=140)result.add(latest);
            collect(question.substring(0,split),words,useful,MAX_WORDS);
            collect(latest,words,useful,MAX_WORDS);
        }else collect(question,words,useful,MAX_WORDS);
        for(String word:words.values())if(result.size()<MAX_WORDS)result.add(word);
        return result;
    }
    private static boolean space(char c){return Character.isWhitespace(c)||Character.isSpaceChar(c);}
    private static void collect(String text,LinkedHashMap<String,String> words,Predicate<String> useful,int limit){
        Matcher m=WORD.matcher(text);
        while(words.size()<limit&&m.find()){
            String word=m.group(),key=word.toLowerCase(Locale.ROOT);
            if(useful.test(key))words.putIfAbsent(key,word);
        }
    }
}
