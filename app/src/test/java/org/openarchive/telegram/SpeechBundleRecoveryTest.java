package org.openarchive.telegram;

import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class SpeechBundleRecoveryTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private File candidate(File parent,String name,int marker)throws Exception{
        File dir=new File(parent,name);
        assertTrue(dir.mkdir());
        Files.write(new File(dir,"verified").toPath(),new byte[]{(byte)marker});
        return dir;
    }
    private void verify(File dir,AtomicBoolean cancel)throws Exception{
        SpeechModelFiles.cancelled(cancel);
        byte[] marker=Files.readAllBytes(new File(dir,"verified").toPath());
        if(marker.length!=1||marker[0]!=42)throw new IOException("invalid bundle");
    }
    private boolean recover(File target,AtomicBoolean cancel)throws Exception{
        return SpeechBundleRecovery.restoreMissing(target,"stage-","old-",cancel,this::verify);
    }
    @Test public void recoversVerifiedStageAndLeavesInvalidCandidateUntouched()throws Exception{
        File root=temp.newFolder(),target=new File(root,"model");
        File valid=candidate(root,"stage-good",42);
        File bad=candidate(root,"old-bad",7);
        assertTrue(bad.setLastModified(valid.lastModified()+10000));
        assertTrue(recover(target,new AtomicBoolean()));
        assertFalse(valid.exists());verify(target,new AtomicBoolean());
        assertTrue(bad.isDirectory());
    }
    @Test public void restoresVerifiedBackup()throws Exception{
        File root=temp.newFolder(),target=new File(root,"model");
        File backup=candidate(root,"old-good",42);
        assertTrue(recover(target,new AtomicBoolean()));
        assertFalse(backup.exists());verify(target,new AtomicBoolean());
    }
    @Test public void neverReplacesExistingTarget()throws Exception{
        File root=temp.newFolder(),target=candidate(root,"model",7);
        File valid=candidate(root,"stage-good",42);
        assertFalse(recover(target,new AtomicBoolean()));
        assertTrue(valid.exists());
        assertArrayEquals(new byte[]{7},Files.readAllBytes(new File(target,"verified").toPath()));
    }
    @Test public void ignoresInvalidAndUnrelatedDirectories()throws Exception{
        File root=temp.newFolder(),target=new File(root,"model");
        File bad=candidate(root,"stage-bad",7);
        File unrelated=candidate(root,"other-model",42);
        assertFalse(recover(target,new AtomicBoolean()));
        assertFalse(target.exists());assertTrue(bad.exists());assertTrue(unrelated.exists());
    }
    @Test public void cancelledRecoveryDoesNotMoveFiles()throws Exception{
        File root=temp.newFolder(),target=new File(root,"model");
        File valid=candidate(root,"stage-good",42);
        try{
            SpeechBundleRecovery.restoreMissing(target,"stage-","old-",new AtomicBoolean(),
                (dir,cancel)->{verify(dir,cancel);cancel.set(true);});
            fail("Cancellation ignored");
        }catch(InterruptedIOException expected){}
        assertFalse(target.exists());assertTrue(valid.exists());
    }
}
