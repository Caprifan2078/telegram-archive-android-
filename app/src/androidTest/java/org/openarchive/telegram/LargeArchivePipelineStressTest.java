package org.openarchive.telegram;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

/** End-to-end generated HTML -> real SQLite -> FTS -> pagination -> safe reimport. */
@RunWith(AndroidJUnit4.class)
public class LargeArchivePipelineStressTest {
    @Test public void twentyThousandMessagesWithMediaAndReimport()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=UUID.randomUUID().toString().replace("-","");
        File root=new File(ctx.getCacheDir(),"stress-"+key);
        assertTrue(root.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try{
            for(int part=0;part<2;part++){
                try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(new File(root,part==0?"messages.html":"messages2.html")),"UTF-8"))){
                    out.write("<html><body><div class='history'>");
                    for(int i=part*10000;i<(part+1)*10000;i++){
                        out.write("<div class='message default' id='message"+(i+1)+"'><div class='body'><div class='from_name'>Synthetic</div><div class='date details' title='2026-01-01'>12:00</div><div class='text'>archiveprobe row"+i+"</div>");
                        if(i%10==0)out.write("<a href='photos/f"+i+".jpg'>photo</a>");
                        if(i>0)out.write("<div class='reply_to'><a href='#go_to_message"+i+"'>reply</a></div>");
                        out.write("</div></div>");
                    }
                    out.write("</div></body></html>");
                }
            }
            DocumentFolder folder=new DocumentFolder(ctx.getContentResolver(),root);
            assertEquals(20000,TelegramImporter.importFiles(ctx.getContentResolver(),folder,db,msg->{}));
            assertEquals(20000,db.totalMessages());
            assertEquals(2000,db.mediaCount("image"));
            assertEquals(20000,db.searchStats("archiveprobe",false,"",false).messages);
            long previous=0;int visited=0;
            while(true){
                List<MessageDb.Item> page=db.pageAfter(previous,137,"archiveprobe",false,"",false,false);
                if(page.isEmpty())break;
                for(MessageDb.Item row:page){assertTrue(row.id>previous);previous=row.id;visited++;}
            }
            assertEquals(20000,visited);
            db.toggleFavorite(1);db.togglePinned(20000);
            assertEquals(20000,TelegramImporter.importFiles(ctx.getContentResolver(),folder,db,msg->{}));
            assertTrue(db.isFavorite(1));assertTrue(db.isPinned(20000));
            assertEquals(2000,db.mediaCount("image"));
            assertEquals(20000,db.analytics().totalMessages);
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");ArchiveFileImport.deleteTree(root);}
    }
}
