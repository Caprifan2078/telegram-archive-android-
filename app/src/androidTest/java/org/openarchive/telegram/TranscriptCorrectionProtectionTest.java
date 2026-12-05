package org.openarchive.telegram;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** A stale automatic result must never destroy a user's manual correction. */
public final class TranscriptCorrectionProtectionTest {
    @Test public void initialRecognitionNeverReplacesConcurrentStoredResult(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=TranscriptStore.identity("qa",UUID.randomUUID().toString());
        String other=TranscriptStore.identity("qa",UUID.randomUUID().toString());
        TranscriptStore.Entry automatic=new TranscriptStore.Entry("Auto","base","en",false);
        TranscriptStore.Entry manual=new TranscriptStore.Entry("Corrected","base","en",true);
        TranscriptStore.Entry secondAuto=new TranscriptStore.Entry("Other auto","tiny","ru",false);
        try(TranscriptStore a=new TranscriptStore(ctx);TranscriptStore b=new TranscriptStore(ctx)){
            assertNull(a.get(key));
            assertEquals("Auto",b.putInitial(key,automatic).text);
            assertEquals("Auto",a.putInitial(key,secondAuto).text);
            b.put(key,manual);
            TranscriptStore.Entry winner=a.putInitial(key,secondAuto);
            assertEquals("Corrected",winner.text);
            assertEquals("en",winner.language);
            assertTrue(winner.corrected);
            assertEquals("Corrected",b.get(key).text);
            assertEquals("Other auto",a.putInitial(other,secondAuto).text);
            assertFalse(b.get(other).corrected);
        }finally{
            try(TranscriptStore cleanup=new TranscriptStore(ctx)){
                cleanup.getWritableDatabase().delete("transcripts","source_key=? OR source_key=?",new String[]{key,other});
            }
        }
    }
    @Test public void simultaneousInitialWritesHaveOneWinnerAndPreserveManualCorrection() throws Exception {
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=TranscriptStore.identity("qa-race",UUID.randomUUID().toString());
        String manualKey=TranscriptStore.identity("qa-race",UUID.randomUUID().toString());
        java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch start=new java.util.concurrent.CountDownLatch(1);
        try{
            java.util.concurrent.Future<TranscriptStore.Entry> first=pool.submit(()->{
                try(TranscriptStore store=new TranscriptStore(ctx)){
                    start.await();
                    return store.putInitial(key,new TranscriptStore.Entry("Candidate A","base","en",false));
                }
            });
            java.util.concurrent.Future<TranscriptStore.Entry> second=pool.submit(()->{
                try(TranscriptStore store=new TranscriptStore(ctx)){
                    start.await();
                    return store.putInitial(key,new TranscriptStore.Entry("Candidate B","tiny","ru",false));
                }
            });
            start.countDown();
            TranscriptStore.Entry a=first.get(15,java.util.concurrent.TimeUnit.SECONDS);
            TranscriptStore.Entry b=second.get(15,java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(a.text,b.text);
            try(TranscriptStore store=new TranscriptStore(ctx)){
                assertEquals(a.text,store.get(key).text);
                store.put(manualKey,new TranscriptStore.Entry("User correction","base","ru",true));
            }
            java.util.concurrent.CountDownLatch manualStart=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Future<TranscriptStore.Entry> third=pool.submit(()->{
                try(TranscriptStore store=new TranscriptStore(ctx)){
                    manualStart.await();
                    return store.putInitial(manualKey,new TranscriptStore.Entry("Stale automatic A","base","ru",false));
                }
            });
            java.util.concurrent.Future<TranscriptStore.Entry> fourth=pool.submit(()->{
                try(TranscriptStore store=new TranscriptStore(ctx)){
                    manualStart.await();
                    return store.putInitial(manualKey,new TranscriptStore.Entry("Stale automatic B","tiny","en",false));
                }
            });
            manualStart.countDown();
            assertEquals("User correction",third.get(15,java.util.concurrent.TimeUnit.SECONDS).text);
            assertEquals("User correction",fourth.get(15,java.util.concurrent.TimeUnit.SECONDS).text);
            try(TranscriptStore store=new TranscriptStore(ctx)){
                assertEquals("User correction",store.get(manualKey).text);
                assertTrue(store.get(manualKey).corrected);
            }
        }finally{
            pool.shutdownNow();
            try(TranscriptStore cleanup=new TranscriptStore(ctx)){
                cleanup.getWritableDatabase().delete("transcripts","source_key=? OR source_key=?",new String[]{key,manualKey});
            }
        }
    }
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
