package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.UUID;
import static org.junit.Assert.*;

/** Actual PDF drawing, not only budget arithmetic. The same image is decoded once. */
@RunWith(AndroidJUnit4.class)
public final class PdfLargeMediaBudgetTest {
    @Test public void fairBudgetRetainsLatePhotoAndLegacyAttachment()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="pdf_fair_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        File folder=new File(ctx.getCacheDir(),key);
        File common=new File(folder,"common.png"),last=new File(folder,"last.png"),pdf=new File(folder,"large.pdf");
        try{
            assertTrue(folder.mkdirs());
            for(File f:new File[]{common,last}){
                Bitmap b=Bitmap.createBitmap(768,768,Bitmap.Config.ARGB_8888);
                try{b.eraseColor(f==last?Color.MAGENTA:Color.GREEN);try(FileOutputStream out=new FileOutputStream(f)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}}
                finally{b.recycle();}
            }
            android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<71;i++){
                long id=db.stage(sql,"QA","2026-01-01 12:34","QA repeated "+i,null,"");
                db.stageAttachment(sql,id,common.getName(),"image");
            }
            db.stage(sql,"QA","2026-01-01 12:35","QA final unique photo",last.getName(),"image");
            db.publishStaged(sql);
            // 72 unscaled square previews exceed 128 MiB. Verify the last image
            // still renders, and that the legacy message-media fallback is counted.
            assertTrue(72L*768*768*4>128L*1024*1024);
            ConversationPdfExporter.Result report;
            try(FileOutputStream out=new FileOutputStream(pdf)){
                report=ConversationPdfExporter.write(db,key,out,ctx,new DocumentFolder(ctx.getContentResolver(),folder),true,null,
                    (context,uri,video,cancel)->{
                        assertFalse(video);
                        Bitmap b=android.graphics.BitmapFactory.decodeFile(uri.getPath());
                        assertNotNull(b);assertEquals(768,b.getWidth());
                        return new MediaVisionInput.BitmapSample(b,1);
                    },true);
            }
            assertEquals(72,report.previews);assertEquals(0,report.missing);assertTrue(report.reducedResolution);
            assertEquals(2,report.previewReads);assertEquals(70,report.previewHits);
            assertEquals(72,db.totalMessages());
            boolean late=false;
            try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(pdf,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer r=new PdfRenderer(fd)){
                assertEquals(report.pages,r.getPageCount());
                // Last unique magenta photo must be present in one of the final two pages.
                for(int i=Math.max(0,r.getPageCount()-2);i<r.getPageCount();i++)try(PdfRenderer.Page page=r.openPage(i)){
                    Bitmap b=Bitmap.createBitmap(page.getWidth(),page.getHeight(),Bitmap.Config.ARGB_8888);
                    try{
                        page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        int hits=0;
                        for(int y=0;y<b.getHeight();y+=4)for(int x=0;x<b.getWidth();x+=4){
                            int p=b.getPixel(x,y);
                            if(Color.red(p)>220&&Color.green(p)<40&&Color.blue(p)>220)hits++;
                        }
                        late|=hits>100;
                    }finally{b.recycle();}
                }
            }
            assertTrue("Late unique photo actually rendered",late);
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");common.delete();last.delete();pdf.delete();folder.delete();}
    }
}
