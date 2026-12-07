package org.openarchive.telegram;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Publish an append-only reimport between PDF cursor reads. */
public final class PdfExportSourceGuardTest {
    private void run(boolean attachmentOnly)throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa290_"+UUID.randomUUID().toString().replace("-","");
        try(MessageDb reader=new MessageDb(ctx,key);MessageDb writer=new MessageDb(ctx,key)){
            SQLiteDatabase sql=reader.getWritableDatabase();
            for(int i=0;i<20;i++)reader.stage(sql,"QA","2026-01-01","Synthetic message "+i,null,"");
            reader.publishStaged(sql);
            SQLiteDatabase writeDb=writer.getWritableDatabase();
            for(int i=0;i<20;i++)writer.stage(writeDb,"QA","2026-01-01","Synthetic message "+i,null,"");
            if(attachmentOnly)writer.stageAttachment(writeDb,1,"photo/new.png","image");
            else writer.stage(writeDb,"QA","2026-01-02","New message",null,"");
            AtomicBoolean published=new AtomicBoolean();
            ByteArrayOutputStream staged=new ByteArrayOutputStream();
            try{
                ConversationPdfExporter.write(reader,"QA290",staged,null,null,false,(done,total,phase)->{
                    if(done>=10&&published.compareAndSet(false,true))writer.publishStaged(writeDb);
                });
                fail("Mixed source must not be announced as successful");
            }catch(IOException expected){
                assertTrue(expected.getMessage(),expected.getMessage().contains("Переписка изменилась"));
            }
            assertTrue("Real reimport must execute",published.get());
            assertEquals("Staged output must not have been serialized",0,staged.size());
            assertEquals(attachmentOnly?20:21,reader.totalMessages());
            try(android.database.Cursor c=reader.getReadableDatabase().rawQuery("SELECT count(*) FROM attachments",null)){
                assertTrue(c.moveToFirst());assertEquals(attachmentOnly?1:0,c.getInt(0));
            }
            ByteArrayOutputStream retry=new ByteArrayOutputStream();
            assertTrue(ConversationPdfExporter.write(reader,"QA290 retry",retry)>0);
            assertTrue(retry.size()>100);
        }finally{ctx.deleteDatabase("telegram_"+key+".db");}
    }
    @Test public void concurrentMessageAppendRefusesMixedExport()throws Exception{run(false);}
    @Test public void attachmentOnlyAppendAlsoRefusesMixedExport()throws Exception{run(true);}
}
