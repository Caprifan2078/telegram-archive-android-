package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.*;

public class TranscriptSummaryTest {
    @Test public void splitPreservesEveryCharIncludingEmoji(){
        String s=("Привет 🙂 вопрос\n[00:20] длинный текст ").repeat(700);
        for(int size:new int[]{2,7,480,1400}){
            List<String> pieces=TranscriptSummary.split(s,size);
            assertEquals(s,String.join("",pieces));
            for(String piece:pieces){
                assertTrue(piece.length()<=size);
                assertFalse(Character.isLowSurrogate(piece.charAt(0)));
                assertFalse(Character.isHighSurrogate(piece.charAt(piece.length()-1)));
            }
        }
    }
    @Test public void modelCatalogPinsDistinctSources(){
        assertNotEquals(SpeechModelFiles.TINY.revision,SpeechModelFiles.BASE.revision);
        for(SpeechModelFiles.Spec s:new SpeechModelFiles.Spec[]{SpeechModelFiles.TINY,SpeechModelFiles.BASE})
            for(int i=0;i<3;i++){
                assertTrue(s.url(i).startsWith("https://huggingface.co/csukuangfj/"));
                assertTrue(s.hashes[i].matches("[0-9a-f]{64}"));
                assertTrue(s.url(i).contains(s.revision));
            }
    }
    @Test public void hashAndCancellationAreReal()throws Exception{
        File file=File.createTempFile("speech-test",".txt");
        try{
            try(FileOutputStream out=new FileOutputStream(file)){out.write(new byte[]{97,98,99});}
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",SpeechModelFiles.hash(file,new AtomicBoolean()));
            try{SpeechModelFiles.hash(file,new AtomicBoolean(true));fail("Cancellation must throw");}catch(InterruptedIOException expected){}
        }finally{file.delete();}
    }
}
