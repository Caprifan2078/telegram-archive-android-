package org.openarchive.telegram;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public final class SpeechSettingsStoreTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    @Test public void migratesLegacyOnceAndObservesWritesAcrossConnections() {
        String id="qa-speech-"+UUID.randomUUID();
        String db=id+".db", legacy=id+"-prefs";
        try {
            assertTrue(target.getSharedPreferences(legacy,Context.MODE_PRIVATE).edit()
                .putString("model","base").putString("language","en").commit());
            try(SpeechSettingsStore reader=new SpeechSettingsStore(target,db,legacy);
                SpeechSettingsStore writer=new SpeechSettingsStore(target,db,legacy)){
                assertEquals("base",reader.read().model);
                assertEquals("en",reader.read().language);
                writer.setModel("gigaam_v4");
                assertEquals("gigaam_v4",reader.read().model);
                assertEquals("en",reader.read().language);
                reader.setLanguage("auto");
                assertEquals("auto",writer.read().language);
                assertEquals("gigaam_v4",writer.read().model);
                assertTrue(target.getSharedPreferences(legacy,Context.MODE_PRIVATE).edit()
                    .putString("model","tiny").commit());
            }
            try(SpeechSettingsStore reopened=new SpeechSettingsStore(target,db,legacy)){
                assertEquals("gigaam_v4",reopened.read().model);
                assertEquals("auto",reopened.read().language);
                reopened.setModel(null);
                assertNull(reopened.read().model);
                assertEquals("auto",reopened.read().language);
            }
        }finally{target.deleteDatabase(db);target.deleteSharedPreferences(legacy);}
    }
    @Test public void concurrentIndependentFieldsAreNotLost() throws Exception {
        String id="qa-speech-"+UUID.randomUUID();
        String db=id+".db",legacy=id+"-prefs";
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        try(SpeechSettingsStore initial=new SpeechSettingsStore(target,db,legacy)){
            assertNull(initial.read().model);
            Future<?> a=pool.submit(()->{
                start.await();
                try(SpeechSettingsStore s=new SpeechSettingsStore(target,db,legacy)){s.setModel("gigaam_v4");}
                return null;
            });
            Future<?> b=pool.submit(()->{
                start.await();
                try(SpeechSettingsStore s=new SpeechSettingsStore(target,db,legacy)){s.setLanguage("en");}
                return null;
            });
            start.countDown();
            a.get(10,TimeUnit.SECONDS);b.get(10,TimeUnit.SECONDS);
            assertEquals("gigaam_v4",initial.read().model);
            assertEquals("en",initial.read().language);
        }finally{pool.shutdownNow();pool.awaitTermination(10,TimeUnit.SECONDS);target.deleteDatabase(db);target.deleteSharedPreferences(legacy);}
    }
    @Test public void invalidLegacyValuesFallBackSafely() {
        String id="qa-speech-"+UUID.randomUUID();
        String db=id+".db",legacy=id+"-prefs";
        try {
            assertTrue(target.getSharedPreferences(legacy,Context.MODE_PRIVATE).edit()
                .putInt("model",7).putString("language","bad").commit());
            try(SpeechSettingsStore s=new SpeechSettingsStore(target,db,legacy)){
                assertNull(s.read().model);
                assertEquals("ru",s.read().language);
                try {s.setModel("bad");fail("Unknown model accepted");}
                catch(IllegalArgumentException expected){}
                assertNull(s.read().model);
            }
        }finally{target.deleteDatabase(db);target.deleteSharedPreferences(legacy);}
    }
}
