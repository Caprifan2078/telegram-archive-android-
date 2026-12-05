package org.openarchive.telegram;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.view.MotionEvent;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import java.util.Map;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SmoothChatSeekRegressionTest {
    private static Object field(MainActivity a,String name)throws Exception{
        java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void set(MainActivity a,String name,Object value)throws Exception{
        java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    @Test public void distantTimelineSeekDoesNotRebuildAccumulatedWindow()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="smooth_"+UUID.randomUUID().toString().replace("-","");
        SharedPreferences prefs=ViewerUi.appearance(ctx);
        String registry=prefs.getString("archive_registry",null),active=prefs.getString("active_archive",null);
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransaction();
            try{for(int i=1;i<=1000;i++)db.stage(sql,"QA","2026-01-01 10:15","SMOOTH_"+i,null,"");sql.setTransactionSuccessful();}
            finally{sql.endTransaction();}
            db.publishStaged(sql);db.close();
            prefs.edit().putString("archive_registry",new JSONArray().put(new JSONObject().put("key",key).put("name","Smooth QA").put("tree","")).toString()).putString("active_archive",key).commit();
            UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                UiObject2 chat=device.wait(Until.findObject(By.textContains("Smooth QA")),15000);assertNotNull(chat);chat.click();
                assertNotNull(device.wait(Until.findObject(By.text("SMOOTH_1")),15000));
                scenario.onActivity(a->{try{
                    View rail=(View)field(a,"verticalTimeline");
                    float dp=a.getResources().getDisplayMetrics().density;
                    assertTrue("Chat timeline hit target must be at least 48dp",rail.getWidth()>=Math.round(48*dp));
                    android.view.accessibility.AccessibilityNodeInfo node=rail.createAccessibilityNodeInfo();
                    assertNotNull("TalkBack must expose the absolute timeline range",node.getRangeInfo());
                    assertEquals(1000f,node.getRangeInfo().getMax(),0f);
                    node.recycle();
                    int before=(int)field(a,"loadToken");
                    long t=android.os.SystemClock.uptimeMillis();
                    MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,rail.getWidth()/2f,rail.getHeight()/2f,0);
                    MotionEvent cancel=MotionEvent.obtain(t,t+20,MotionEvent.ACTION_CANCEL,rail.getWidth()/2f,rail.getHeight()/2f,0);
                    try{
                        rail.dispatchTouchEvent(down);
                        assertEquals(View.VISIBLE,((View)field(a,"chatFastLabel")).getVisibility());
                        assertEquals(before,field(a,"loadToken"));
                        rail.dispatchTouchEvent(cancel);
                        assertEquals(View.GONE,((View)field(a,"chatFastLabel")).getVisibility());
                        assertEquals("Cancelled drag must not seek",before,field(a,"loadToken"));
                    }finally{down.recycle();cancel.recycle();}
                }catch(Exception e){throw new AssertionError(e);}});
                device.executeShellCommand("screencap -p /sdcard/Download/qa211-chat-rail.png");
                scenario.onActivity(a->{try{
                    // Simulate a previously accumulated history window. The actual scrubber
                    // receives touch events and must issue a single bounded page request.
                    set(a,"autoLoaded",400);
                    View bar=(View)field(a,"verticalTimeline");
                    assertTrue(bar.isShown());assertTrue(bar.getHeight()>0);
                    int[] xy=new int[2];bar.getLocationOnScreen(xy);
                    long t=android.os.SystemClock.uptimeMillis();
                    int before=(int)field(a,"loadToken");
                    MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,bar.getWidth()/2f,bar.getHeight()*.1f,0);
                    MotionEvent move=MotionEvent.obtain(t,t+10,MotionEvent.ACTION_MOVE,bar.getWidth()/2f,bar.getHeight()*.92f,0);
                    MotionEvent up=MotionEvent.obtain(t,t+20,MotionEvent.ACTION_UP,bar.getWidth()/2f,bar.getHeight()*.92f,0);
                    try{bar.dispatchTouchEvent(down);bar.dispatchTouchEvent(move);assertEquals(before,field(a,"loadToken"));bar.dispatchTouchEvent(up);}
                    finally{down.recycle();move.recycle();up.recycle();}
                    assertEquals(40,field(a,"autoLoaded"));
                }catch(Exception e){throw new AssertionError(e);}});
                device.waitForIdle();
                long deadline=android.os.SystemClock.elapsedRealtime()+15000;
                final boolean[] ready={false};
                while(!ready[0]&&android.os.SystemClock.elapsedRealtime()<deadline){
                    scenario.onActivity(a->{try{
                        int offset=(int)field(a,"chatOffset");
                        Map<?,?> rows=(Map<?,?>)field(a,"renderedMessageViews");
                        if(offset>850&&rows.containsKey((long)offset+1)&&!(boolean)field(a,"loadingMore")){
                            assertTrue("Seek rebuilt too many rows",rows.size()<=40);
                            assertTrue("Seek should retain target",rows.size()>0);ready[0]=true;
                        }
                    }catch(Exception e){throw new AssertionError(e);}});
                    if(!ready[0])android.os.SystemClock.sleep(100);
                }
                assertTrue("Distant page did not load",ready[0]);
                final int[] seekOffset={0};
                final View[] anchor={null};
                scenario.onActivity(a->{try{
                    seekOffset[0]=(int)field(a,"chatOffset");
                    Map<?,?> rows=(Map<?,?>)field(a,"renderedMessageViews");
                    anchor[0]=(View)rows.get((long)seekOffset[0]+1);
                    android.widget.ScrollView scroll=(android.widget.ScrollView)field(a,"scroll");
                    assertEquals(0,scroll.getScrollY());
                    int[] xy=new int[2];scroll.getLocationOnScreen(xy);
                    int x=xy[0]+scroll.getWidth()/2,y=xy[1]+scroll.getHeight()/4;
                    // Real swipe is injected below, off the UI thread.
                }catch(Exception e){throw new AssertionError(e);}});
                final int[] bounds=new int[4];
                scenario.onActivity(a->{try{
                    View scroll=(View)field(a,"scroll");int[] xy=new int[2];scroll.getLocationOnScreen(xy);
                    bounds[0]=xy[0]+scroll.getWidth()/2;bounds[1]=xy[1]+scroll.getHeight()/4;
                    bounds[2]=bounds[0];bounds[3]=xy[1]+scroll.getHeight()*3/4;
                }catch(Exception e){throw new AssertionError(e);}});
                assertTrue(device.swipe(bounds[0],bounds[1],bounds[2],bounds[3],22));
                long until=android.os.SystemClock.elapsedRealtime()+15000;
                boolean[] prepended={false};
                while(!prepended[0]&&android.os.SystemClock.elapsedRealtime()<until){
                    scenario.onActivity(a->{try{
                        int offset=(int)field(a,"chatOffset");
                        Map<?,?> rows=(Map<?,?>)field(a,"renderedMessageViews");
                        if(offset==seekOffset[0]-40&&!(boolean)field(a,"loadingMore")){
                            assertSame("Visible message must not be recreated",anchor[0],rows.get((long)seekOffset[0]+1));
                            assertTrue("Earlier history missing",rows.containsKey((long)offset+1));
                            assertTrue("No duplicates or lost rows",rows.size()==80);
                            prepended[0]=true;
                        }
                    }catch(Exception e){throw new AssertionError(e);}});
                    if(!prepended[0])android.os.SystemClock.sleep(100);
                }
                assertTrue("Swiping up the history after distant scrubber seek must load earlier messages",prepended[0]);
            }
        }finally{
            db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));
            SharedPreferences.Editor e=prefs.edit();if(registry==null)e.remove("archive_registry");else e.putString("archive_registry",registry);if(active==null)e.remove("active_archive");else e.putString("active_archive",active);
            e.remove("read_id_"+key).remove("read_top_"+key).remove("read_offset_"+key).commit();
        }
    }

    @Test public void visibleDateAndNearbyContextKeepExistingRows()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="date_"+UUID.randomUUID().toString().replace("-","");
        SharedPreferences prefs=ViewerUi.appearance(ctx);
        String registry=prefs.getString("archive_registry",null),active=prefs.getString("active_archive",null);
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransaction();
            try{for(int i=1;i<=38;i++)db.stage(sql,"QA",i<=10?"2026-01-01 10:15":"2026-01-02 10:15","DATE_"+i,null,"");sql.setTransactionSuccessful();}
            finally{sql.endTransaction();}
            db.publishStaged(sql);db.close();
            prefs.edit().putString("archive_registry",new JSONArray().put(new JSONObject().put("key",key).put("name","Date QA").put("tree","")).toString()).putString("active_archive",key).commit();
            UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                UiObject2 chat=device.wait(Until.findObject(By.textContains("Date QA")),15000);assertNotNull(chat);chat.click();
                assertNotNull(device.wait(Until.findObject(By.text("DATE_1")),15000));
                final View[] target={null};final int[] token={0};
                scenario.onActivity(a->{try{
                    Map<?,?> rows=(Map<?,?>)field(a,"renderedMessageViews");
                    target[0]=(View)rows.get(2L);assertNotNull(target[0]);
                    token[0]=(int)field(a,"loadToken");
                    java.lang.reflect.Method jump=MainActivity.class.getDeclaredMethod("jump",long.class,String.class);
                    jump.setAccessible(true);jump.invoke(a,2L,"");
                }catch(Exception e){throw new AssertionError(e);}});
                device.waitForIdle();
                scenario.onActivity(a->{try{
                    assertEquals("Nearby context must not reload the page",token[0],field(a,"loadToken"));
                    assertEquals(2L,field(a,"lastAppliedJumpId"));
                    Map<?,?> rows=(Map<?,?>)field(a,"renderedMessageViews");
                    assertSame(target[0],rows.get(2L));
                    android.widget.ScrollView scroll=(android.widget.ScrollView)field(a,"scroll");
                    View row=(View)rows.get(12L);assertNotNull(row);
                    scroll.scrollTo(0,row.getTop());
                }catch(Exception e){throw new AssertionError(e);}});
                assertNotNull("Scrolling down must show the exact archive day",device.wait(Until.findObject(By.text("2 января 2026, пятница")),2500));
                scenario.onActivity(a->{try{
                    android.widget.ScrollView scroll=(android.widget.ScrollView)field(a,"scroll");
                    scroll.scrollTo(0,0);
                }catch(Exception e){throw new AssertionError(e);}});
                assertNotNull("Scrolling up must update the day",device.wait(Until.findObject(By.text("1 января 2026, четверг")),2500));
                android.os.SystemClock.sleep(2200);
                scenario.onActivity(a->{try{
                    assertEquals(View.GONE,((View)field(a,"chatDateBadge")).getVisibility());
                }catch(Exception e){throw new AssertionError(e);}});
            }
        }finally{
            db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));
            SharedPreferences.Editor e=prefs.edit();if(registry==null)e.remove("archive_registry");else e.putString("archive_registry",registry);if(active==null)e.remove("active_archive");else e.putString("active_archive",active);
            e.remove("read_id_"+key).remove("read_top_"+key).remove("read_offset_"+key).commit();
        }
    }
}
