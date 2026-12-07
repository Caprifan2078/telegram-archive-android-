package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercise the actual inline control, not just its pure Java state machine. */
public final class InlineSpeechCancellationTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private static Runnable pending(InlineTranscriptView view){
        try{
            Field d=InlineTranscriptView.class.getDeclaredField("deadline");
            d.setAccessible(true);
            Field p=SpeechRequestDeadline.class.getDeclaredField("pending");
            p.setAccessible(true);
            return (Runnable)p.get(d.get(view));
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static TextView control(InlineTranscriptView view){
        return (TextView)((ViewGroup)view.getChildAt(0)).getChildAt(0);
    }

    @Test public void downloadPromptOffersSettingsWithoutStartingRecognition()throws Exception{
        assertFalse("Clean emulator required",SpeechModelFiles.directory(target.getNoBackupFilesDir(),SpeechModelFiles.TINY).exists());
        java.util.concurrent.atomic.AtomicInteger resolves=new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger advanced=new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicBoolean settingsDestination=new java.util.concurrent.atomic.AtomicBoolean();
        try(SpeechSettingsStore settings=new SpeechSettingsStore(target);
            ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            SpeechSettingsStore.Snapshot original=settings.read();
            try{
                settings.setModel("tiny");settings.setLanguage("ru");
                AtomicReference<InlineTranscriptView> view=new AtomicReference<>();
                String key=TranscriptStore.identity("qa277",UUID.randomUUID().toString());
                scenario.onActivity(a->{
                    InlineTranscriptView v=new InlineTranscriptView(a,key,
                        (ok,fail)->resolves.incrementAndGet(),(origin,settingsOpen)->{
                            advanced.incrementAndGet();settingsDestination.set(settingsOpen);assertSame(view.get(),origin);
                        },
                        0xffffffff,0xffbbbbbb,0xff99ccff,true);
                    view.set(v);
                    ViewGroup root=a.findViewById(android.R.id.content);
                    root.addView(v,new ViewGroup.LayoutParams(-1,-2));
                    control(v).performClick();
                });
                UiObject2 choice=device.wait(Until.findObject(By.res("android","button3").text("Настройки")),15000);
                assertNotNull("Settings must be accessible before downloading",choice);
                choice.click();
                device.waitForIdle();
                scenario.onActivity(a->{
                    assertEquals(1,advanced.get());assertTrue("Request direct settings",settingsDestination.get());
                    assertEquals(0,resolves.get());
                    assertNull(pending(view.get()));
                    assertEquals("Расшифровать звук локально",control(view.get()).getContentDescription().toString());
                    ((ViewGroup)view.get().getParent()).removeView(view.get());
                });
                try(TranscriptStore store=new TranscriptStore(target)){assertNull(store.get(key));}
                assertFalse(SpeechModelFiles.directory(target.getNoBackupFilesDir(),SpeechModelFiles.TINY).exists());
            }finally{
                settings.setModel(original.model);settings.setLanguage(original.language);
            }
        }
    }

    @Test public void cancelAndDetachClearDeadlineAndIgnoreLateResolverCallbacks()throws Exception{
        assertFalse("Clean emulator required; never modify installed weights",
            SpeechModelFiles.directory(target.getNoBackupFilesDir(),SpeechModelFiles.TINY).exists());
        try(SpeechSettingsStore settings=new SpeechSettingsStore(target);
            ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            SpeechSettingsStore.Snapshot original=settings.read();
            try{
                settings.setModel("tiny");settings.setLanguage("ru");
                for(int attempt=0;attempt<2;attempt++){
                    final boolean detach=attempt==1;
                    AtomicReference<InlineTranscriptView> view=new AtomicReference<>();
                    AtomicReference<Consumer<Uri>> success=new AtomicReference<>();
                    AtomicReference<Runnable> missing=new AtomicReference<>();
                    CountDownLatch resolving=new CountDownLatch(1);
                    String key=TranscriptStore.identity("qa276",UUID.randomUUID().toString());
                    scenario.onActivity(a->{
                        InlineTranscriptView v=new InlineTranscriptView(a,key,(ok,fail)->{
                            success.set(ok);missing.set(fail);resolving.countDown();
                        },()->{},0xffffffff,0xffbbbbbb,0xff99ccff,true);
                        view.set(v);
                        ViewGroup root=a.findViewById(android.R.id.content);
                        root.addView(v,new ViewGroup.LayoutParams(-1,-2));
                        control(v).performClick();
                    });
                    UiObject2 download=device.wait(Until.findObject(By.res("android","button1").text("Скачать")),15000);
                    assertNotNull("Explicit model download consent",download);
                    download.click();
                    assertTrue("Resolver must begin without a service connection",resolving.await(10,TimeUnit.SECONDS));
                    scenario.onActivity(a->{
                        InlineTranscriptView v=view.get();
                        Runnable stale=pending(v);
                        assertNotNull("Resolving phase must have a deadline",stale);
                        assertEquals("Отменить распознавание",control(v).getContentDescription().toString());
                        if(detach)((ViewGroup)v.getParent()).removeView(v);
                        else control(v).performClick();
                        assertNull("Cancelled/detached view must release deadline immediately",pending(v));
                        assertEquals("Расшифровать звук локально",control(v).getContentDescription().toString());
                        // A provider can return after cancellation; even an already dequeued
                        // timer must not alter the idle control or begin a new operation.
                        stale.run();
                        success.get().accept(null);
                        missing.get().run();
                        assertNull(pending(v));
                        assertEquals("Расшифровать звук локально",control(v).getContentDescription().toString());
                        if(!detach)((ViewGroup)v.getParent()).removeView(v);
                    });
                    try(TranscriptStore store=new TranscriptStore(target)){assertNull(store.get(key));}
                    assertFalse(SpeechModelFiles.directory(target.getNoBackupFilesDir(),SpeechModelFiles.TINY).exists());
                }
            }finally{
                settings.setModel(original.model);settings.setLanguage(original.language);
            }
        }
    }
}
