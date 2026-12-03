package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.List;

/** Independent, already-sanitized micro notes. Preserve early and latest notes
 * separately from the lossy aggregate, within fixed per-block and session caps. */
final class AnalystMicroNotes {
    static final int BLOCK_CAP=1600, SESSION_CAP=160000;
    private static final String TITLE="\n\nПромежуточные конспекты (до объединения; требуют проверки):\n";
    private static final String OMITTED="\nЧасть промежуточных конспектов не сохранена: лимит памяти.";
    private final List<String> notes=new ArrayList<>();
    private int chars,used;
    private boolean omitted;
    void add(String note){
        if(note==null||note.trim().isEmpty()||notes.contains(note))return;
        if(note.length()+1>BLOCK_CAP){omitted=true;return;}
        // Reserve a slot for the latest note rather than always dropping the tail.
        while(!notes.isEmpty()&&chars+note.length()+1>BLOCK_CAP){
            String previous=notes.remove(notes.size()-1);chars-=previous.length()+1;omitted=true;
        }
        notes.add(note);chars+=note.length()+1;
    }
    String finish(String aggregate){
        String extra="";
        if(omitted||notes.size()>1||notes.size()==1&&!notes.get(0).equals(aggregate)){
            StringBuilder detail=new StringBuilder(TITLE);
            String completeLines="\n"+aggregate+"\n";
            for(String note:notes){if(!completeLines.contains("\n"+note+"\n"))detail.append(note).append('\n');}
            if(omitted)detail.append(OMITTED);
            if(detail.length()>TITLE.length()){
                if(detail.length()<=SESSION_CAP-used){extra=detail.toString();used+=extra.length();}
                else extra="\nПромежуточные конспекты не сохранены: общий лимит памяти.";
            }
        }
        notes.clear();chars=0;omitted=false;
        return extra;
    }
    /** Drain only already generated notes; never imply that the block was completed. */
    String finishPartial(){
        String detail=finish("");
        return detail.isEmpty()?"":"Незавершённый блок · итог не сформирован."+detail;
    }
    int retainedChars(){return used;}
}
