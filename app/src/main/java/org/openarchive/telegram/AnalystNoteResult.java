package org.openarchive.telegram;

import java.util.Collections;
import java.util.Set;

/** Separate bounded display text from structurally valid original references.
 * Membership is not a semantic verification of the generated claim. */
final class AnalystNoteResult {
    private static final java.util.regex.Pattern CITATION=java.util.regex.Pattern.compile("\\[#([1-9][0-9]{0,17})\\]");
    final String text,detail;
    final Set<Long> originalRefs;
    final boolean unverified, cacheable;
    private AnalystNoteResult(String text,String detail,Set<Long> originalRefs,boolean unverified,boolean cacheable){
        this.text=text;this.detail=detail;this.originalRefs=Collections.unmodifiableSet(originalRefs);
        this.unverified=unverified;this.cacheable=cacheable;
    }
    static AnalystNoteResult from(String answer,Set<Long> allowed,int budget){
        return from(answer,allowed,budget,budget);
    }
    static AnalystNoteResult from(String answer,Set<Long> allowed,int budget,int detailBudget){
        if(detailBudget<budget)throw new IllegalArgumentException("Detail budget smaller than note budget");
        boolean malformed=AnalystPartEvidence.invalidSyntax(answer);
        Set<Long> claimed=AnalystPartEvidence.ids(answer,false);
        String clean=AnalystPartEvidence.sanitize(answer,allowed).trim();
        Set<Long> refs=AnalystPartEvidence.ids(clean,false);
        refs.retainAll(allowed);
        boolean clipped=clean.length()>budget;
        boolean hasProse=answer!=null&&CITATION.matcher(answer).replaceAll("").codePoints().anyMatch(Character::isLetterOrDigit);
        boolean bad=!hasProse||malformed||(!allowed.isEmpty()&&claimed.isEmpty())||!allowed.containsAll(claimed)||clipped;
        String compact=AnalystNoteLimit.clip(clean,budget);
        return new AnalystNoteResult(compact,detailBudget==budget?compact:AnalystNoteLimit.clip(clean,detailBudget),refs,bad,
            !bad&&!allowed.isEmpty()&&allowed.equals(refs));
    }
}
