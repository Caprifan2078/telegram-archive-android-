package org.openarchive.telegram;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class HomeAvatarLoadingTest {
    private static Object get(MainActivity a,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void set(MainActivity a,String name,Object value)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    private static void load(MainActivity a,String key,TextView target,int token)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod("loadHomeAvatar",String.class,TextView.class,int.class);
        m.setAccessible(true);m.invoke(a,key,target,token);
    }
    private static void await(CountDownLatch latch)throws Exception{
        assertTrue("home queue did not finish",latch.await(20,TimeUnit.SECONDS));
    }
    private static void idle(HomePreviewQueue queue,int token)throws Exception{
        CountDownLatch done=new CountDownLatch(1);queue.submit(token,done::countDown);
        await(done);InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    @Test public void avatarKeepsInitialUntilBackgroundDecodeAndRejectsStaleResult()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="avatar_"+UUID.randomUUID().toString().replace("-","");
        String prefKey=PersonalImages.chatAvatarKey(key);
        File dir=new File(ctx.getFilesDir(),"personal_images");
        assertTrue(dir.isDirectory()||dir.mkdirs());
        File image=new File(dir,key+".jpg");
        Bitmap fixture=Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888);
        fixture.eraseColor(Color.RED);
        try(FileOutputStream out=new FileOutputStream(image)){
            assertTrue(fixture.compress(Bitmap.CompressFormat.JPEG,85,out));
        }finally{fixture.recycle();}
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            AtomicReference<HomePreviewQueue> queue=new AtomicReference<>();
            AtomicReference<SharedPreferences> prefs=new AtomicReference<>();
            AtomicReference<TextView> target=new AtomicReference<>(),stale=new AtomicReference<>();
            int[] token={0};
            CountDownLatch release=new CountDownLatch(1),entered=new CountDownLatch(1);
            try{
                scenario.onActivity(a->{try{
                    set(a,"home",true);
                    prefs.set(a.getPreferences(Context.MODE_PRIVATE));
                    prefs.get().edit().putString(prefKey,image.getName()).apply();
                    queue.set((HomePreviewQueue)get(a,"homePreviewQueue"));token[0]=(Integer)get(a,"loadToken");
                    queue.get().submit(token[0],()->{
                        entered.countDown();
                        try{release.await(30,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                    });
                    TextView v=new TextView(a);v.setText("A");target.set(v);
                    ((LinearLayout)get(a,"list")).addView(v);
                    load(a,key,v,token[0]);assertEquals("A",v.getText().toString());
                    TextView old=new TextView(a);old.setText("B");stale.set(old);
                    ((LinearLayout)get(a,"list")).addView(old);
                    load(a,key,old,token[0]-1);
                }catch(Exception e){throw new AssertionError(e);}});
                await(entered);release.countDown();idle(queue.get(),token[0]);
                scenario.onActivity(a->{
                    assertEquals("",target.get().getText().toString());
                    assertTrue(target.get().getBackground() instanceof BitmapDrawable);
                    Bitmap b=((BitmapDrawable)target.get().getBackground()).getBitmap();
                    int center=b.getPixel(b.getWidth()/2,b.getHeight()/2);
                    assertTrue(Color.red(center)>200&&Color.green(center)<40);
                    assertEquals("B",stale.get().getText().toString());
                });
                CountDownLatch secondRelease=new CountDownLatch(1),secondEntered=new CountDownLatch(1);
                try{
                    scenario.onActivity(a->{try{
                        queue.get().submit(token[0],()->{
                            secondEntered.countDown();
                            try{secondRelease.await(30,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                        });
                        load(a,key,stale.get(),token[0]);
                        // Same generation but user replaced/removed the selected image.
                        prefs.get().edit().remove(prefKey).apply();
                    }catch(Exception e){throw new AssertionError(e);}});
                    await(secondEntered);secondRelease.countDown();idle(queue.get(),token[0]);
                    scenario.onActivity(a->assertEquals("B",stale.get().getText().toString()));
                }finally{secondRelease.countDown();}
            }finally{
                release.countDown();
                if(prefs.get()!=null)prefs.get().edit().remove(prefKey).commit();
            }
        }finally{image.delete();}
    }
}
