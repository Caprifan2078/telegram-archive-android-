package org.openarchive.telegram;
import java.io.Reader;
import org.jsoup.nodes.Element;

/** 100,000,000 decoded Unicode code points, excluding HTML markup.
 * Every character is checked; the entire export is never materialized. */
public final class TextCorpus100MStress {
    public static void main(String[] args)throws Exception{
        int messages=100000;
        String unit="слово test 😀 & ";
        StringBuilder text=new StringBuilder();
        while(text.codePointCount(0,text.length())+unit.codePointCount(0,unit.length())<=1000)text.append(unit);
        while(text.codePointCount(0,text.length())<1000)text.append('x');
        final String body=text.toString();
        final String encoded=body.replace("&","&amp;");
        Reader generated=new Reader(){
            int emitted=0,offset=0;boolean ended;
            String chunk="<html><body><div class='history'>";
            @Override public int read(char[] out,int off,int len){
                if(len==0)return 0;
                int copied=0;
                while(copied<len){
                    if(offset==chunk.length()){
                        if(ended)break;
                        if(emitted<messages)chunk="<div class='message default' id='message"+(emitted++)+"'><div class='body'><div class='text'>"+encoded+"</div></div></div>";
                        else{chunk="</div></body></html>";ended=true;}
                        offset=0;
                    }
                    int n=Math.min(len-copied,chunk.length()-offset);
                    chunk.getChars(offset,offset+n,out,off+copied);offset+=n;copied+=n;
                }
                return copied==0?-1:copied;
            }
            @Override public void close(){}
        };
        long start=System.nanoTime(),parsed=0;int count=0;
        ChatAnalytics.Accumulator stats=new ChatAnalytics.Accumulator();
        try(TelegramHtmlStream html=new TelegramHtmlStream(generated,TelegramHtmlStream.MAX_SEGMENT_CHARS)){
            Element m;
            while((m=html.next())!=null){
                if(!m.id().equals("message"+count))throw new AssertionError("Order "+count);
                String actual=m.selectFirst(".text").wholeText();
                if(!body.equals(actual))throw new AssertionError("Corruption "+count);
                parsed+=actual.codePointCount(0,actual.length());
                stats.message(count%2==0?"Автор А":"Author B","2026-01-01 12:00",actual);
                count++;
            }
        }
        ChatAnalytics.Snapshot result=stats.snapshot();
        if(count!=messages||parsed!=100000000L||result.totalCharacters!=parsed||result.totalMessages!=messages||result.people.size()!=2)
            throw new AssertionError("Counts differ "+parsed+" / "+result.totalCharacters+" / "+count);
        if(result.topWords.isEmpty()||result.trends.all.topEmoji(1).isEmpty())throw new AssertionError("Missing analytics");
        System.out.println("PASS: parsed and analyzed "+parsed+" Unicode code points, "+count+" messages, heap="+Runtime.getRuntime().maxMemory()+", seconds="+(System.nanoTime()-start)/1e9);
        // Pathological tokens and emoji chains must not crash or retain megabyte-sized keys.
        ChatAnalytics.Accumulator hostile=new ChatAnalytics.Accumulator();
        hostile.message("A","2026-01-01","a-".repeat(100000)+"a");
        hostile.message("A","2026-01-01","😀\u200d".repeat(100000)+"😀");
        ChatAnalytics.Snapshot bounded=hostile.snapshot();
        if(bounded.totalWords!=1||!bounded.limitedVocabulary||!bounded.trends.all.emojiVocabularyLimited)
            throw new AssertionError("Unbounded pathological tokens");
        System.out.println("PASS: pathological 200001-character word and 200001-code-point emoji chain");
    }
}
