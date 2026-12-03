package org.openarchive.telegram;
import java.util.*;
public final class ExpandedContentHostCheck {
    static int checks;
    static void check(boolean yes,String name){if(!yes)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        check(AnalystExpandedNotes.extra("",List.of("[#1] [#2] — 😀")).isEmpty(),"citation-only detail");
        check(AnalystExpandedNotes.extra("",List.of("[#1] [неизвестный источник]")).isEmpty(),"sanitized marker only");
        check(AnalystExpandedNotes.extra("",List.of("[#1] 1813 [неизвестный источник]")).isEmpty(),"ambiguous line remains in original block only");
        check(AnalystExpandedNotes.extra("",List.of("[#1] 1813")).contains("[#1] 1813"),"numeric fact");
        check(AnalystExpandedNotes.extra("",List.of("[#1] Наташа вышла замуж.")).contains("Наташа вышла замуж"),"normal fact");
        Random r=new Random(169);
        for(int i=0;i<5000;i++){
            long id=r.nextInt(10000000)+1;String cite="[#"+id+"]";
            String junk=cite+new String[]{" — 😀 ","\u00a0", " [неизвестный источник] "," [неполная ссылка] "}[r.nextInt(4)]+cite;
            String good=cite+" Событие "+i;
            String extra=AnalystExpandedNotes.extra("",List.of(junk,good,junk));
            check(!extra.contains(junk)&&extra.contains(good),"preserve only substantive line");
            check(extra.length()<=AnalystExpandedNotes.CAP,"budget");
            check(AnalystExpandedNotes.extra(good,List.of(junk,good)).isEmpty(),"no redundant details");
            check(!AnalystNoteResult.from(junk,Set.of(id),400).cacheable,"no junk memo reuse");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized notes");
    }
}
