package org.openarchive.telegram;

import android.app.Instrumentation;
import android.database.sqlite.SQLiteDatabase;
import android.view.MotionEvent;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Fast scrubber must jump across unloaded media, not just already loaded thumbnails. */
@RunWith(AndroidJUnit4.class)
public final class MediaFastScrollRegressionTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private Object get(MainActivity a,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private void put(MainActivity a,String name,Object value)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    private void method(MainActivity a,String name,Class<?>[] types,Object...args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,types);
        m.setAccessible(true);m.invoke(a,args);
    }
    private void waitFor(MainActivity a,String name,int expected)throws Exception{
        long deadline=System.currentTimeMillis()+25000;
        while(System.currentTimeMillis()<deadline){
            inst.waitForIdleSync();
            if((int)get(a,name)>=expected)return;
            Thread.sleep(140);
        }
        fail(name+" never reached "+expected+"; actual "+get(a,name));
    }
    private void waitForNewGallery(MainActivity a,int total)throws Exception{
        long deadline=System.currentTimeMillis()+25000;
        while(System.currentTimeMillis()<deadline){
            inst.waitForIdleSync();
            if((int)get(a,"mediaTotal")==total&&
                (int)get(a,"mediaWindowStart")==0&&(int)get(a,"mediaLoaded")>=30)return;
            Thread.sleep(140);
        }
        fail("Gallery did not reset and load "+total+" items");
    }
    @Test public void fractionMathClampsEndpointsAndRejectsInvalidValues(){
        assertEquals(0,MediaFastScroller.indexForFraction(-.2f,200));
        assertEquals(0,MediaFastScroller.indexForFraction(Float.NaN,200));
        assertEquals(199,MediaFastScroller.indexForFraction(1.4f,200));
        assertEquals(100,MediaFastScroller.indexForFraction(.5025f,200));
        assertEquals(0,MediaFastScroller.indexForFraction(.8f,0));
        assertEquals(0,MediaFastScroller.indexForFraction(.8f,1));
        assertEquals(1f,MediaFastScroller.fractionForIndex(199,200),.00001f);
    }
    @Test public void reopeningGalleryRestoresSourceOffsetRatherThanJumpingToFirstPhoto()throws Exception{
        MainActivity a=rule.getActivity();
        String key="restoremedia"+UUID.randomUUID().toString().replace("-","");
        MessageDb synthetic=new MessageDb(a,key);
        Object oldDb=get(a,"db"),oldHome=get(a,"home"),
            oldScreen=get(a,"screen"),oldKind=get(a,"mediaKind"),
            oldKey=get(a,"activeKey"),oldOffset=get(a,"mediaOffset");
        try{
            SQLiteDatabase sql=synthetic.getWritableDatabase();
            for(int i=0;i<100;i++){
                long id=synthetic.stage(sql,"QA","2026-11-25 08:00",
                    "Restorable photo "+i,null,"");
                synthetic.stageAttachment(sql,id,"photos/"+i+".jpg","image");
            }
            synthetic.publishStaged(sql);
            inst.runOnMainSync(()->{
                try{
                    put(a,"db",synthetic);put(a,"activeKey",key);
                    put(a,"home",false);put(a,"screen","media");
                    put(a,"mediaKind","image");put(a,"mediaOffset",65);
                    method(a,"showPage",new Class<?>[0]);
                }catch(Exception error){throw new AssertionError(error);}
            });
            waitFor(a,"mediaLoaded",95);
            inst.runOnMainSync(()->{
                try{
                    int start=(int)get(a,"mediaWindowStart");
                    int end=(int)get(a,"mediaLoaded");
                    assertTrue("Restored media must include the old 66th file: "+
                        start+"–"+end,start<=65&&end>65);
                    assertTrue("Gallery unexpectedly jumped back to its first page",
                        start>=35);
                    assertEquals(100,get(a,"mediaTotal"));
                }catch(Exception error){throw new AssertionError(error);}
            });
        }finally{
            inst.runOnMainSync(()->{
                try{
                    put(a,"db",oldDb);put(a,"home",oldHome);
                    put(a,"screen",oldScreen);put(a,"mediaKind",oldKind);
                    put(a,"activeKey",oldKey);put(a,"mediaOffset",oldOffset);
                    method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            synthetic.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }
    @Test public void everyMediaCategoryHasRealRightScrubberAndCanJumpBeyondInitialThirty()throws Exception{
        MainActivity a=rule.getActivity();
        String key="fastscroll"+UUID.randomUUID().toString().replace("-","");
        MessageDb synthetic=new MessageDb(a,key);
        Object oldDb=get(a,"db"),oldHome=get(a,"home"),oldScreen=get(a,"screen"),
            oldKind=get(a,"mediaKind"),oldKey=get(a,"activeKey");
        String[] kinds={"image","video","round","voice","audio","file","gif","sticker"};
        try{
            SQLiteDatabase writable=synthetic.getWritableDatabase();
            for(int k=0;k<kinds.length;k++){
                for(int i=0;i<78;i++){
                    long id=synthetic.stage(writable,"QA",String.format(java.util.Locale.ROOT,
                        "2026-11-%02d 11:00:00",1+(i%25)),"Тестовое медиа "+k+":"+i,null,"");
                    synthetic.stageAttachment(writable,id,kinds[k]+"/"+i+
                        ("image".equals(kinds[k])?".jpg":".ogg"),kinds[k]);
                }
            }
            synthetic.publishStaged(writable);
            String[] filters={"image","video","round","voice","audio","file","gif","sticker","visual"};
            for(String kind:filters){
                final int expectedCount="visual".equals(kind)?156:78;
                inst.runOnMainSync(()->{
                    try{
                        put(a,"db",synthetic);put(a,"activeKey",key);
                        put(a,"home",false);put(a,"screen","media");put(a,"mediaKind",kind);
                        // The real filter tap resets the saved media position.
                        put(a,"mediaOffset",0);
                        method(a,"showPage",new Class<?>[0]);
                    }catch(Exception ex){throw new AssertionError(ex);}
                });
                waitForNewGallery(a,expectedCount);
                inst.runOnMainSync(()->{
                    try{
                        View slider=(View)get(a,"mediaFastScroller");
                        assertEquals("Fast scrubber missing for "+kind,View.VISIBLE,slider.getVisibility());
                        assertEquals(expectedCount,get(a,"mediaTotal"));
                        method(a,"jumpToMediaFraction",new Class<?>[]{float.class},.76f);
                    }catch(Exception ex){throw new AssertionError(ex);}
                });
                int expectedStart=MediaFastScroller.indexForFraction(.76f,expectedCount);
                waitFor(a,"mediaWindowStart",expectedStart-2);
                inst.runOnMainSync(()->{
                    try{
                        int start=(int)get(a,"mediaWindowStart");
                        assertTrue("Should load near the requested 76% position: "+kind,
                            Math.abs(start-expectedStart)<=1);
                        assertTrue("Keep recycled gallery bounded",((RecyclerView)get(a,"mediaRecycler")).getAdapter().getItemCount()<70);
                    }catch(Exception ex){throw new AssertionError(ex);}
                });
            }
        }finally{
            inst.runOnMainSync(()->{
                try{
                    put(a,"db",oldDb);put(a,"activeKey",oldKey);
                    put(a,"home",oldHome);put(a,"screen",oldScreen);
                    put(a,"mediaKind",oldKind);method(a,"showPage",new Class<?>[0]);
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            synthetic.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }

    @Test public void completeSmallGalleryHidesRailAndLargeFilterRetainsAbsoluteSeek()throws Exception{
        MainActivity a=rule.getActivity();
        String key="railviewport"+UUID.randomUUID().toString().replace("-","");
        MessageDb synthetic=new MessageDb(a,key);
        String[] fields={"db","folder","activeKey","home","screen","mediaKind","mediaOffset","mediaColumns"};
        java.util.Map<String,Object> before=new java.util.LinkedHashMap<>();
        android.content.SharedPreferences pref=a.getPreferences(android.content.Context.MODE_PRIVATE);
        boolean hadGrid=pref.contains("gallery_grid_image"),oldGrid=pref.getBoolean("gallery_grid_image",true);
        try{
            SQLiteDatabase sql=synthetic.getWritableDatabase();
            for(int i=0;i<83;i++){
                long id=synthetic.stage(sql,"QA","2026-12-01 09:00","Fixture "+i,null,"");
                synthetic.stageAttachment(sql,id,"fixture/"+i+(i<3?".jpg":".mp4"),i<3?"image":"video");
            }
            synthetic.publishStaged(sql);
            inst.runOnMainSync(()->{
                try{
                    for(String field:fields)before.put(field,get(a,field));
                    pref.edit().putBoolean("gallery_grid_image",true).apply();
                    put(a,"db",synthetic);put(a,"folder",null);put(a,"activeKey",key);
                    put(a,"home",false);put(a,"screen","media");put(a,"mediaColumns",3);
                }catch(Exception e){throw new AssertionError(e);}
            });
            for(String kind:new String[]{"image","video","image"}){
                int expected="image".equals(kind)?3:80;
                inst.runOnMainSync(()->{
                    try{
                        put(a,"mediaKind",kind);put(a,"mediaOffset",0);
                        method(a,"showPage",new Class<?>[0]);
                    }catch(Exception e){throw new AssertionError(e);}
                });
                long deadline=android.os.SystemClock.uptimeMillis()+15000;
                java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
                do{
                    inst.waitForIdleSync();
                    inst.runOnMainSync(()->{
                        try{
                            RecyclerView gallery=(RecyclerView)get(a,"mediaRecycler");
                            View rail=(View)get(a,"mediaFastScroller");
                            if((int)get(a,"mediaTotal")!=expected||(int)get(a,"mediaLoaded")<Math.min(30,expected)||
                                gallery.isLayoutRequested()||gallery.getChildCount()==0||gallery.getHeight()<=0)return;
                            if(expected==3){
                                if(gallery.canScrollVertically(-1)||gallery.canScrollVertically(1))return;
                                ready.set(rail.getVisibility()==View.GONE);
                            }else ready.set(rail.getVisibility()==View.VISIBLE);
                        }catch(Exception e){throw new AssertionError(e);}
                    });
                    if(ready.get())break;
                    android.os.SystemClock.sleep(80);
                }while(android.os.SystemClock.uptimeMillis()<deadline);
                assertTrue("Measured gallery did not have expected rail state for "+kind,ready.get());
                androidx.test.uiautomator.UiDevice.getInstance(inst).executeShellCommand(
                    "screencap -p /sdcard/Download/qa-gallery-rail-"+kind+".png");
                if(expected==80){
                    inst.runOnMainSync(()->{try{method(a,"jumpToMediaFraction",new Class<?>[]{float.class},.80f);}
                        catch(Exception e){throw new AssertionError(e);}});
                    waitFor(a,"mediaWindowStart",60);
                }
            }
        }finally{
            inst.runOnMainSync(()->{
                try{
                    android.content.SharedPreferences.Editor edit=pref.edit();
                    if(hadGrid)edit.putBoolean("gallery_grid_image",oldGrid);else edit.remove("gallery_grid_image");
                    edit.apply();
                    for(java.util.Map.Entry<String,Object> entry:before.entrySet())put(a,entry.getKey(),entry.getValue());
                    if(!before.isEmpty())method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            CountDownLatch done=new CountDownLatch(1);
            ((ExecutorService)get(a,"worker")).execute(done::countDown);
            assertTrue(done.await(20,TimeUnit.SECONDS));inst.waitForIdleSync();
            synthetic.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }

    @Test public void cancelRestoresVisibleOffsetAndClearsDragWithoutSeeking(){
        inst.runOnMainSync(()->{
            MainActivity a=rule.getActivity();
            android.widget.FrameLayout parent=new android.widget.FrameLayout(a);
            MediaFastScroller slider=new MediaFastScroller(a);
            parent.addView(slider,new android.widget.FrameLayout.LayoutParams(100,800));
            slider.layout(0,0,100,800);
            java.util.concurrent.atomic.AtomicInteger seeks=new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicBoolean dragging=new java.util.concurrent.atomic.AtomicBoolean();
            slider.setOnSeek(f->seeks.incrementAndGet());
            slider.setOnDrag((index,active)->dragging.set(active));
            slider.setProgress(20,100);
            long now=android.os.SystemClock.uptimeMillis();
            MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,50,700,0);
            MotionEvent cancel=MotionEvent.obtain(now,now+1,MotionEvent.ACTION_CANCEL,50,700,0);
            try{
                assertTrue(slider.onTouchEvent(down));
                assertTrue(dragging.get());
                assertTrue(slider.onTouchEvent(cancel));
                assertFalse(dragging.get());
                assertEquals(0,seeks.get());
                assertTrue(slider.getContentDescription().toString().contains("21 из 100"));
                android.view.accessibility.AccessibilityNodeInfo info=android.view.accessibility.AccessibilityNodeInfo.obtain();
                try{
                    slider.onInitializeAccessibilityNodeInfo(info);
                    assertNotNull(info.getRangeInfo());
                    assertEquals(21f,info.getRangeInfo().getCurrent(),.001f);
                }finally{info.recycle();}
            }finally{down.recycle();cancel.recycle();}
        });
    }

    @Test public void accessibilityCanSeekAbsoluteFileAndMoveByPage(){
        inst.runOnMainSync(()->{
            MediaFastScroller slider=new MediaFastScroller(rule.getActivity());
            java.util.concurrent.atomic.AtomicReference<Float> seek=new java.util.concurrent.atomic.AtomicReference<>();
            slider.setOnSeek(seek::set);
            slider.setProgress(10,100);
            android.os.Bundle args=new android.os.Bundle();
            args.putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,76f);
            assertTrue(slider.performAccessibilityAction(
                android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),args));
            assertEquals(75f/99f,seek.get(),.0001f);
            slider.setProgress(75,100);
            assertTrue(slider.performAccessibilityAction(
                android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,null));
            assertEquals(45f/99f,seek.get(),.0001f);
            slider.setProgress(0,1);seek.set(null);
            assertFalse(slider.performAccessibilityAction(
                android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,null));
            assertNull(seek.get());
        });
    }
}
