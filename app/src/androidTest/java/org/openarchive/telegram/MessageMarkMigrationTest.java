package org.openarchive.telegram;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class MessageMarkMigrationTest {
    @Test public void v14MigrationPreservesContentAndMarksAreIsolated(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_mark_"+UUID.randomUUID().toString().replace("-","");
        MessageDb a=new MessageDb(ctx,key),b=new MessageDb(ctx,key+"_b");
        try{
            SQLiteDatabase sql=a.getWritableDatabase();
            a.stage(sql,"A","2026-01-01","Original",null,"");
            a.publishStaged(sql);a.toggleFavorite(1);a.togglePinned(1);
            sql.execSQL("DROP TABLE message_marks");sql.execSQL("DROP TABLE collapsed_messages");sql.setVersion(14);
            a.close();a=new MessageDb(ctx,key);
            assertEquals(16,a.getWritableDatabase().getVersion());
            assertEquals("Original",a.page(0,1,"",false,"",false,false).get(0).body);
            assertTrue(a.isFavorite(1));assertTrue(a.isPinned(1));
            assertEquals(MessageMark.NONE,a.messageMark(1));
            SQLiteDatabase other=b.getWritableDatabase();
            b.stage(other,"B","2026-01-01","Other",null,"");b.publishStaged(other);
            for(int mark=1;mark<=4;mark++){
                assertTrue(a.setMessageMark(1,mark));
                assertEquals(mark,a.messageMark(1));
                assertEquals(MessageMark.NONE,b.messageMark(1));
            }
            assertFalse(a.setMessageMark(999,MessageMark.RED));
            try{a.setMessageMark(1,99);fail("Invalid mark accepted");}
            catch(IllegalArgumentException expected){}
            assertEquals(MessageMark.RED,a.messageMark(1));
            assertTrue(a.setMessageMark(1,MessageMark.NONE));
            assertEquals(MessageMark.NONE,a.messageMark(1));
            assertEquals(1,a.totalMessages());
            assertTrue(a.setMessageCollapsed(1,true));assertTrue(a.isMessageCollapsed(1));
            assertFalse(b.isMessageCollapsed(1));assertFalse(a.setMessageCollapsed(999,true));
            assertTrue(a.page(0,1,"",false,"",false,false).get(0).collapsed);
            assertTrue(a.pageAfter(0,1,"",false,"",false,false).get(0).collapsed);
            assertTrue(a.setMessageCollapsed(1,false));assertFalse(a.isMessageCollapsed(1));
        }finally{
            a.close();b.close();
            ctx.deleteDatabase("telegram_"+key+".db");ctx.deleteDatabase("telegram_"+key+"_b.db");
        }
    }
}
