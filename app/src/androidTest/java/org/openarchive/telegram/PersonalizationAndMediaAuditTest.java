package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Verify real image persistence, target-chat isolation and actual Android view geometry. */
@RunWith(AndroidJUnit4.class)
public final class PersonalizationAndMediaAuditTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static Object get(MainActivity a,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void set(MainActivity a,String name,Object value)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    private static Object call(MainActivity a,String name,Class<?>[] types,Object... args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(a,args);
    }
    private void idle(MainActivity a)throws Exception{
        CountDownLatch done=new CountDownLatch(1);
        ((ExecutorService)get(a,"worker")).execute(done::countDown);
        assertTrue(done.await(20,TimeUnit.SECONDS));inst.waitForIdleSync();
    }
    @Test public void widePhotoAndVideoKeepProportionsAndGalleryStaysCompact()throws Exception{
        MainActivity a=rule.getActivity();
        inst.runOnMainSync(()->{try{
            for(String kind:new String[]{"image","video","gif"}){
                MessageDb.Attachment item=new MessageDb.Attachment();item.kind=kind;item.path="qa-missing-visual.jpg";
                FrameLayout outer=(FrameLayout)call(a,"mediaTile",new Class<?>[]{MessageDb.Attachment.class,boolean.class,int.class},item,false,340);
                FrameLayout box=(FrameLayout)outer.getChildAt(0);
                ImageView image=(ImageView)box.getChildAt(0);
                int[] limits=(int[])image.getTag(R.id.ta_inline_photo_size);
                assertNotNull(limits);assertEquals(340,limits[0]);
                Bitmap landscape=Bitmap.createBitmap(1600,900,Bitmap.Config.ARGB_8888);
                image.setImageBitmap(landscape);
                call(a,"fitInlinePhoto",new Class<?>[]{ImageView.class},image);
                assertEquals(340,box.getLayoutParams().width);
                assertEquals(191,box.getLayoutParams().height);
                Bitmap portrait=Bitmap.createBitmap(900,1600,Bitmap.Config.ARGB_8888);
                image.setImageBitmap(portrait);
                call(a,"fitInlinePhoto",new Class<?>[]{ImageView.class},image);
                assertTrue(box.getLayoutParams().width<=340);
                assertTrue(box.getLayoutParams().height<=limits[1]);
                assertEquals(9d/16,box.getLayoutParams().width/(double)box.getLayoutParams().height,.01);
                assertEquals(ImageView.ScaleType.FIT_CENTER,image.getScaleType());
                FrameLayout gallery=(FrameLayout)call(a,"mediaTile",new Class<?>[]{MessageDb.Attachment.class,boolean.class},item,true);
                FrameLayout thumb=(FrameLayout)gallery.getChildAt(0);
                assertEquals(Math.round(84*a.getResources().getDisplayMetrics().density),thumb.getLayoutParams().width);
                image.setImageDrawable(null);landscape.recycle();portrait.recycle();
            }
        }catch(Exception e){throw new AssertionError(e);}});
    }
    @Test public void cancelledPickerCannotLeakTargetAndAssetsAreStoredUnderOriginalArchive()throws Exception{
        MainActivity a=rule.getActivity();
        String key="qa_images_"+UUID.randomUUID().toString().replace("-","");
        String other=key+"_other";
        SharedPreferences prefs=a.getPreferences(Context.MODE_PRIVATE);
        Object oldRegistry=get(a,"archives"),oldKey=get(a,"activeKey");
        File image=new File(a.getCacheDir(),key+".png");
        Bitmap sample=Bitmap.createBitmap(80,48,Bitmap.Config.ARGB_8888);sample.eraseColor(Color.RED);
        try(FileOutputStream out=new FileOutputStream(image)){assertTrue(sample.compress(Bitmap.CompressFormat.PNG,100,out));}
        sample.recycle();
        String[] keys={PersonalImages.wallpaperKey(key),PersonalImages.chatAvatarKey(key),
            PersonalImages.avatarKey(key,"QA author"),PersonalImages.avatarKey(other,"QA author"),PersonalImages.wallpaperKey(other),PersonalImages.chatAvatarKey(other)};
        try{
            inst.runOnMainSync(()->{try{
                JSONArray registry=new JSONArray(oldRegistry.toString());
                registry.put(new JSONObject().put("key",key).put("name","QA images").put("tree",""));
                registry.put(new JSONObject().put("key",other).put("name","QA other").put("tree",""));
                set(a,"archives",registry);set(a,"pendingImageChatKey",other);set(a,"pendingImageRequest",61);
                ArrayList<String> chosen=new ArrayList<>();chosen.add("QA author");set(a,"pendingAvatarUsers",chosen);
                call(a,"onActivityResult",new Class<?>[]{int.class,int.class,android.content.Intent.class},61,android.app.Activity.RESULT_CANCELED,null);
                assertEquals("",get(a,"pendingImageChatKey"));
                assertEquals(-1,get(a,"pendingImageRequest"));
                assertTrue(((ArrayList<?>)get(a,"pendingAvatarUsers")).isEmpty());
                // A late successful system-picker result without an origin must never use activeKey.
                set(a,"activeKey",other);
                call(a,"applyPersonalImage",new Class<?>[]{Uri.class,int.class},Uri.fromFile(image),60);
                call(a,"applyPersonalImage",new Class<?>[]{Uri.class,int.class},Uri.fromFile(image),62);
                set(a,"pendingImageChatKey",key);set(a,"pendingImageRequest",60);
                // A stale callback of another picker type must neither consume nor redirect this request.
                call(a,"onActivityResult",new Class<?>[]{int.class,int.class,android.content.Intent.class},62,android.app.Activity.RESULT_CANCELED,null);
                assertEquals(key,get(a,"pendingImageChatKey"));
                assertEquals(60,get(a,"pendingImageRequest"));
                android.content.Intent late=new android.content.Intent().setData(Uri.fromFile(image));
                call(a,"onActivityResult",new Class<?>[]{int.class,int.class,android.content.Intent.class},62,android.app.Activity.RESULT_OK,late);
                assertEquals(key,get(a,"pendingImageChatKey"));
                assertEquals(60,get(a,"pendingImageRequest"));
                call(a,"applyPersonalImage",new Class<?>[]{Uri.class,int.class},Uri.fromFile(image),60);
                assertEquals("",get(a,"pendingImageChatKey"));
                set(a,"pendingImageChatKey",key);set(a,"pendingImageRequest",62);
                call(a,"applyPersonalImage",new Class<?>[]{Uri.class,int.class},Uri.fromFile(image),62);
                set(a,"pendingImageChatKey",key);set(a,"pendingImageRequest",61);ArrayList<String> authors=new ArrayList<>();authors.add("QA author");set(a,"pendingAvatarUsers",authors);
                call(a,"applyPersonalImage",new Class<?>[]{Uri.class,int.class},Uri.fromFile(image),61);
            }catch(Exception e){throw new AssertionError(e);}});
            idle(a);
            for(int i=0;i<3;i++){
                String file=prefs.getString(keys[i],"");
                assertFalse("Missing persisted asset "+keys[i],file.isEmpty());
                assertNotNull(PersonalImages.load(a,file));
                assertTrue(new File(new File(a.getFilesDir(),"personal_images"),file).isFile());
            }
            assertFalse("Foreign participant must not be modified",prefs.contains(keys[3]));
            assertFalse("Orphan picker must not overwrite active chat wallpaper",prefs.contains(keys[4]));
            assertFalse("Orphan picker must not overwrite active chat avatar",prefs.contains(keys[5]));
            assertNotNull(PersonalImages.wallpaper(a,prefs,key,Color.BLACK));
            assertNotNull(PersonalImages.circularCached(a,prefs.getString(keys[2],""),40));
        }finally{
            idle(a);
            inst.runOnMainSync(()->{try{set(a,"archives",oldRegistry);set(a,"activeKey",oldKey);set(a,"pendingImageChatKey","");set(a,"pendingImageRequest",-1);}catch(Exception e){throw new AssertionError(e);}});
            SharedPreferences.Editor restore=prefs.edit();
            for(String pref:keys){
                String file=prefs.getString(pref,"");
                if(!file.isEmpty())new File(new File(a.getFilesDir(),"personal_images"),file).delete();
                restore.remove(pref);
            }
            restore.commit();image.delete();
        }
    }
}
