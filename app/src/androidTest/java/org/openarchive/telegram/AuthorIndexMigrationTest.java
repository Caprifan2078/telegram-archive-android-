package org.openarchive.telegram;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AuthorIndexMigrationTest {
    private static String aggregate(SQLiteDatabase db){
        StringBuilder out=new StringBuilder();
        try(Cursor c=db.rawQuery("SELECT author,COUNT(*) FROM messages GROUP BY author ORDER BY COUNT(*) DESC,author LIMIT 8",null)){
            while(c.moveToNext())out.append(c.getString(0)).append(':').append(c.getLong(1)).append(';');
        }
        return out.toString();
    }
    private static boolean indexUsed(SQLiteDatabase db,String query){
        try(Cursor c=db.rawQuery("EXPLAIN QUERY PLAN "+query,null)){
            while(c.moveToNext())if(c.getString(3).contains("ix_messages_author"))return true;
        }
        return false;
    }
    @Test public void upgrade14PreservesOriginalRowsAndFtsAndUsesCoveringIndex(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=UUID.randomUUID().toString();
        MessageDb old=new MessageDb(ctx,key);
        long first;
        String before;
        try{
            SQLiteDatabase sql=old.getWritableDatabase();
            first=old.stage(sql,"Аня","2026-01-01 12:00","Первая встреча",null,"");
            old.stage(sql,"Борис","2026-01-02 12:00","Другая встреча",null,"");
            old.stage(sql,"Аня","2026-01-03 12:00","Третье сообщение",null,"");
            old.publishStaged(sql);
            old.toggleFavorite(first);
            sql.execSQL("DROP INDEX ix_messages_author");
            sql.setVersion(14);
            before=aggregate(sql);
            assertFalse(indexUsed(sql,"SELECT COUNT(*) FROM messages"));
        }finally{old.close();}
        MessageDb migrated=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=migrated.getWritableDatabase();
            assertEquals(15,sql.getVersion());
            assertEquals(before,aggregate(sql));
            assertEquals(3,migrated.totalMessages());
            assertTrue(migrated.isFavorite(first));
            assertEquals(first,migrated.page(0,10,"Первая",false,"",false,false).get(0).id);
            assertEquals("Первая встреча",migrated.page(0,10,"",false,"",false,false).get(0).body);
            assertTrue(indexUsed(sql,"SELECT COUNT(*) FROM messages"));
            assertTrue(indexUsed(sql,"SELECT author,COUNT(*) FROM messages GROUP BY author ORDER BY COUNT(*) DESC,author LIMIT 8"));
            try(Cursor c=sql.rawQuery("PRAGMA integrity_check",null)){assertTrue(c.moveToFirst());assertEquals("ok",c.getString(0));}
        }finally{migrated.close();ctx.deleteDatabase("telegram_"+key+".db");}
    }
}
