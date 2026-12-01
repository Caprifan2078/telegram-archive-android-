package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Both archives intentionally contain the same message ID. */
@RunWith(AndroidJUnit4.class)
public class ArchiveWorkerIsolationTest {
    @Rule public ActivityTestRule<MainActivity> activity=new ActivityTestRule<>(MainActivity.class);
    private static Field field(String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static void drain(ExecutorService worker)throws Exception{
        CountDownLatch done=new CountDownLatch(1);
        worker.execute(done::countDown);assertTrue(done.await(10,TimeUnit.SECONDS));
    }
    @Test public void delayedUnpinCannotModifyAnotherArchive()throws Exception{
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        MainActivity a=activity.getActivity();Context ctx=inst.getTargetContext();
        Field db=field("db");MessageDb original=(MessageDb)db.get(a);
        ExecutorService worker=(ExecutorService)field("worker").get(a);
        drain(worker);inst.waitForIdleSync();
        String keyA="raceA_"+UUID.randomUUID().toString().replace("-","");
        String keyB="raceB_"+UUID.randomUUID().toString().replace("-","");
        MessageDb first=new MessageDb(ctx,keyA),second=new MessageDb(ctx,keyB);
        CountDownLatch release=new CountDownLatch(1),occupied=new CountDownLatch(1);
        try{
            for(MessageDb source:new MessageDb[]{first,second}){
                source.getWritableDatabase().execSQL("INSERT INTO messages(id,body) VALUES(7,'synthetic')");
                source.togglePinned(7);
            }
            worker.execute(()->{occupied.countDown();try{release.await(10,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}});
            assertTrue(occupied.await(5,TimeUnit.SECONDS));
            inst.runOnMainSync(()->{try{
                db.set(a,first);
                Method m=MainActivity.class.getDeclaredMethod("unpinConfirmed",long.class);
                m.setAccessible(true);m.invoke(a,7L);
                db.set(a,second);
            }catch(Exception e){throw new AssertionError(e);}});
            release.countDown();drain(worker);inst.waitForIdleSync();
            assertFalse("Original chat must receive the unpin",first.isPinned(7));
            assertTrue("Another chat must retain its pin",second.isPinned(7));
        }finally{
            release.countDown();drain(worker);inst.waitForIdleSync();
            inst.runOnMainSync(()->{try{db.set(a,original);}catch(Exception e){throw new AssertionError(e);}});
            first.close();second.close();ctx.deleteDatabase("telegram_"+keyA+".db");ctx.deleteDatabase("telegram_"+keyB+".db");
        }
    }
}
