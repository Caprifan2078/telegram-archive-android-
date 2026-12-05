package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Exercise the real Android codec, immutable storage and cache boundaries. */
public final class PersonalImagesSafetyTest {
    private final Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private File bitmap(int w,int h,int color)throws IOException{
        File path=File.createTempFile("personal-fixture-", ".png",ctx.getCacheDir());
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try(FileOutputStream out=new FileOutputStream(path)){
            b.eraseColor(color);assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));
        }finally{b.recycle();}
        return path;
    }
    private File dir(){return new File(ctx.getFilesDir(),"personal_images");}
    @Test public void extremeAspectRatioAndDeletedCacheNeverReturnStaleImage()throws Exception{
        String key="qa_"+UUID.randomUUID().toString().replace("-","");
        File thin=bitmap(1599,1,Color.RED),blue=bitmap(80,48,Color.BLUE);
        File dest=new File(dir(),key+".jpg");
        try{
            String name=PersonalImages.save(ctx,Uri.fromFile(thin),key);
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(dest.getAbsolutePath(),bounds);
            assertEquals(1280,bounds.outWidth);assertEquals(1,bounds.outHeight);
            Bitmap loaded=PersonalImages.load(ctx,name);assertNotNull(loaded);
            assertTrue(loaded.getWidth()<=640);assertTrue(loaded.getHeight()>0);
            assertNotNull(PersonalImages.circularCached(ctx,name,40));
            assertTrue(dest.delete());
            assertNull("Deleted image must not be served by memory cache",PersonalImages.load(ctx,name));
            assertNull("Deleted avatar must not be served by circular cache",PersonalImages.circularCached(ctx,name,40));
            assertEquals(name,PersonalImages.save(ctx,Uri.fromFile(blue),key));
            Bitmap replacement=PersonalImages.circularCached(ctx,name,40);
            assertNotNull(replacement);
            int center=replacement.getPixel(20,20);
            assertTrue(Color.blue(center)>Color.red(center));
        }finally{dest.delete();thin.delete();blue.delete();}
    }
    @Test public void invalidNamesCorruptSourcesAndConcurrentCollisionLeaveNoOverwrites()throws Exception{
        String key="qa_"+UUID.randomUUID().toString().replace("-","");
        File red=bitmap(80,48,Color.RED),blue=bitmap(80,48,Color.BLUE);
        File corrupt=File.createTempFile("personal-corrupt-", ".png",ctx.getCacheDir());
        File dest=new File(dir(),key+".jpg"),escape=new File(ctx.getFilesDir(),key+".jpg");
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try{
            try{PersonalImages.save(ctx,Uri.fromFile(red),"../"+key);fail("Traversal must be rejected");}
            catch(IOException expected){}
            assertFalse(escape.exists());
            try{PersonalImages.save(ctx,Uri.fromFile(corrupt),key);fail("Invalid source must be rejected");}
            catch(IOException expected){}
            assertFalse(dest.exists());
            CountDownLatch start=new CountDownLatch(1);
            Callable<Boolean> first=()->{start.await();try{PersonalImages.save(ctx,Uri.fromFile(red),key);return true;}catch(IOException rejected){return false;}};
            Callable<Boolean> second=()->{start.await();try{PersonalImages.save(ctx,Uri.fromFile(blue),key);return true;}catch(IOException rejected){return false;}};
            Future<Boolean> a=pool.submit(first),b=pool.submit(second);start.countDown();
            boolean wonRed=a.get(15,TimeUnit.SECONDS),wonBlue=b.get(15,TimeUnit.SECONDS);
            assertTrue("Exactly one writer may publish",wonRed!=wonBlue);
            Bitmap image=PersonalImages.load(ctx,key+".jpg");assertNotNull(image);
            int pixel=image.getPixel(image.getWidth()/2,image.getHeight()/2);
            assertEquals("Published image must match winner",wonRed,Color.red(pixel)>Color.blue(pixel));
            try{PersonalImages.save(ctx,Uri.fromFile(wonRed?blue:red),key);fail("Overwrite must be rejected");}
            catch(IOException expected){}
            Bitmap persisted=BitmapFactory.decodeFile(dest.getAbsolutePath());
            assertNotNull(persisted);
            try{int actual=persisted.getPixel(20,20);assertEquals(wonRed,Color.red(actual)>Color.blue(actual));}
            finally{persisted.recycle();}
        }finally{
            pool.shutdownNow();dest.delete();escape.delete();red.delete();blue.delete();corrupt.delete();
        }
    }
}
