package org.openarchive.telegram;

import java.util.*;
import java.util.regex.*;

/** Advisory lexical check only: a number occurring in a cited excerpt is not proof
 * of its meaning. Calculations and paraphrases may legitimately trigger a warning. */
final class AnalystNumericEvidence {
    private static final Pattern HEADER=Pattern.compile("(?m)^\\[#([1-9][0-9]{0,17})\\] ([^\\r\\n]*)");
    private static final Pattern CITE=Pattern.compile("\\[#[1-9][0-9]{0,17}\\]");
    private static final Pattern LIST=Pattern.compile("(?m)^\\s*[0-9]{1,3}[.)]\\s+");
    // Match complete ISO dates, clock times and quantities. Normalize grouping
    // spaces but never round, infer currencies, or join independent numbers.
    private static final Pattern NUMBER=Pattern.compile("(?<![\\p{L}\\p{N}])(?:[0-9]{4}-[0-9]{2}-[0-9]{2}|[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?|[0-9]{1,3}(?:[ \\u00a0\\u202f][0-9]{3})+(?:[.,][0-9]+)?|[0-9]+(?:[.,][0-9]+)?)(?![\\p{L}\\p{N}])");
    private static Set<String> numbers(String text,boolean answer){
        Set<String> out=new LinkedHashSet<>();
        if(text==null)return out;
        String cleaned=java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKC);
        if(answer)cleaned=LIST.matcher(CITE.matcher(cleaned).replaceAll(" ")).replaceAll("");
        Matcher m=NUMBER.matcher(cleaned);
        while(m.find()&&out.size()<256){
            String token=m.group().replace(" ","").replace("\u00a0","").replace("\u202f","").replace(',','.');
            if(token.length()>1&&token.length()<=40)out.add(token);
        }
        return out;
    }
    static List<String> absent(String answer,String prompt){
        if(answer==null||prompt==null)return Collections.emptyList();
        Set<Long> cited=AnalystPartEvidence.ids(answer,false);
        if(cited.isEmpty())return Collections.emptyList();
        Map<Long,Set<String>> rows=new LinkedHashMap<>();
        Matcher m=HEADER.matcher(prompt);
        while(m.find()){
            long id=Long.parseLong(m.group(1));
            if(cited.contains(id))rows.put(id,numbers(m.group(2),false));
        }
        Set<String> missing=new LinkedHashSet<>();
        compare(answer,cited,rows,missing);
        // Keep the whole-answer check for prose whose citation is on a different
        // line. Additionally check explicitly cited lines and citation-ended
        // clauses: another claim's valid citation must not supply their numbers.
        String[] segments=answer.split("\\r\\n|\\r|\\n|(?<=\\])[.!?;]+[ \\t]+");
        for(String segment:segments){
            Set<Long> local=AnalystPartEvidence.ids(segment,false);
            if(!local.isEmpty())compare(segment,local,rows,missing);
        }
        return new ArrayList<>(missing);
    }
    private static void compare(String text,Set<Long> cited,Map<Long,Set<String>> rows,Set<String> missing){
        Set<String> allowed=new HashSet<>();
        for(long id:cited){
            Set<String> values=rows.get(id);
            if(values!=null)allowed.addAll(values);
        }
        Set<String> values=numbers(text,true);
        values.removeAll(allowed);
        for(String value:values)if(missing.size()<256)missing.add(value);
    }
    private AnalystNumericEvidence(){}
}
