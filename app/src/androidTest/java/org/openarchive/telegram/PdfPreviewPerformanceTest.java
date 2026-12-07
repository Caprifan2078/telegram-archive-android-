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
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Paired warmed measurements of the old JPEG roundtrip and new direct pixel path. */
public final class PdfPreviewPerformanceTest {
    private final Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final AtomicBoolean cancel=new AtomicBoolean();

    private long run(File[] files,boolean legacy)throws Exception{
        long start=System.nanoTime();
        for(File file:files){
            Bitmap bitmap;
            if(legacy){
                MediaVisionInput.Sample sample=MediaVisionInput.read(context,Uri.fromFile(file),false,cancel);
                bitmap=BitmapFactory.decodeByteArray(sample.jpeg,0,sample.jpeg.length);
            }else{
                MediaVisionInput.BitmapSample sample=MediaVisionInput.readBitmap(context,Uri.fromFile(file),false,cancel);
                assertEquals(1,sample.frames);
                bitmap=sample.bitmap;
            }
            assertNotNull(bitmap);
            try{
                assertEquals(768,bitmap.getWidth());assertEquals(512,bitmap.getHeight());
                int pixel=bitmap.getPixel(384,256);
                assertTrue(Color.red(pixel)>180);assertTrue(Color.blue(pixel)<80);
            }finally{bitmap.recycle();}
        }
        return System.nanoTime()-start;
    }
    @Test public void pairedPhotoPreviewLatency()throws Exception{
        File[] files=new File[8];
        try{
            for(int i=0;i<files.length;i++){
                files[i]=File.createTempFile("qa283-preview-",i%2==0?".jpg":".png",context.getCacheDir());
                Bitmap bitmap=Bitmap.createBitmap(1536,1024,Bitmap.Config.ARGB_8888);
                try{
                    int[] row=new int[1536];
                    for(int y=0;y<1024;y++){
                        for(int x=0;x<row.length;x++)row[x]=Color.rgb(190+((x*13+y*7+i)%55), (x+y+i)%140, (x^y)%50);
                        bitmap.setPixels(row,0,row.length,0,y,row.length,1);
                    }
                    try(FileOutputStream out=new FileOutputStream(files[i])){
                        assertTrue(bitmap.compress(i%2==0?Bitmap.CompressFormat.JPEG:Bitmap.CompressFormat.PNG,92,out));
                    }
                }finally{bitmap.recycle();}
            }
            run(files,true);run(files,false);
            long[] old=new long[5],fast=new long[5];
            for(int i=0;i<old.length;i++){
                if(i%2==0){old[i]=run(files,true);fast[i]=run(files,false);}
                else{fast[i]=run(files,false);old[i]=run(files,true);}
            }
            Arrays.sort(old);Arrays.sort(fast);
            android.util.Log.i("QA283PdfPerf","photos="+files.length+" repetitions="+old.length+
                " old_median_ms="+old[2]/1000000.0+" direct_median_ms="+fast[2]/1000000.0+
                " old_max_ms="+old[4]/1000000.0+" direct_max_ms="+fast[4]/1000000.0);
            // Timing is evidence, not a flaky scheduler-dependent assertion.
        }finally{for(File file:files)if(file!=null)file.delete();}
    }
}
