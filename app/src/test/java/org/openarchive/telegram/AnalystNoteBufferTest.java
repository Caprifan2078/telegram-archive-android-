package org.openarchive.telegram;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnalystNoteBufferTest {
    @Test public void keepsFirstThousandNotesWithoutDroppingOrReordering(){
        AnalystNoteBuffer buffer=new AnalystNoteBuffer(1000);
        for(int i=1;i<=2000;i++)buffer.add(i,"Блок "+i);
        List<String> notes=buffer.seal();
        assertEquals(1000,notes.size());
        for(int i=0;i<notes.size();i++)assertEquals("Блок "+(i+1),notes.get(i));
        try{notes.add("extra");fail("Must be immutable");}catch(UnsupportedOperationException expected){}
        try{buffer.add(1001,"extra");fail("Published list must never change");}catch(IllegalStateException expected){}
    }
    @Test public void cancellationCanPublishPartialResultsAndEmptyIsSafe(){
        AnalystNoteBuffer buffer=new AnalystNoteBuffer(1000);
        assertTrue(buffer.isEmpty());
        buffer.add(1,"partial");
        assertFalse(buffer.isEmpty());assertEquals(java.util.Collections.singletonList("partial"),buffer.seal());
        assertTrue(new AnalystNoteBuffer(0).seal().isEmpty());
    }
}
