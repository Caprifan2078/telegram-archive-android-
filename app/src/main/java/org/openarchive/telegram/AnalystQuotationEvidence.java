package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Advisory verbatim quotation check against the actual supplied excerpts,
 * not the whole archive. No semantic or speaker-attribution guarantee. */
final class AnalystQuotationEvidence {
    private static final Pattern HEADER=Pattern.compile("(?m)^\\[#([1-9][0-9]{0,17})\\] ([^\\r\\n]*)");
    private static final Pattern QUOTE=Pattern.compile("«([^«»\\r\\n]{1,320})»|“([^“”\\r\\n]{1,320})”|\"([^\"\\r\\n]{1,320})\"");
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern SEGMENT=Pattern.compile("\\r\\n|\\r|\\n|(?<=\\])[.!?;]+[ \\t]+");
    private static String normalize(String text){
        return Normalizer.normalize(text,Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
            .replaceAll("[\\p{Z}\\s]+"," ").trim();
    }
    static int unsupportedCount(String answer,String prompt){
        if(answer==null||prompt==null)return 0;
        Set<Long> cited=AnalystPartEvidence.ids(answer,false);
        if(cited.isEmpty())return 0;
        Map<Long,String> rows=new HashMap<>();
        Matcher header=HEADER.matcher(prompt);
        while(header.find()){
            long id=Long.parseLong(header.group(1));
            if(!cited.contains(id))continue;
            String row=header.group(2);
            // Expanded: author | date | body. Compact: author | [date |] body.
            // Source body itself may contain pipes; do not strip arbitrary fields.
            int separator=row.indexOf(" | ");
            if(separator<0)continue;
            String body=row.substring(separator+3);
            body=body.replaceFirst("^\\d{4}-\\d{2}-\\d{2}(?:[ T]\\d{2}:\\d{2}(?::\\d{2})?)? \\| ","");
            rows.put(id,normalize(body));
        }
        int count=0,checked=0;
        for(String segment:SEGMENT.split(answer)){
            Set<Long> local=AnalystPartEvidence.ids(segment,false);
            if(local.isEmpty())local=cited;
            Matcher quotes=QUOTE.matcher(segment);
            while(quotes.find()&&checked<64){
                String quote=quotes.group(1)!=null?quotes.group(1):quotes.group(2)!=null?quotes.group(2):quotes.group(3);
                Matcher words=WORD.matcher(quote);int n=0;
                while(words.find())n++;
                // Single names, titles, short labels and explicit omissions are
                // ambiguous; do not accuse the model of fabricating those.
                if(n<3||quote.contains("…")||quote.contains("..."))continue;
                checked++;
                String needle=normalize(quote);
                boolean found=false;
                for(long id:local){
                    String source=rows.get(id);
                    if(source!=null&&containsPhrase(source,needle)){found=true;break;}
                }
                if(!found)count++;
            }
        }
        return count;
    }
    private static boolean containsPhrase(String source,String phrase){
        int from=0;
        while(from<=source.length()){
            int at=source.indexOf(phrase,from);
            if(at<0)return false;
            int end=at+phrase.length();
            if((at==0||!Character.isLetterOrDigit(source.codePointBefore(at)))&&
                (end==source.length()||!Character.isLetterOrDigit(source.codePointAt(end))))return true;
            from=at+1;
        }
        return false;
    }
    private AnalystQuotationEvidence(){}
}
