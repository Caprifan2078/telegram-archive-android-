package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Compare all three export pipelines on the same unique/repeated media paths. */
public final class PdfRoundReusePerformanceTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final Context fixtures=InstrumentationRegistry.getInstrumentation().getContext();

    private void asset(String name,File destination)throws IOException{
        try(InputStream in=fixtures.getAssets().open(name);FileOutputStream out=new FileOutputStream(destination)){
            byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    private void photo(File path,int color)throws IOException{
        Bitmap image=Bitmap.createBitmap(1536,1024,Bitmap.Config.ARGB_8888);
        try{
            image.eraseColor(color);
            try(FileOutputStream out=new FileOutputStream(path)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}
        }finally{image.recycle();}
    }
    @Test public void centralFrameMatchesExistingContactSheet()throws Exception{
        File file=File.createTempFile("qa284-round-", ".mp4",target.getCacheDir());
        try{
            asset("short-round.mp4",file);
            AtomicBoolean cancel=new AtomicBoolean();
            MediaVisionInput.BitmapSample full=MediaVisionInput.readBitmap(target,Uri.fromFile(file),true,cancel);
            try{
                assertEquals(3,full.frames);
                int w=full.bitmap.getWidth()/3;
                Bitmap center=Bitmap.createBitmap(full.bitmap,w,0,w,full.bitmap.getHeight());
                try{
                    MediaVisionInput.BitmapSample fast=MediaVisionInput.readRoundBitmap(target,Uri.fromFile(file),cancel);
                    try{
                        assertEquals(1,fast.frames);
                        assertTrue("Central frame pixels must match the existing contact sheet",center.sameAs(fast.bitmap));
                    }finally{fast.bitmap.recycle();}
                }finally{center.recycle();}
            }finally{full.bitmap.recycle();}
        }finally{file.delete();}
    }
    @Test public void compareRepeatedPaths()throws Exception{benchmark(false);}
    @Test public void compareUniquePaths()throws Exception{benchmark(true);}

    private void benchmark(boolean unique)throws Exception{
        String key="qa284_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(target.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(target,key);
        try{
            android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<24;i++){
                String photoName=unique?"photo-"+i+".png":"photo.png";
                File image=new File(folder,photoName);
                if(!image.exists())photo(image,Color.rgb(240,i%30,0));
                long id=db.stage(sql,"QA","2026-01-01 12:34","QA284 PDF message "+i,null,"");
                db.stageAttachment(sql,id,photoName,"image");
                if(i%8==0){
                    for(String kind:new String[]{"video","round"}){
                        String name=kind+(unique?"-"+i:"")+".mp4";
                        File f=new File(folder,name);
                        if(!f.exists())asset("round".equals(kind)?"short-round.mp4":"regular-video.mp4",f);
                        db.stageAttachment(sql,id,name,kind);
                    }
                }
            }
            db.publishStaged(sql);
            DocumentFolder source=new DocumentFolder(target.getContentResolver(),folder);
            ConversationPdfExporter.PreviewReader legacy=(ctx,uri,video,c)->{
                MediaVisionInput.Sample sample=MediaVisionInput.read(ctx,uri,video,c);
                Bitmap decoded=BitmapFactory.decodeByteArray(sample.jpeg,0,sample.jpeg.length);
                if(decoded==null)throw new IOException("Legacy preview");
                return new MediaVisionInput.BitmapSample(decoded,sample.frames);
            };
            String[] modes={"legacy","direct","optimized"};
            int pages=-1;
            // Each repetition rotates execution order to reduce warm-up bias.
            for(int attempt=0;attempt<3;attempt++){
                for(int offset=0;offset<3;offset++){
                    String mode=modes[(attempt+offset)%3];
                    File pdf=new File(folder,mode+".pdf");
                    ConversationPdfExporter.Result report;
                    try(FileOutputStream out=new FileOutputStream(pdf)){
                        if("optimized".equals(mode))report=ConversationPdfExporter.write(db,key,out,target,source,true);
                        else report=ConversationPdfExporter.write(db,key,out,target,source,true,null,
                            "legacy".equals(mode)?legacy:MediaVisionInput::readBitmap);
                    }
                    assertEquals(30,report.previews);assertEquals(0,report.missing);
                    if(pages<0)pages=report.pages;
                    assertEquals(pages,report.pages);
                    boolean cached="optimized".equals(mode)&&!unique;
                    assertEquals(cached?27:0,report.previewHits);
                    assertEquals(cached?3:30,report.previewReads);
                    verifyPdf(pdf,pages);
                    android.util.Log.i("QA284PdfPerf","fixture="+(unique?"unique":"repeated")+" mode="+mode+" attempt="+attempt+
                        " pages="+pages+" previews="+report.previews+" hits="+report.previewHits+" reads="+report.previewReads+
                        " layout_ms="+report.layoutNanos/1000000.0+" preview_ms="+report.previewNanos/1000000.0+
                        " write_ms="+report.writeNanos/1000000.0+" total_ms="+(report.layoutNanos+report.previewNanos+report.writeNanos)/1000000.0+
                        " bytes="+pdf.length());
                }
            }
            assertEquals(24,db.totalMessages());
        }finally{
            db.close();target.deleteDatabase("telegram_"+key+".db");
            File[] files=folder.listFiles();if(files!=null)for(File file:files)file.delete();folder.delete();
        }
    }
    private void verifyPdf(File file,int pages)throws Exception{
        assertTrue(file.length()>1000);
        try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer renderer=new PdfRenderer(fd)){
            assertEquals(pages,renderer.getPageCount());
            try(PdfRenderer.Page page=renderer.openPage(0)){
                Bitmap image=Bitmap.createBitmap(page.getWidth(),page.getHeight(),Bitmap.Config.ARGB_8888);
                try{
                    page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    boolean red=false;
                    for(int y=0;y<image.getHeight()&&!red;y+=5)for(int x=0;x<image.getWidth();x+=5){
                        int p=image.getPixel(x,y);if(Color.red(p)>220&&Color.green(p)<40&&Color.blue(p)<40){red=true;break;}
                    }
                    assertTrue("First image must render",red);
                }finally{image.recycle();}
            }
        }
    }
}
