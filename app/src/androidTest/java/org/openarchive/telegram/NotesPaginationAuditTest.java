package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** All historical notes must remain reachable, including equal creation timestamps. */
@RunWith(AndroidJUnit4.class)
public final class NotesPaginationAuditTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private final UiDevice device=UiDevice.getInstance(inst);
    private void click(BySelector selector){
        long deadline=SystemClock.uptimeMillis()+10000;
        androidx.test.uiautomator.StaleObjectException stale=null;
        while(SystemClock.uptimeMillis()<deadline){
            UiObject2 object=device.wait(Until.findObject(selector),1000);
            if(object==null)continue;
            try{
                if(!object.isEnabled()){SystemClock.sleep(100);continue;}
                object.click();
                return;
            }catch(androidx.test.uiautomator.StaleObjectException changed){
                stale=changed;
                SystemClock.sleep(100);
            }
        }
        if(stale!=null)throw new AssertionError("Element kept changing while clicking "+selector,stale);
        fail("Missing or disabled "+selector);
    }
    private void showNotes(MainActivity a){
        try{
            Method m=MainActivity.class.getDeclaredMethod("renderSaved");m.setAccessible(true);m.invoke(a);
        }catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void notesBeyondLegacyLimitRemainReachableAndPageSurvivesRecreation()throws Exception{
        Context ctx=inst.getTargetContext();SavedStore store=new SavedStore(ctx);
        ArrayList<Long> ids=new ArrayList<>();String prefix="QA pagination "+UUID.randomUUID()+" ";
        int base=store.count();
        try{
            for(int i=0;i<231;i++)ids.add(store.addRestored(Long.MAX_VALUE-100,prefix+i,null,null,null,null,-1));
            assertEquals(base+231,store.count());
            HashSet<Long> seen=new HashSet<>();
            for(int offset=0;offset<231;offset+=50){
                List<SavedStore.Note> page=store.page(offset,50);
                for(SavedStore.Note n:page){
                    if(!n.body.startsWith(prefix))continue;
                    assertTrue("Duplicate across page boundary",seen.add(n.id));
                }
                assertEquals(ids.get(230-offset).longValue(),page.get(0).id);
            }
            assertEquals(new HashSet<>(ids),seen);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(this::showNotes);
                for(int i=0;i<4;i++)click(By.desc("Более старые заметки"));
                assertNotNull("Oldest fixture page missing",device.wait(Until.findObject(By.text(prefix+30)),10000));
                scenario.recreate();
                assertNotNull("Page lost after recreation",device.wait(Until.findObject(By.text(prefix+30)),10000));
                click(By.desc("Более новые заметки"));
                assertNotNull(device.wait(Until.findObject(By.text(prefix+80)),10000));
            }
        }finally{
            for(Long id:ids)store.delete(id);
            store.close();
        }
    }
}
