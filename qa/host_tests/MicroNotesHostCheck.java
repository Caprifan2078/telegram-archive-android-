package org.openarchive.telegram;
import java.util.*;
public final class MicroNotesHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        String first="[#1] Наташа вышла замуж в 1813",last="[#1] Наташа оставила пение";
        if(args.length>0){check(first.contains(last),"old aggregate loses later fact with same ID");return;}
        AnalystMicroNotes ledger=new AnalystMicroNotes();ledger.add(first);ledger.add(last);ledger.add(last);
        String extra=ledger.finish(first);
        check(extra.contains(last),"same-ID later fact retained");check(!extra.contains(first),"avoid repeating final note");
        check(extra.indexOf(last)==extra.lastIndexOf(last),"exact duplicate removed");
        check(ledger.finish(first).isEmpty(),"next block isolated");
        ledger.add(first);check(ledger.finish(first).isEmpty(),"no redundant note");
        Random r=new Random(163);
        for(int i=0;i<3000;i++){
            AnalystMicroNotes notes=new AnalystMicroNotes();
            int count=2+r.nextInt(50);String tail="";
            for(int j=0;j<count;j++){tail="[#1] факт "+j+" "+"я".repeat(200+r.nextInt(180));notes.add(tail);}
            String result=notes.finish("[#1] только начало");
            check(result.contains(tail),"latest note retained");check(result.length()<=AnalystMicroNotes.BLOCK_CAP+200,"bounded block");
            check(result.contains("требуют проверки"),"unverified label");check(notes.finish("").isEmpty(),"no carryover");
        }
        for(int i=0;i<1000;i++){ledger.add(first);ledger.add(last+" "+"я".repeat(360));ledger.finish("итог");}
        check(ledger.retainedChars()<=AnalystMicroNotes.SESSION_CAP,"global memory bound");
        String single=AnalystScanPrompt.buildWide("Что произошло?","[#52] Анна | Встреча в 17:45\n",true,400);
        check(single.contains("только номер [#52]")&&!single.contains("[#ID]"),"one exact ID");
        String dual=AnalystScanPrompt.buildWide("Что произошло?","[#52] Анна\n[#53] Борис\n",true,400);
        check(!dual.contains("только номер"),"multiple IDs");
        String merged=AnalystScanPrompt.buildWide("я".repeat(140),"[#1] "+"а".repeat(395)+"\n---\n[#2] "+"б".repeat(395),false,400);
        check(merged.length()<=1300&&merged.contains("обоих конспектов"),"wide merge fits");
        System.out.println("PASS "+checks+" checks; 3000 randomized note sets");
    }
}
