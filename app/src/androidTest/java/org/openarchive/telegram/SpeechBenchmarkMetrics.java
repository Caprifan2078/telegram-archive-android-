package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Evaluation only: normalized WER/CER, no model-specific heuristics. */
final class SpeechBenchmarkMetrics {
    private static final Pattern STAMP=Pattern.compile("\\[\\d{2,}:\\d{2}\\]");
    private static final Pattern NONWORD=Pattern.compile("[^\\p{L}\\p{N}]+");
    static final class Score {
        final int wordErrors,words,charErrors,chars;
        Score(int wordErrors,int words,int charErrors,int chars){
            this.wordErrors=wordErrors;this.words=words;this.charErrors=charErrors;this.chars=chars;
        }
        double wer(){return (double)wordErrors/words;}
        double cer(){return (double)charErrors/chars;}
        String report(){return String.format(Locale.ROOT,"wer=%.4f (%d/%d) cer=%.4f (%d/%d)",wer(),wordErrors,words,cer(),charErrors,chars);}
    }
    static String normalized(String text){
        String cleaned=Normalizer.normalize(STAMP.matcher(text==null?"":text).replaceAll(" "),Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replace('ё','е');
        return NONWORD.matcher(cleaned).replaceAll(" ").trim();
    }
    static Score score(String reference,String hypothesis){
        String ref=normalized(reference),hyp=normalized(hypothesis);
        if(ref.isEmpty())throw new IllegalArgumentException("Empty reference");
        // Test inputs are small; fail explicitly if a decoder emits excessive text.
        if(ref.length()>8192||hyp.length()>8192)throw new IllegalArgumentException("Benchmark text exceeds limit");
        String[] r=ref.split(" "),h=hyp.isEmpty()?new String[0]:hyp.split(" ");
        int[] rc=ref.replace(" ","").codePoints().toArray(),hc=hyp.replace(" ","").codePoints().toArray();
        int wordErrors=distance(r.length,h.length,(i,j)->r[i].equals(h[j]));
        int charErrors=distance(rc.length,hc.length,(i,j)->rc[i]==hc[j]);
        return new Score(wordErrors,r.length,charErrors,rc.length);
    }
    private interface Equal {boolean same(int i,int j);}
    private static int distance(int n,int m,Equal equal){
        int[] prev=new int[m+1],cur=new int[m+1];
        for(int j=0;j<=m;j++)prev[j]=j;
        for(int i=1;i<=n;i++){
            cur[0]=i;
            for(int j=1;j<=m;j++)
                cur[j]=Math.min(Math.min(prev[j]+1,cur[j-1]+1),prev[j-1]+(equal.same(i-1,j-1)?0:1));
            int[] tmp=prev;prev=cur;cur=tmp;
        }
        return prev[m];
    }
    private SpeechBenchmarkMetrics(){}
}
