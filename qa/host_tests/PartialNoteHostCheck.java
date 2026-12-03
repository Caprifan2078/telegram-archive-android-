package org.openarchive.telegram;
import java.util.Random;
public final class PartialNoteHostCheck {
    static int checks;
    static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);checks++;}
    public static void main(String[] args){
        AnalystMicroNotes empty=new AnalystMicroNotes();
        check(empty.finishPartial().isEmpty(),"no invented partial block");
        Random r=new Random(166);
        for(int i=0;i<5000;i++){
            AnalystMicroNotes notes=new AnalystMicroNotes();
            String first="[#1] начало "+i,tail="[#2] конец "+i;
            notes.add(first);
            for(int j=0;j<r.nextInt(30);j++)notes.add("[#1] "+j+" "+"я".repeat(200+r.nextInt(180)));
            notes.add(tail);
            String partial=notes.finishPartial();
            check(partial.startsWith("Незавершённый блок"),"not a complete block");
            check(partial.contains(first)&&partial.contains(tail),"generated early and late notes survive");
            check(partial.length()<=AnalystMicroNotes.BLOCK_CAP+250,"bounded partial details");
            check(notes.finishPartial().isEmpty(),"no duplicate publication");
        }
        AnalystMicroNotes capped=new AnalystMicroNotes();
        for(int i=0;i<1000;i++){
            capped.add("[#1] "+"а".repeat(750));capped.add("[#2] "+"б".repeat(750));
            capped.finishPartial();
        }
        check(capped.retainedChars()<=AnalystMicroNotes.SESSION_CAP,"total memory cap");
        System.out.println("PASS "+checks+" checks; 5000 randomized partial blocks");
    }
}
