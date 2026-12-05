package org.openarchive.telegram;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** A stale automatic result must never destroy a user's manual correction. */
public final class TranscriptCorrectionProtectionTest {
    @Test public void manualCorrectionRequiresExactApprovalAcrossConnections(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=TranscriptStore.identity("qa",UUID.randomUUID().toString());
        String other=TranscriptStore.identity("qa",UUID.randomUUID().toString());
        TranscriptStore.Entry automatic=new TranscriptStore.Entry("Auto","base","ru",false);
        TranscriptStore.Entry first=new TranscriptStore.Entry("Manual one","base","ru",true);
        TranscriptStore.Entry second=new TranscriptStore.Entry("Manual two","base","ru",true);
        try(TranscriptStore a=new TranscriptStore(ctx);TranscriptStore b=new TranscriptStore(ctx)){
            assertTrue(a.putAutomatic(key,automatic,null));
            assertEquals("Auto",b.get(key).text);
            a.put(key,first);
            assertFalse(b.putAutomatic(key,automatic,null));
            assertEquals("Manual one",a.get(key).text);
            assertTrue(a.get(key).corrected);
            a.put(key,second);
            assertFalse(b.putAutomatic(key,automatic,first));
            assertEquals("Manual two",a.get(key).text);
            assertTrue(a.get(key).corrected);
            assertTrue(b.putAutomatic(other,automatic,null));
            assertEquals("Manual two",a.get(key).text);
            assertTrue(b.putAutomatic(key,automatic,second));
            assertEquals("Auto",a.get(key).text);
            assertFalse(a.get(key).corrected);
        }finally{
            try(TranscriptStore cleanup=new TranscriptStore(ctx)){
                cleanup.getWritableDatabase().delete("transcripts","source_key=? OR source_key=?",new String[]{key,other});
            }
        }
    }
}
