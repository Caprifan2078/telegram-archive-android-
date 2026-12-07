package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.util.LruCache;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Controls only scheduling; actual Activity preview methods execute normally. */
@RunWith(AndroidJUnit4.class)
public final class PreviewReuseRegressionTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static Object get(MainActivity a,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void put(MainActivity a,String name,Object value)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    private static void invoke(MainActivity a,String name,Class<?>[] types,Object...args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);m.invoke(a,args);
    }
    private static void hold(CountDownLatch entered,CountDownLatch release){
        entered.countDown();
        try{if(!release.await(20,TimeUnit.SECONDS))throw new AssertionError("Worker gate timed out");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    @Test public void recycledDurationAndPrefetchedThumbnailAvoidRedundantSourceReads()throws Exception{
        MainActivity a=rule.getActivity();
        List<String> reads=Collections.synchronizedList(new ArrayList<>());
        DocumentFolder source=new DocumentFolder(a.getContentResolver(),a.getCacheDir()){
            @Override synchronized Uri resolve(String path){reads.add(path);return null;}
        };
        Object original=get(a,"folder");
        ExecutorService worker=(ExecutorService)get(a,"mediaWorker");
        @SuppressWarnings("unchecked") LruCache<String,Bitmap> thumbs=(LruCache<String,Bitmap>)get(a,"thumbs");
        String prefix="reuse-"+UUID.randomUUID();
        String old=prefix+"-old.mp4",current=prefix+"-current.mp4",photo=prefix+".jpg";
        CountDownLatch entered=new CountDownLatch(2),release=new CountDownLatch(1);
        CountDownLatch drained=new CountDownLatch(2),finish=new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<TextView> label=new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<ImageView> image=new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<String> key=new java.util.concurrent.atomic.AtomicReference<>();
        Bitmap bitmap=Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(android.graphics.Color.RED);
        try{
            worker.execute(()->hold(entered,release));worker.execute(()->hold(entered,release));
            assertTrue("Both preview workers must be held",entered.await(10,TimeUnit.SECONDS));
            inst.runOnMainSync(()->{
                try{
                    put(a,"folder",source);
                    TextView text=new TextView(a);label.set(text);
                    invoke(a,"loadDuration",new Class<?>[]{String.class,TextView.class,String.class},old,text,"old:");
                    invoke(a,"loadDuration",new Class<?>[]{String.class,TextView.class,String.class},current,text,"new:");
                    ImageView preview=new ImageView(a);image.set(preview);
                    invoke(a,"loadThumbnail",new Class<?>[]{String.class,String.class,ImageView.class},photo,"image",preview);
                    String cacheKey=MediaPreviewWork.cacheKey((String)get(a,"activeKey"),
                        source.uriFor(source.rootId()).toString(),photo,"image",270);
                    key.set(cacheKey);
                    // Model an already completed prefetch before queued visible work starts.
                    thumbs.put(cacheKey,bitmap);
                }catch(Exception e){throw new AssertionError(e);}
            });
            worker.execute(()->hold(drained,finish));worker.execute(()->hold(drained,finish));
            release.countDown();
            assertTrue("Preview queue did not drain",drained.await(15,TimeUnit.SECONDS));
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                assertEquals("Only the replacement duration can access source",Collections.singletonList(current),new ArrayList<>(reads));
                assertEquals("new:—",label.get().getText().toString());
                assertTrue(image.get().getDrawable() instanceof BitmapDrawable);
                assertSame(bitmap,((BitmapDrawable)image.get().getDrawable()).getBitmap());
                assertFalse("Shared preview was recycled",bitmap.isRecycled());
                assertSame(bitmap,thumbs.get(key.get()));
            });
        }finally{
            release.countDown();finish.countDown();
            inst.runOnMainSync(()->{
                try{put(a,"folder",original);if(key.get()!=null)thumbs.remove(key.get());}
                catch(Exception e){throw new AssertionError(e);}
            });
        }
    }
}
