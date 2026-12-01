package org.openarchive.telegram;

import android.app.Instrumentation;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PlaybackPreparationTimeoutTest {
    @Rule public ActivityTestRule<MainActivity> activity=new ActivityTestRule<>(MainActivity.class);
    private static Field field(String n)throws Exception{
        Field f=MainActivity.class.getDeclaredField(n);f.setAccessible(true);return f;
    }
    private static Method method(String n,Class<?>... args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(n,args);m.setAccessible(true);return m;
    }
    @Test public void oldTimeoutCannotStopNewPlaybackRequest()throws Exception{
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        MainActivity a=activity.getActivity();
        AtomicInteger old=new AtomicInteger(),fresh=new AtomicInteger();
        inst.runOnMainSync(()->{
            try{
                Method arm=method("armPlaybackPrepareTimeout",int.class,Runnable.class);
                Method stop=method("stopPlayback");
                Field generation=field("playbackGeneration"),timeout=field("playbackPrepareTimeout");
                arm.invoke(a,generation.getInt(a),(Runnable)old::incrementAndGet);
                Runnable obsolete=(Runnable)timeout.get(a);
                stop.invoke(a);
                arm.invoke(a,generation.getInt(a),(Runnable)fresh::incrementAndGet);
                obsolete.run();
                assertEquals(0,old.get());
                ((Runnable)timeout.get(a)).run();
                assertEquals(1,fresh.get());
                stop.invoke(a);
                assertNull(timeout.get(a));
            }catch(Exception e){throw new AssertionError(e);}
        });
    }
}
