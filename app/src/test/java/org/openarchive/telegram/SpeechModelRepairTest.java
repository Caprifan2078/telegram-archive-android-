package org.openarchive.telegram;

import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class SpeechModelRepairTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();

    @Test public void missingModelsRequireRepairWithoutCreatingFiles()throws Exception{
        File root=temp.newFolder();
        for(SpeechModelFiles.Spec spec:new SpeechModelFiles.Spec[]{SpeechModelFiles.TINY,SpeechModelFiles.BASE,SpeechModelFiles.GIGA,SpeechModelFiles.GIGA4}){
            try{
                SpeechModelFiles.verifyForRecognition(root,spec,new AtomicBoolean());
                fail("Missing model accepted");
            }catch(SpeechModelFiles.RepairRequired expected){
                assertTrue(expected.getCause() instanceof IOException);
            }
            assertFalse(SpeechModelFiles.directory(root,spec).exists());
        }
    }

    @Test public void corruptWhisperIsNotTrustedOrDeleted()throws Exception{
        File root=temp.newFolder();
        SpeechModelFiles.Spec spec=SpeechModelFiles.BASE;
        File dir=SpeechModelFiles.directory(root,spec);
        assertTrue(dir.mkdirs());
        for(String name:spec.names){
            try(FileOutputStream out=new FileOutputStream(new File(dir,name))){out.write(7);}
        }
        assertTrue(SpeechModelFiles.present(root,spec));
        try{
            SpeechModelFiles.verifyForRecognition(root,spec,new AtomicBoolean());
            fail("Corrupt model accepted");
        }catch(SpeechModelFiles.RepairRequired expected){
            assertTrue(expected.getCause().getMessage().contains("Контрольная сумма"));
        }
        for(String name:spec.names)assertEquals(1,new File(dir,name).length());
    }

    @Test public void cancellationIsNotARepairRequest()throws Exception{
        File root=temp.newFolder();
        try{
            SpeechModelFiles.verifyForRecognition(root,SpeechModelFiles.GIGA4,new AtomicBoolean(true));
            fail("Cancellation ignored");
        }catch(InterruptedIOException expected){
            assertEquals("Cancelled",expected.getMessage());
        }
    }
}
