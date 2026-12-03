package org.openarchive.telegram;
import java.util.*;
public final class AnalystNoteResultHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        Set<Long> allowed=new LinkedHashSet<>(Arrays.asList(1L,2L));
        String raw="[#1] "+"я".repeat(300)+" [#2]";
        String old=AnalystNoteLimit.clip(AnalystPartEvidence.sanitize(raw,allowed),280);
        if(args.length>0){check(AnalystPartEvidence.ids(old,false).equals(allowed),"old clipping loses source 2");return;}
        AnalystNoteResult clipped=AnalystNoteResult.from(raw,allowed,280);
        check(clipped.originalRefs.equals(allowed),"retain preclip references");
        check(clipped.unverified&&!clipped.cacheable,"clipped output is not cacheable");
        check(!AnalystPartEvidence.ids(clipped.text,false).contains(2L),"do not attach ID to unrelated text");
        AnalystNoteResult bad=AnalystNoteResult.from("[#1] [#2] [#999] [#01] [#2",allowed,280);
        check(bad.originalRefs.equals(allowed)&&bad.unverified&&!bad.cacheable,"invalid refs excluded");
        check(!AnalystPartEvidence.invalidSyntax(bad.text),"bad markers removed");
        check(AnalystNoteResult.from("[#1] факт [#2]",allowed,280).cacheable,"exact refs cacheable");
        check(!AnalystNoteResult.from("[#1]",allowed,280).cacheable,"partial refs not cacheable");
        try{clipped.originalRefs.clear();throw new AssertionError("mutable refs");}catch(UnsupportedOperationException expected){checks++;}
        Random rng=new Random(151);
        for(int i=0;i<5000;i++){
            int budget=1+rng.nextInt(300);
            String text="[#1] "+"😀я".repeat(rng.nextInt(150))+" [#2] [#999]";
            AnalystNoteResult result=AnalystNoteResult.from(text,allowed,budget);
            check(result.originalRefs.equals(allowed),"all validated refs kept");
            check(result.text.length()<=budget,"strict budget");
            check(!AnalystPartEvidence.invalidSyntax(result.text),"no broken marker");
            check(allowed.containsAll(AnalystPartEvidence.ids(result.text,false)),"no fake ref");
            check(result.unverified&&!result.cacheable,"never cache fabricated refs");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized scenarios");
    }
}
