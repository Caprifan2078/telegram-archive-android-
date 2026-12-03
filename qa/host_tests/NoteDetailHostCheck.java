package org.openarchive.telegram;
import java.util.*;
public final class NoteDetailHostCheck {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        String raw="[#1] "+"а".repeat(420)+" Поздний факт [#1] [#999]";
        if(args.length>0){check(AnalystNoteResult.from(raw,Set.of(1L),400).text.contains("Поздний факт"));return;}
        var note=AnalystNoteResult.from(raw,Set.of(1L),400,780);
        check(!note.text.contains("Поздний факт")&&note.detail.contains("Поздний факт"));
        check(!note.detail.contains("[#999]")&&note.unverified&&!note.cacheable);
        check(note.originalRefs.equals(Set.of(1L)));
        check(AnalystNoteResult.from(raw,Set.of(1L),400).detail.equals(note.text));
        Random r=new Random(164);
        for(int i=0;i<5000;i++){
            String s="[#1] "+"😀а".repeat(100+r.nextInt(300))+" [#2] конец [#999]";
            var x=AnalystNoteResult.from(s,Set.of(1L,2L),400,780);
            check(x.text.length()<=400&&x.detail.length()<=780);
            check(!AnalystPartEvidence.invalidSyntax(x.detail));
            check(Set.of(1L,2L).containsAll(AnalystPartEvidence.ids(x.detail,false)));
            check(x.unverified&&!x.cacheable);
            check(x.originalRefs.equals(Set.of(1L,2L)));
            check(!x.detail.contains("[#999]"));
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized notes");
    }
}
