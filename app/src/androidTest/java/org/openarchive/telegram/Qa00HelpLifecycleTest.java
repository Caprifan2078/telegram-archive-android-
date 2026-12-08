package org.openarchive.telegram;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Rect;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import static org.junit.Assert.*;

/** User-facing help navigation on a disposable synthetic chat. */
@RunWith(AndroidJUnit4.class)
public class Qa00HelpLifecycleTest {
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private void tap(String text){
        UiObject2 v=device.wait(Until.findObject(By.textContains(text)),15000);
        assertNotNull("Missing control "+text,v);v.click();device.waitForIdle();
    }
    private void shown(String text){assertNotNull("Missing "+text,device.wait(Until.findObject(By.textContains(text)),15000));}
    private void scrollDrawerToHelp()throws Exception{
        // Wait for the actual new window, not simply the previous action-sheet
        // click's accessibility idle. A moving or partially visible target can
        // otherwise send the tap into the drawer scrim.
        try{
            assertNotNull("Tools drawer did not open",
                device.wait(Until.findObject(By.desc("Меню инструментов")),15000));
            long deadline=android.os.SystemClock.uptimeMillis()+20000;
            boolean requestedExpansion=false;
            int scrolls=0;
            while(android.os.SystemClock.uptimeMillis()<deadline){
                try{
                    UiObject2 scroll=device.findObject(By.desc("Меню инструментов"));
                    if(scroll==null){android.os.SystemClock.sleep(100);continue;}
                    Rect area=scroll.getVisibleBounds();
                    if(area.width()<80||area.height()<100){android.os.SystemClock.sleep(100);continue;}
                    UiObject2 item=device.findObject(By.descStartsWith("Помощь и инструкция."));
                    if(item!=null&&fullyInside(item.getVisibleBounds(),area)){
                        item.click();device.waitForIdle();
                        return;
                    }
                    UiObject2 closed=device.findObject(By.desc("Развернуть Помощь и диагностика"));
                    if(!requestedExpansion&&closed!=null&&fullyInside(closed.getVisibleBounds(),area)){
                        closed.click();requestedExpansion=true;
                        assertNotNull("Help group did not expand",
                            device.wait(Until.findObject(By.desc("Свернуть Помощь и диагностика")),5000));
                        device.waitForIdle();continue;
                    }
                    if(scrolls>=10)break;
                    // Scroll only inside the drawer itself, never the scrim.
                    device.swipe(area.centerX(),area.bottom-area.height()/4,
                        area.centerX(),area.top+area.height()/4,25);
                    scrolls++;device.waitForIdle();
                }catch(androidx.test.uiautomator.StaleObjectException stale){
                    android.os.SystemClock.sleep(100);
                }
            }
            fail("Help entry unavailable in drawer");
        }catch(AssertionError failure){
            // Preserve real synthetic UI evidence, never bypass a failed action.
            try{
                device.executeShellCommand("screencap -p /sdcard/Download/qa338-help-failure.png");
                device.executeShellCommand("uiautomator dump /sdcard/Download/qa338-help-failure.xml");
            }catch(java.io.IOException diagnostic){failure.addSuppressed(diagnostic);}
            throw failure;
        }
    }
    private static boolean fullyInside(Rect target,Rect container){
        return target.width()>=40&&target.height()>=32&&container.contains(target);
    }
    @Test public void recreationKeepsHelpChapterAndReturnToOriginalChat()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qahelp_"+UUID.randomUUID().toString().replace("-","");
        String prefsName=new ComponentName(ctx,MainActivity.class).getShortClassName();
        if(prefsName.startsWith("."))prefsName=prefsName.substring(1);
        SharedPreferences prefs=ctx.getSharedPreferences(prefsName,Context.MODE_PRIVATE);
        boolean hadRegistry=prefs.contains("archive_registry"),hadActive=prefs.contains("active_archive");
        String registry=prefs.getString("archive_registry","[]"),active=prefs.getString("active_archive","default");
        try{
            MessageDb db=new MessageDb(ctx,key);
            try{SQLiteDatabase sql=db.getWritableDatabase();db.stage(sql,"Synthetic","2026-01-01 12:00","QA help message",null,"");db.publishStaged(sql);}
            finally{db.close();}
            JSONArray chats=new JSONArray().put(new JSONObject().put("key",key).put("name","QA Help Lifecycle").put("tree",""));
            assertTrue(prefs.edit().putString("archive_registry",chats.toString()).putString("active_archive",key).commit());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                tap("QA Help Lifecycle");shown("QA help message");
                tap("⋯");tap("Все инструменты");scrollDrawerToHelp();shown("СПРАВОЧНИК");
                tap("Первые шаги");tap("Быстрый старт: первые три шага");shown("ИНСТРУКЦИЯ");
                scenario.recreate();device.waitForIdle();shown("ИНСТРУКЦИЯ");
                device.pressBack();device.waitForIdle();shown("РАЗДЕЛ");
                device.pressBack();device.waitForIdle();shown("СПРАВОЧНИК");
                device.pressBack();device.waitForIdle();shown("QA Help Lifecycle");shown("QA help message");
            }
        }finally{
            ctx.deleteDatabase("telegram_"+key+".db");SharedPreferences.Editor edit=prefs.edit();
            if(hadRegistry)edit.putString("archive_registry",registry);else edit.remove("archive_registry");
            if(hadActive)edit.putString("active_archive",active);else edit.remove("active_archive");
            edit.remove("read_offset_"+key).remove("read_id_"+key).remove("read_top_"+key).remove("pinned_chat_"+key);
            assertTrue(edit.commit());
        }
    }
}
