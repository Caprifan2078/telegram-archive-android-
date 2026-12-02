package org.openarchive.telegram;

import android.content.Context;
import android.database.DatabaseUtils;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.UUID;
import static org.junit.Assert.*;

/** Real Android pipeline, not merely a JVM parser or mocked database. */
@RunWith(AndroidJUnit4.class)
public class HundredMillionCorpusTest {
    @Test public void importIndexSearchAndAnalyze100MillionCodePoints()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=UUID.randomUUID().toString().replace("-","");
        File root=new File(ctx.getCacheDir(),"100m-"+key);
        assertTrue(root.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try{
            StringBuilder b=new StringBuilder("archiveprobe слово 😀 ");
            while(b.codePointCount(0,b.length())+6<=4000)b.append("alpha ");
            while(b.codePointCount(0,b.length())<4000)b.append('x');
            // No trailing whitespace: import trims the original text by design.
            if(b.charAt(b.length()-1)==' ')b.setCharAt(b.length()-1,'x');
            String body=b.toString();
            assertEquals(4000,body.codePointCount(0,body.length()));
            for(int part=0;part<5;part++){
                try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(new File(root,part==0?"messages.html":"messages"+(part+1)+".html")),"UTF-8"))){
                    out.write("<html><body><div class='history'>");
                    for(int i=part*5000;i<(part+1)*5000;i++){
                        out.write("<div class='message default' id='message"+(i+1)+"'><div class='body'><div class='from_name'>"+(i%2==0?"Автор А":"Author B")+"</div><div class='date details' title='2026-01-01 12:00'>12:00</div><div class='text'>");
                        out.write(body);out.write("</div></div></div>");
                    }
                    out.write("</div></body></html>");
                }
            }
            long start=android.os.SystemClock.elapsedRealtime();
            assertEquals(25000,TelegramImporter.importFiles(ctx.getContentResolver(),new DocumentFolder(ctx.getContentResolver(),root),db,msg->{}));
            assertEquals(100000000L,DatabaseUtils.longForQuery(db.getReadableDatabase(),"SELECT SUM(length(body)) FROM messages",null));
            MessageDb.SearchStats quick=db.searchStats("archiveprobe",false,"",false);
            assertEquals(25000,quick.messages);assertEquals(25000L,quick.literalOccurrences);
            MessageDb.SearchStats deep=db.searchStats("слово",true,"",false);
            assertEquals(25000,deep.messages);assertEquals(25000L,deep.literalOccurrences);
            assertEquals(0,db.searchStats("absentneedle",false,"",false).messages);
            assertEquals(body,db.page(24999,1,"",false,"",false,false).get(0).body);
            ChatAnalytics.Snapshot stats=db.analytics();
            assertEquals(100000000L,stats.totalCharacters);assertEquals(25000L,stats.totalMessages);
            assertEquals(2,stats.people.size());
            android.util.Log.i("ArchiveStress100M","PASS 100000000 decoded code points: import, FTS, literal search, final row, analytics; elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-start));
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");ArchiveFileImport.deleteTree(root);}
    }
}
