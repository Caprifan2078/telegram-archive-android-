package org.openarchive.telegram;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Bounded, deterministic extractive QA. Never generates claims or infers events. */
final class LocalEvidenceQa {
    static final int MAX_QUOTES=3,MAX_QUOTE_CHARS=700;
    static final class Quote {
        final DiscoveryRules.Hit source;
        final String text;
        final int exact;
        Quote(DiscoveryRules.Hit source,String text,int exact){this.source=source;this.text=text;this.exact=exact;}
        String label(){return source.name+" · ID "+source.id+" · "+source.author+"\n"+text;}
    }
    static Quote best(OfflineSynonymSearch.Plan plan,DiscoveryRules.Hit hit){
        if(plan==null||hit.body.isEmpty()||plan.evidenceScore(hit.body)<0)return null;
        BreakIterator sentence=BreakIterator.getSentenceInstance(Locale.forLanguageTag("ru"));
        sentence.setText(hit.body);
        ArrayList<Integer> edges=new ArrayList<>();
        for(int p=sentence.first();p!=BreakIterator.DONE;p=sentence.next())edges.add(p);
        Quote best=null;
        for(int i=0;i+1<edges.size();i++){
            for(int j=i+1;j<edges.size()&&j<=i+3;j++){
                int length=edges.get(j)-edges.get(i);
                if(length>MAX_QUOTE_CHARS)break;
                String text=hit.body.substring(edges.get(i),edges.get(j)).trim();
                int score=plan.evidenceScore(text);
                if(score<0)continue;
                if(best==null||score>best.exact||score==best.exact&&text.length()<best.text.length())
                    best=new Quote(hit,text,score);
            }
        }
        // No complete bounded quote: abstain rather than invent a plausible answer.
        return best;
    }
    static List<Quote> select(List<DiscoveryRules.Hit> hits,Map<String,OfflineSynonymSearch.Plan> plans){
        ArrayList<Quote> quotes=new ArrayList<>();
        for(int i=0;i<hits.size()&&i<DiscoveryRules.GLOBAL_LIMIT;i++){
            DiscoveryRules.Hit hit=hits.get(i);Quote quote=best(plans.get(hit.key),hit);
            if(quote!=null)quotes.add(quote);
        }
        quotes.sort(Comparator.comparingInt((Quote q)->q.exact).reversed().thenComparingInt(q->q.text.length()));
        if(quotes.size()>MAX_QUOTES)quotes.subList(MAX_QUOTES,quotes.size()).clear();
        return quotes;
    }
    private LocalEvidenceQa(){}
}
