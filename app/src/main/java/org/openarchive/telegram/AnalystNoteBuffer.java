package org.openarchive.telegram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Single-worker bounded accumulation; immutable publication only once at completion.
 * A failed or cancelled scan can publish the same completed blocks as a successful scan. */
final class AnalystNoteBuffer {
    private final int cap;
    private final ArrayList<String> notes=new ArrayList<>();
    private boolean sealed;
    AnalystNoteBuffer(int cap){
        if(cap<0)throw new IllegalArgumentException("Invalid note limit");
        this.cap=cap;
    }
    void add(long index,String note){
        if(sealed)throw new IllegalStateException("Buffer sealed");
        if(index>0&&index<=cap&&notes.size()<cap)notes.add(note);
    }
    List<String> seal(){
        sealed=true;
        return Collections.unmodifiableList(notes);
    }
    boolean isEmpty(){return notes.isEmpty();}
}
