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
                assertTrue(Color.red(pixel)>150);assertTrue(Color.blue(pixel)<80);
            }finally{bitmap.recycle();}
        }
        return System.nanoTime()-start;
    }
    @Test public void pairedCompletePdfLatency()throws Exception{
        String key="qa283_"+java.util.UUID.randomUUID().toString().replace("-","");
        File folder=new File(context.getCacheDir(),key);assertTrue(folder.mkdirs());
        File photo=new File(folder,"photo.png"),video=new File(folder,"regular-video.mp4"),round=new File(folder,"short-round.mp4");
        File oldPdf=new File(folder,"old.pdf"),fastPdf=new File(folder,"direct.pdf");
        MessageDb db=new MessageDb(context,key);
        try{
            Bitmap bitmap=Bitmap.createBitmap(1536,1024,Bitmap.Config.ARGB_8888);
            try{
                bitmap.eraseColor(Color.RED);
                try(FileOutputStream out=new FileOutputStream(photo)){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}
            }finally{bitmap.recycle();}
            for(File file:new File[]{video,round})try(java.io.InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(file.getName());FileOutputStream out=new FileOutputStream(file)){
                byte[] bytes=new byte[8192];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);
            }
            android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<24;i++){
                long id=db.stage(sql,"QA","2026-01-01 12:34","QA283 PDF message "+i,null,"");
                db.stageAttachment(sql,id,photo.getName(),"image");
                if(i%8==0){db.stageAttachment(sql,id,video.getName(),"video");db.stageAttachment(sql,id,round.getName(),"round");}
            }
            db.publishStaged(sql);
            DocumentFolder source=new DocumentFolder(context.getContentResolver(),folder);
            ConversationPdfExporter.PreviewReader legacy=(ctx,uri,isVideo,c)->{
                MediaVisionInput.Sample sample=MediaVisionInput.read(ctx,uri,isVideo,c);
                Bitmap decoded=BitmapFactory.decodeByteArray(sample.jpeg,0,sample.jpeg.length);
                if(decoded==null)throw new java.io.IOException("Legacy JPEG decode");
                return new MediaVisionInput.BitmapSample(decoded,sample.frames);
            };
            for(int i=0;i<3;i++){
                ConversationPdfExporter.Result before,after;
                if(i%2==0){
                    before=export(db,source,oldPdf,legacy);after=export(db,source,fastPdf,MediaVisionInput::readBitmap);
                }else{
                    after=export(db,source,fastPdf,MediaVisionInput::readBitmap);before=export(db,source,oldPdf,legacy);
                }
                assertEquals(30,before.previews);assertEquals(before.previews,after.previews);
                assertEquals(0,before.missing);assertEquals(0,after.missing);assertEquals(before.pages,after.pages);
                verifyPdf(oldPdf,before.pages);verifyPdf(fastPdf,after.pages);
                log("legacy",i,before,oldPdf);log("direct",i,after,fastPdf);
            }
            assertEquals(24,db.totalMessages());
        }finally{
            db.close();context.deleteDatabase("telegram_"+key+".db");
            for(File file:new File[]{photo,video,round,oldPdf,fastPdf})file.delete();folder.delete();
        }
    }
    private ConversationPdfExporter.Result export(MessageDb db,DocumentFolder folder,File file,ConversationPdfExporter.PreviewReader reader)throws Exception{
        try(FileOutputStream out=new FileOutputStream(file)){
            return ConversationPdfExporter.write(db,"QA283",out,context,folder,true,null,reader);
        }
    }
    private void verifyPdf(File file,int pages)throws Exception{
        try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(file,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
            android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd)){
            assertEquals(pages,renderer.getPageCount());
            try(android.graphics.pdf.PdfRenderer.Page page=renderer.openPage(0)){
                Bitmap b=Bitmap.createBitmap(page.getWidth(),page.getHeight(),Bitmap.Config.ARGB_8888);
                try{
                    page.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    boolean red=false;
                    for(int y=0;y<b.getHeight()&&!red;y+=5)for(int x=0;x<b.getWidth();x+=5){
                        int px=b.getPixel(x,y);if(Color.red(px)>220&&Color.green(px)<40&&Color.blue(px)<40){red=true;break;}
                    }
                    assertTrue("Photo rendered",red);
                }finally{b.recycle();}
            }
        }
    }
    private void log(String mode,int attempt,ConversationPdfExporter.Result r,File file){
        android.util.Log.i("QA283PdfPerf","pdf mode="+mode+" attempt="+attempt+" pages="+r.pages+" previews="+r.previews+
            " layout_ms="+r.layoutNanos/1000000.0+" preview_ms="+r.previewNanos/1000000.0+
            " write_ms="+r.writeNanos/1000000.0+" total_ms="+(r.layoutNanos+r.previewNanos+r.writeNanos)/1000000.0+" bytes="+file.length());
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
