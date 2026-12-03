package org.openarchive.telegram;
import java.util.*;
public final class NoteContentHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        Set<Long> allowed=Set.of(1L,2L);
        var empty=AnalystNoteResult.from("[#1] [#2]",allowed,280);
        check(empty.unverified&&!empty.cacheable,"reference-only note must not be trusted or cached");
        check(empty.originalRefs.equals(allowed),"references still available for inspection");
        check(AnalystNoteResult.from("[#1] — [#2] 😀",allowed,280).unverified,"punctuation and emoji are not prose");
        check(AnalystNoteResult.from("[#1] 1813 [#2]",allowed,280).cacheable,"numeric answer is meaningful");
        check(AnalystNoteResult.from("[#1] Наташа вышла замуж. [#2]",allowed,280).cacheable,"normal note unchanged");
        Random r=new Random(165);
        for(int i=0;i<5000;i++){
            long id=1+r.nextInt(10000000);Set<Long> refs=Set.of(id);
            String marker="[#"+id+"]";
            String padding=new String[]{" — ","\u00a0", " 😀 ","\n• ","…"}[r.nextInt(5)];
            String raw=marker+padding+marker;
            var bad=AnalystNoteResult.from(raw,refs,400,780);
            check(bad.unverified&&!bad.cacheable,"bare markers");
            check(bad.originalRefs.equals(refs),"retain original links");
            String good=marker+" Факт "+i;
            var result=AnalystNoteResult.from(good,refs,400,780);
            check(result.cacheable&&!result.unverified,"ordinary answer unchanged");
            check(result.text.equals(good)&&result.detail.equals(good),"preserve text");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized notes");
    }
}
