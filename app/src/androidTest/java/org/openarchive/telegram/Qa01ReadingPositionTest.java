package org.openarchive.telegram;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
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
import java.util.Locale;
import java.util.UUID;
import static org.junit.Assert.*;

/** Isolated archives with distinct saved anchors; navigation uses real UI taps. */
@RunWith(AndroidJUnit4.class)
public class Qa01ReadingPositionTest {
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private static void seed(Context context,String key,String prefix){
        MessageDb db=new MessageDb(context,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransaction();
            try{
                for(int i=1;i<=100;i++)db.stage(sql,"Synthetic author","2026-01-01 12:00",
                    String.format(Locale.ROOT,"QA01_%s_%03d",prefix,i),null,"");
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
        }finally{db.close();}
    }
    private static Object field(MainActivity a,String name)throws Exception{
        java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void awaitState(ActivityScenario<MainActivity> scenario,String key,long id)throws Exception{
        long deadline=android.os.SystemClock.uptimeMillis()+15000;
        java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
        do{
            scenario.onActivity(a->{try{
                if((Boolean)field(a,"home")||!key.equals(field(a,"activeKey")))return;
                if(id<=0){ready.set(true);return;}
                if(!key.equals(field(a,"renderedReadingArchive"))||(Long)field(a,"pendingRestoreId")>0)return;
                android.view.View row=(android.view.View)((java.util.Map<?,?>)field(a,"renderedMessageViews")).get(id);
                if(row==null||row.getHeight()<=0)return;
                android.graphics.Rect visible=new android.graphics.Rect();
                if(row.getGlobalVisibleRect(visible)&&visible.height()>0)ready.set(true);
            }catch(Exception e){throw new AssertionError(e);}});
            if(ready.get())return;
            android.os.SystemClock.sleep(60);
        }while(android.os.SystemClock.uptimeMillis()<deadline);
        fail("Archive or measured anchor not visible: "+key+" / "+id);
    }
    private void tap(ActivityScenario<MainActivity> scenario,String label,String key)throws Exception{
        // Home previews update accessibility nodes asynchronously. Reacquire only
        // while reading bounds; dispatch the actual device touch exactly once.
        long deadline=android.os.SystemClock.uptimeMillis()+12000;
        android.graphics.Rect bounds=null;
        do{
            try{
                UiObject2 object=device.wait(Until.findObject(By.text(label)),1000);
                if(object!=null){
                    android.graphics.Rect found=object.getVisibleBounds();
                    if(!found.isEmpty()){bounds=found;break;}
                }
            }catch(androidx.test.uiautomator.StaleObjectException stale){
                // No touch was sent; a fresh accessibility node is safe.
            }
        }while(android.os.SystemClock.uptimeMillis()<deadline);
        assertNotNull("Cannot find stable bounds for "+label,bounds);
        assertTrue("Touch rejected: "+label,device.click(bounds.centerX(),bounds.centerY()));
        awaitState(scenario,key,-1);
    }
    private void message(ActivityScenario<MainActivity> scenario,String key,long id,String marker)throws Exception{
        awaitState(scenario,key,id);
        assertNotNull("Expected saved reading position near "+marker,
            device.wait(Until.findObject(By.textContains(marker)),15000));
    }
    @Test public void switchingChatsRestoresEachSavedAnchor()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String suffix=UUID.randomUUID().toString().replace("-","");
        String a="read_a_"+suffix,b="read_b_"+suffix;
        String name=new ComponentName(ctx,MainActivity.class).getShortClassName();
        if(name.startsWith("."))name=name.substring(1);
        SharedPreferences prefs=ctx.getSharedPreferences(name,Context.MODE_PRIVATE);
        boolean hadRegistry=prefs.contains("archive_registry"),hadActive=prefs.contains("active_archive");
        String oldRegistry=prefs.getString("archive_registry","[]"),oldActive=prefs.getString("active_archive","default");
        try{
            seed(ctx,a,"A");seed(ctx,b,"B");
            JSONArray entries=new JSONArray()
                .put(new JSONObject().put("key",a).put("name","QA01 Reading Alpha").put("tree",""))
                .put(new JSONObject().put("key",b).put("name","QA01 Reading Beta").put("tree",""));
            assertTrue(prefs.edit().putString("archive_registry",entries.toString()).putString("active_archive",a)
                .putLong("read_id_"+a,20).putInt("read_top_"+a,0)
                .putLong("read_id_"+b,75).putInt("read_top_"+b,0).commit());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                tap(scenario,"QA01 Reading Alpha",a);message(scenario,a,20,"QA01_A_020");
                assertNull("Foreign message visible in alpha",device.findObject(By.textContains("QA01_B_")));
                device.pressBack();device.waitForIdle();
                assertEquals("Beta anchor modified while reading alpha",75,prefs.getLong("read_id_"+b,-1));
                tap(scenario,"QA01 Reading Beta",b);message(scenario,b,75,"QA01_B_075");
                assertNull("Foreign message visible in beta",device.findObject(By.textContains("QA01_A_")));
                scenario.recreate();device.waitForIdle();message(scenario,b,75,"QA01_B_075");
                device.pressBack();device.waitForIdle();
                tap(scenario,"QA01 Reading Alpha",a);message(scenario,a,20,"QA01_A_020");
                device.pressBack();device.waitForIdle();
                // Block only the background worker as test setup, then use the
                // actual chat cards and Back button to queue rapid switches.
                java.util.concurrent.CountDownLatch started=new java.util.concurrent.CountDownLatch(1);
                java.util.concurrent.CountDownLatch release=new java.util.concurrent.CountDownLatch(1);
                scenario.onActivity(activity->{
                    try{
                        java.lang.reflect.Field field=MainActivity.class.getDeclaredField("worker");
                        field.setAccessible(true);
                        ((java.util.concurrent.ExecutorService)field.get(activity)).execute(()->{
                            started.countDown();
                            try{release.await(20,java.util.concurrent.TimeUnit.SECONDS);}
                            catch(InterruptedException e){Thread.currentThread().interrupt();}
                        });
                    }catch(Exception e){throw new AssertionError(e);}
                });
                assertTrue("Worker did not enter controlled delay",started.await(10,java.util.concurrent.TimeUnit.SECONDS));
                long savedBeta=prefs.getLong("read_id_"+b,-1);
                try{
                    tap(scenario,"QA01 Reading Alpha",a);
                    device.pressBack();device.waitForIdle();
                    assertEquals("Beta anchor changed during Alpha transition",savedBeta,prefs.getLong("read_id_"+b,-1));
                    tap(scenario,"QA01 Reading Beta",b);
                    // Rotate before the old Activity can resolve the saved ID.
                    // New Activity must reconstruct from the pending ID, not offset zero.
                    scenario.recreate();
                    awaitState(scenario,b,savedBeta);
                }finally{release.countDown();}
                assertTrue(savedBeta>0);
                message(scenario,b,savedBeta,String.format(Locale.ROOT,"QA01_B_%03d",savedBeta));
                assertNull("Foreign chat after rapid switching",device.findObject(By.textContains("QA01_A_")));
            }
        }finally{
            ctx.deleteDatabase("telegram_"+a+".db");ctx.deleteDatabase("telegram_"+b+".db");
            SharedPreferences.Editor edit=prefs.edit();
            if(hadRegistry)edit.putString("archive_registry",oldRegistry);else edit.remove("archive_registry");
            if(hadActive)edit.putString("active_archive",oldActive);else edit.remove("active_archive");
            for(String key:new String[]{a,b})edit.remove("read_offset_"+key).remove("read_id_"+key).remove("read_top_"+key).remove("pinned_chat_"+key);
            assertTrue(edit.commit());
        }
    }
}
