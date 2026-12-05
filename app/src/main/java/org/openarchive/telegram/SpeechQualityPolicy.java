package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative rejection of obvious decoder loops; not a confidence score. */
final class SpeechQualityPolicy {
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{N}]+");
    static final int TAIL_FRAMES=300, RETRY_TAIL_FRAMES=1000;
    /** Punctuation-only output is not speech and must not become a transcript. */
    static boolean hasLexicalContent(String text){
        return text!=null&&WORD.matcher(text).find();
    }
    static boolean repeatedLoop(String text){
        if(text==null||text.isEmpty())return false;
        // Bound both parsing and repetition detection independently of the model.
        if(text.length()>32000)return true;
        Matcher matcher=WORD.matcher(text.toLowerCase(Locale.ROOT));
        List<String> words=new ArrayList<>();
        while(matcher.find()){
            words.add(matcher.group());
            if(words.size()>4096)return true;
        }
        // Six or more identical contiguous cycles and at least eight words.
        // Ordinary emphasis and repeated short phrases are not rejected.
        for(int period=1;period<=8;period++){
            int run=0;
            for(int i=period;i<words.size();i++){
                run=words.get(i).equals(words.get(i-period))?run+1:0;
                int length=run+period;
                if(length>=Math.max(8,6*period))return true;
            }
        }
        return false;
    }
    private SpeechQualityPolicy(){}
}
