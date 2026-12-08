package org.openarchive.telegram;

import android.content.Context;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

/** Pixel proof from the actual exported PDF, not merely a preview counter. */
@RunWith(AndroidJUnit4.class)
public final class PdfStickerRoundPixelsTest {
    private final Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final Context fixtures=InstrumentationRegistry.getInstrumentation().getContext();
    private void copy(String asset,File file)throws Exception{
        try(InputStream in=fixtures.getAssets().open(asset);OutputStream out=new FileOutputStream(file)){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    private void solid(File f,Bitmap.CompressFormat format,int color)throws Exception{
        Bitmap b=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
        try{b.eraseColor(color);try(OutputStream out=new FileOutputStream(f)){assertTrue(b.compress(format,100,out));}}finally{b.recycle();}
    }
    private void tgs(File f)throws Exception{
        // A genuine animated Lottie shape, transparent around a red rectangle.
        String json="{\"v\":\"5.6.6\",\"fr\":60,\"ip\":0,\"op\":60,\"w\":512,\"h\":512,\"layers\":[{\"ty\":4,\"ind\":1,\"ip\":0,\"op\":60,\"st\":0,\"sr\":1,\"ks\":{\"o\":{\"a\":0,\"k\":100},\"r\":{\"a\":0,\"k\":0},\"p\":{\"a\":0,\"k\":[256,256,0]},\"a\":{\"a\":0,\"k\":[0,0,0]},\"s\":{\"a\":0,\"k\":[100,100,100]}},\"shapes\":[{\"ty\":\"rc\",\"p\":{\"a\":0,\"k\":[0,0]},\"s\":{\"a\":0,\"k\":[320,320]},\"r\":{\"a\":0,\"k\":0}},{\"ty\":\"fl\",\"c\":{\"a\":0,\"k\":[1,0,0,1]},\"o\":{\"a\":0,\"k\":100},\"r\":1}]}]}";
        try(java.util.zip.GZIPOutputStream out=new java.util.zip.GZIPOutputStream(new FileOutputStream(f))){out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    }
    private int count(File pdf,int color)throws Exception{
        int hits=0;
        try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(pdf,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer renderer=new PdfRenderer(fd)){
            for(int i=0;i<renderer.getPageCount();i++)try(PdfRenderer.Page page=renderer.openPage(i)){
                Bitmap b=Bitmap.createBitmap(page.getWidth(),page.getHeight(),Bitmap.Config.ARGB_8888);
                try{page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    for(int y=0;y<b.getHeight();y+=2)for(int x=0;x<b.getWidth();x+=2){
                        int p=b.getPixel(x,y);
                        if(Math.abs(Color.red(p)-Color.red(color))<35&&Math.abs(Color.green(p)-Color.green(color))<35&&Math.abs(Color.blue(p)-Color.blue(color))<35)hits++;
                    }
                }finally{b.recycle();}
            }
        }
        return hits;
    }
    @Test public void actualStickerAndRoundPixelsInPdf()throws Exception{
        String key="pdf_stickers_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        File pdf=new File(folder,"media.pdf");
        try{
            solid(new File(folder,"static.webp"),Bitmap.CompressFormat.WEBP,Color.GREEN);
            tgs(new File(folder,"animated.tgs"));
            copy("qa-pdf-sticker.webm",new File(folder,"motion.webm"));
            copy("qa-pdf-round.mp4",new File(folder,"circle.mp4"));
            long id=db.stage(db.getWritableDatabase(),"QA","2026-01-01 12:34","QA stickers and round",null,"");
            String[] paths={"static.webp","animated.tgs","motion.webm","circle.mp4","missing.tgs"};
            String[] kinds={"sticker","sticker","sticker","round","sticker"};
            for(int i=0;i<paths.length;i++)db.stageAttachment(db.getWritableDatabase(),id,paths[i],kinds[i]);
            db.publishStaged(db.getWritableDatabase());
            ConversationPdfExporter.Result report;
            try(FileOutputStream out=new FileOutputStream(pdf)){
                report=ConversationPdfExporter.write(db,key,out,ctx,new DocumentFolder(ctx.getContentResolver(),folder),true);
            }
            assertEquals("Four small media previews and missing-file summary should fit one A4 page",1,report.pages);
            assertEquals("Four actual previews",4,report.previews);assertEquals(1,report.missing);
            assertEquals(Integer.valueOf(1),report.missingReasons.get(ConversationPdfExporter.MissingReason.FILE_MISSING));
            assertFalse(report.reducedResolution);
            assertTrue("Static WebP pixels",count(pdf,Color.GREEN)>100);
            assertTrue("TGS pixels",count(pdf,Color.RED)>100);
            assertTrue("WebM pixels",count(pdf,Color.MAGENTA)>100);
            assertTrue("Round MP4 pixels",count(pdf,Color.CYAN)>100);
            assertEquals(1,db.totalMessages());
            // Preserve a small synthetic PDF for independent visual inspection.
            android.content.ContentValues values=new android.content.ContentValues();
            values.put(android.provider.MediaStore.Downloads.DISPLAY_NAME,"qa-pdf-stickers-round.pdf");
            values.put(android.provider.MediaStore.Downloads.MIME_TYPE,"application/pdf");
            values.put(android.provider.MediaStore.Downloads.RELATIVE_PATH,"Download/");
            if(android.os.Build.VERSION.SDK_INT>=29){
                android.net.Uri uri=ctx.getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                assertNotNull(uri);
                try(InputStream in=new FileInputStream(pdf);OutputStream out=ctx.getContentResolver().openOutputStream(uri)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            }
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");File[] files=folder.listFiles();if(files!=null)for(File f:files)f.delete();folder.delete();}
    }
}
