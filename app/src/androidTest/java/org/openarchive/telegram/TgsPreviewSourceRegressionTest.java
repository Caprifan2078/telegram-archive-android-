package org.openarchive.telegram;

import android.app.Instrumentation;
import android.net.Uri;
import android.widget.FrameLayout;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieComposition;
import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPOutputStream;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual Activity TGS preview requests with synthetic, distinct local source trees. */
@RunWith(AndroidJUnit4.class)
public final class TgsPreviewSourceRegressionTest {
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
    private static void block(CountDownLatch entered,CountDownLatch release){
        entered.countDown();
        try{if(!release.await(20,TimeUnit.SECONDS))throw new AssertionError("Worker gate timed out");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    private void awaitIdle(ThreadPoolExecutor worker)throws Exception{
        CountDownLatch arrived=new CountDownLatch(2),release=new CountDownLatch(1);
        try{
            worker.execute(()->block(arrived,release));worker.execute(()->block(arrived,release));
            assertTrue("Preview worker did not drain",arrived.await(15,TimeUnit.SECONDS));
            inst.waitForIdleSync();
        }finally{release.countDown();}
    }
    private void writeTgs(File f,int width)throws Exception{
        String raw;
        try(InputStream in=inst.getContext().getAssets().open("offline-sticker.tgs")){
            raw=TgsPayload.decode(in);
        }
        JSONObject json=new JSONObject(raw);json.put("w",width);json.put("h",width);
        try(GZIPOutputStream out=new GZIPOutputStream(new FileOutputStream(f))){
            out.write(json.toString().getBytes(StandardCharsets.UTF_8));
        }
    }
    private DocumentFolder counted(MainActivity a,File root,AtomicInteger calls){
        return new DocumentFolder(a.getContentResolver(),root){
            @Override synchronized Uri resolve(String path){calls.incrementAndGet();return super.resolve(path);}
        };
    }
    private FrameLayout show(MainActivity a,DocumentFolder source,String path)throws Exception{
        java.util.concurrent.atomic.AtomicReference<FrameLayout> box=new java.util.concurrent.atomic.AtomicReference<>();
        inst.runOnMainSync(()->{
            try{
                put(a,"folder",source);
                FrameLayout parent=new FrameLayout(a),target=new FrameLayout(a);
                parent.addView(target);box.set(target);
                invoke(a,"loadTgsPreview",new Class<?>[]{String.class,FrameLayout.class},path,target);
            }catch(Exception e){throw new AssertionError(e);}
        });
        return box.get();
    }
    private int width(FrameLayout box){
        AtomicInteger width=new AtomicInteger();
        inst.runOnMainSync(()->{
            assertEquals(1,box.getChildCount());
            assertTrue("Actual Lottie preview missing",box.getChildAt(0) instanceof LottieAnimationView);
            LottieComposition composition=((LottieAnimationView)box.getChildAt(0)).getComposition();
            assertNotNull(composition);width.set(composition.getBounds().width());
        });
        return width.get();
    }
    @Test public void sameRelativeStickerPathDoesNotReuseAnotherSourceComposition()throws Exception{
        MainActivity a=rule.getActivity();
        Object original=get(a,"folder");
        ThreadPoolExecutor worker=(ThreadPoolExecutor)get(a,"mediaWorker");
        File first=java.nio.file.Files.createTempDirectory(a.getCacheDir().toPath(),"tgs-source-a").toFile();
        File second=java.nio.file.Files.createTempDirectory(a.getCacheDir().toPath(),"tgs-source-b").toFile();
        String path="same-"+java.util.UUID.randomUUID()+".tgs";
        File one=new File(first,path),two=new File(second,path);
        AtomicInteger readsA=new AtomicInteger(),readsB=new AtomicInteger();
        try{
            writeTgs(one,512);writeTgs(two,256);
            DocumentFolder sourceA=counted(a,first,readsA),sourceB=counted(a,second,readsB);
            FrameLayout aBox=show(a,sourceA,path);awaitIdle(worker);
            int aWidth=width(aBox);assertTrue(aWidth>0);assertEquals(1,readsA.get());
            FrameLayout bBox=show(a,sourceB,path);awaitIdle(worker);
            int bWidth=width(bBox);assertTrue("Different source must yield different dimensions",bWidth<aWidth);
            assertTrue("Source B dimensions must match its actual sticker",Math.abs(aWidth-2*bWidth)<=2);
            assertEquals(1,readsB.get());
            FrameLayout again=show(a,sourceA,path);awaitIdle(worker);
            assertEquals(aWidth,width(again));
            assertEquals("Return to source A must hit its own cache",1,readsA.get());
        }finally{
            inst.runOnMainSync(()->{try{put(a,"folder",original);}catch(Exception e){throw new AssertionError(e);}});
            one.delete();two.delete();first.delete();second.delete();
        }
    }
    @Test public void navigatingAwayDiscardsQueuedStickerPreviewsButNotOtherMediaWork()throws Exception{
        MainActivity a=rule.getActivity();
        Object original=get(a,"folder");
        ThreadPoolExecutor worker=(ThreadPoolExecutor)get(a,"mediaWorker");
        AtomicInteger reads=new AtomicInteger(),nonPreview=new AtomicInteger();
        DocumentFolder source=new DocumentFolder(a.getContentResolver(),a.getCacheDir()){
            @Override synchronized Uri resolve(String path){reads.incrementAndGet();return null;}
        };
        CountDownLatch entered=new CountDownLatch(2),release=new CountDownLatch(1);
        List<FrameLayout> keepAlive=new ArrayList<>();
        try{
            worker.execute(()->block(entered,release));worker.execute(()->block(entered,release));
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            worker.execute(nonPreview::incrementAndGet);
            inst.runOnMainSync(()->{
                try{
                    put(a,"folder",source);
                    int before=worker.getQueue().size();
                    for(int i=0;i<80;i++){
                        FrameLayout parent=new FrameLayout(a),target=new FrameLayout(a);
                        parent.addView(target);keepAlive.add(parent);
                        invoke(a,"loadTgsPreview",new Class<?>[]{String.class,FrameLayout.class},"discard-"+i+".tgs",target);
                    }
                    assertEquals(before+80,worker.getQueue().size());
                    invoke(a,"advanceLoadToken",new Class<?>[0]);
                    invoke(a,"discardObsoletePreviews",new Class<?>[0]);
                    assertFalse("Obsolete preview still queued",worker.getQueue().stream().anyMatch(x->x instanceof MediaPreviewWork));
                    assertTrue("Non-preview media action must survive",worker.getQueue().size()>=1);
                }catch(Exception e){throw new AssertionError(e);}
            });
            release.countDown();awaitIdle(worker);
            assertEquals("No discarded TGS should touch the source",0,reads.get());
            assertEquals(1,nonPreview.get());
        }finally{
            release.countDown();
            inst.runOnMainSync(()->{try{put(a,"folder",original);}catch(Exception e){throw new AssertionError(e);}});
        }
    }
}
