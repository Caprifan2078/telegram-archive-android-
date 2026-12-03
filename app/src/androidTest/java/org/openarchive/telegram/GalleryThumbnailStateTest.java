package org.openarchive.telegram;

import android.app.Instrumentation;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.io.*;
import java.lang.reflect.*;
import java.util.UUID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual local decoder and asynchronous UI state; no personal media. */
@RunWith(AndroidJUnit4.class)
public final class GalleryThumbnailStateTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static Field field(String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private void request(MainActivity a,ImageView image,TextView label,String path)throws Exception{
        inst.runOnMainSync(()->{
            try{
                image.setImageDrawable(null);label.setText("…");label.setTextSize(12);label.setTag(false);
                label.setVisibility(View.VISIBLE);
                image.setTag(R.id.ta_gallery_preview_label,label);
                Method m=MainActivity.class.getDeclaredMethod("loadThumbnail",String.class,String.class,ImageView.class);
                m.setAccessible(true);m.invoke(a,path,"image",image);
            }catch(Exception e){throw new AssertionError(e);}
        });
    }
    private void await(ImageView image,TextView label,boolean available)throws Exception{
        long deadline=android.os.SystemClock.uptimeMillis()+10000;
        while(android.os.SystemClock.uptimeMillis()<deadline){
            boolean[] ready={false};
            inst.runOnMainSync(()->{
                ready[0]=available?image.getDrawable()!=null&&label.getVisibility()==View.GONE:
                    image.getDrawable()==null&&label.getVisibility()==View.VISIBLE&&"Нет превью".contentEquals(label.getText());
            });
            if(ready[0])return;
            android.os.SystemClock.sleep(50);
        }
        fail("Preview state did not settle: available="+available);
    }
    @Test public void actualAndMissingPhotoNeverShareRecycledPreviewState()throws Exception{
        MainActivity a=rule.getActivity();
        File dir=new File(a.getCacheDir(),"gallery-preview-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        try(InputStream in=inst.getContext().getAssets().open("photo.png");
            OutputStream out=new FileOutputStream(new File(dir,"real.png"))){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
        Object oldFolder=field("folder").get(a),oldKey=field("activeKey").get(a);
        ImageView[] image=new ImageView[1];TextView[] label=new TextView[1];
        try{
            inst.runOnMainSync(()->{
                try{
                    field("folder").set(a,new DocumentFolder(a.getContentResolver(),dir));
                    field("activeKey").set(a,"gallery-"+UUID.randomUUID());
                    image[0]=new ImageView(a);label[0]=new TextView(a);
                }catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"missing.png");await(image[0],label[0],false);
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            request(a,image[0],label[0],"missing.png");await(image[0],label[0],false);
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            File empty=new File(dir,"empty");
            assertTrue(empty.mkdirs());
            inst.runOnMainSync(()->{
                try{field("folder").set(a,new DocumentFolder(a.getContentResolver(),empty));}
                catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],false);
            inst.runOnMainSync(()->{
                try{field("folder").set(a,new DocumentFolder(a.getContentResolver(),dir));}
                catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            inst.runOnMainSync(()->{
                try{field("folder").set(a,null);}catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],false);
        }finally{
            inst.runOnMainSync(()->{
                try{field("folder").set(a,oldFolder);field("activeKey").set(a,oldKey);}
                catch(Exception e){throw new AssertionError(e);}
            });
            ArchiveFileImport.deleteTree(dir);
        }
    }
}
