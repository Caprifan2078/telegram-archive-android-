package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** A bounded intersection pass complements broad OR ranking. It is not semantic proof. */
final class AnalystRankFocus {
    static final int MAX_ROWS=512, MAX_RESULTS=2;
    private AnalystRankFocus(){}
    static String query(String question){
        Set<String> groups=new LinkedHashSet<>();
        for(String word:AnalystRanker.terms(question)){
            String base=AnalystRanker.root(word);
            boolean prefix=base.matches("[а-яё]+")&&base.length()>=4;
            String tail=prefix?"*":"";
            Set<String> variants=new LinkedHashSet<>();
            variants.add("body:"+base+tail);
            int expanded=0;
            for(int i=0;i<base.length()&&expanded<2;i++){
                char ch=base.charAt(i);
                if(ch=='е'||ch=='ё'){
                    variants.add("body:"+base.substring(0,i)+(ch=='е'?'ё':'е')+base.substring(i+1)+tail);
                    expanded++;
                }
            }
            // Sort spelling variants to avoid counting the same root twice.
            List<String> sorted=new ArrayList<>(variants);
            java.util.Collections.sort(sorted);
            groups.add(sorted.size()==1?sorted.get(0):"("+String.join(" OR ",sorted)+")");
            if(groups.size()>=3)break;
        }
        return groups.size()<2?"":String.join(" AND ",groups);
    }
    /** Legacy FTS4 accepts implicit AND without enhanced-query parentheses.
     * Keep the original spelling here; enhanced syntax remains a fallback. */
    static String portableQuery(String question){
        Set<String> terms=new LinkedHashSet<>(),keys=new LinkedHashSet<>();
        for(String word:AnalystRanker.terms(question)){
            String base=AnalystRanker.root(word);
            if(!keys.add(base.replace('ё','е')))continue;
            terms.add("body:"+base+(base.matches("[а-яё]+")&&base.length()>=4?"*":""));
            if(terms.size()>=3)break;
        }
        return terms.size()<2?"":String.join(" ",terms);
    }
    /** Keep focused candidates separate from scores computed on a different query. */
    static List<Long> combine(List<Long> focus,List<Long> broad){
        Set<Long> ids=new LinkedHashSet<>();
        for(Long id:focus){if(id!=null&&id>0)ids.add(id);if(ids.size()>=MAX_RESULTS)break;}
        for(Long id:broad){if(id!=null&&id>0)ids.add(id);if(ids.size()>=AnalystRanker.MAX_RESULTS)break;}
        return new ArrayList<>(ids);
    }
}
