package org.openarchive.telegram;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Compare the actual MessageDb visual page against the exact former SQL. */
@RunWith(AndroidJUnit4.class)
public final class VisualMediaQueryPerformanceTest {
    private static final String OLD="SELECT a.id,a.message_id,a.path,a.kind,m.author,m.date_text,m.body "+
        "FROM attachments a JOIN messages m ON a.message_id=m.id WHERE a.kind IN ('image','video') "+
        "ORDER BY a.message_id,a.id LIMIT ? OFFSET ?";
    private static List<List<String>> legacy(SQLiteDatabase d,int offset,int limit){
        List<List<String>> out=new ArrayList<>();
        try(Cursor c=d.rawQuery(OLD,new String[]{String.valueOf(limit),String.valueOf(Math.max(0,offset))})){
            while(c.moveToNext())out.add(Arrays.asList(c.getString(0),c.getString(1),c.getString(2),
                c.getString(3),c.getString(4),c.getString(5),c.getString(6)));
        }
        return out;
    }
    private static List<List<String>> actual(MessageDb db,int offset,int limit){
        List<List<String>> out=new ArrayList<>();
        for(MessageDb.Attachment a:db.mediaPage("visual",offset,limit))
            out.add(Arrays.asList(String.valueOf(a.id),String.valueOf(a.messageId),a.path,a.kind,a.author,a.date,a.body));
        return out;
    }
    private static double ms(long nanos){return nanos/1e6;}
    private static double median(long[] values){long[] sorted=values.clone();Arrays.sort(sorted);return ms(sorted[sorted.length/2]);}

    @Test public void actualVisualPagesMatchLegacyAtEveryBoundaryAndMeasureLatency(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="visual_query_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase d=db.getWritableDatabase();
            assertEquals(legacy(d,0,30),actual(db,0,30));
            // First test one-kind and repeated-message ordering, null payloads and orphans.
            d.execSQL("INSERT INTO messages(id,author,date_text,body) VALUES(5,NULL,NULL,NULL)");
            d.execSQL("INSERT INTO messages(id,author,date_text,body) VALUES(20,'A','2026-01-01','text')");
            d.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(100,5,'p100','image'),(10,5,'p10','image'),(2,7,'orphan','image'),(1,20,'p1','image'),(4,5,'p4','voice')");
            for(int offset:new int[]{-1,0,1,2,3,50})
                for(int limit:new int[]{-1,0,1,2,30})
                    assertEquals(legacy(d,offset,limit),actual(db,offset,limit));
            d.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(9,5,'video9','video'),(8,20,'video8','video'),(3,8,'orphanVideo','video')");
            for(int offset:new int[]{-1,0,1,2,3,4,5,50})
                for(int limit:new int[]{-1,0,1,2,30})
                    assertEquals(legacy(d,offset,limit),actual(db,offset,limit));
            d.execSQL("DELETE FROM attachments");d.execSQL("DELETE FROM messages");
            final int messageCount=20000,attachmentCount=40000;
            Random random=new Random(44);
            d.beginTransaction();
            try(SQLiteStatement m=d.compileStatement("INSERT INTO messages(id,author,date_text,body) VALUES(?,?,?,?)");
                SQLiteStatement a=d.compileStatement("INSERT INTO attachments(id,message_id,path,kind) VALUES(?,?,?,?)")){
                for(int i=1;i<=messageCount;i++){
                    m.bindLong(1,i);m.bindString(2,"A"+i%3);m.bindString(3,"2026-01-01");
                    m.bindString(4,"Synthetic caption "+i+" text for visual preview and source fidelity.");
                    m.executeInsert();
                }
                String[] kinds={"image","video","round","audio","voice","file"};
                for(int i=1;i<=attachmentCount;i++){
                    a.bindLong(1,i);a.bindLong(2,1+random.nextInt(messageCount+50));
                    a.bindString(3,"fixture/"+i);a.bindString(4,kinds[random.nextInt(kinds.length)]);
                    a.executeInsert();
                }
                d.setTransactionSuccessful();
            }finally{d.endTransaction();}
            int visualCount=legacy(d,0,-1).size();
            assertTrue(visualCount>10000);
            for(int i=0;i<60;i++){
                int offset=random.nextInt(visualCount+50),limit=random.nextInt(75);
                assertEquals("offset="+offset+" limit="+limit,legacy(d,offset,limit),actual(db,offset,limit));
            }
            for(int offset:new int[]{0,visualCount/4,visualCount*3/4,visualCount-30}){
                List<List<String>> expected=legacy(d,offset,30);
                assertEquals(expected,actual(db,offset,30));
                long[] before=new long[5],after=new long[5];
                for(int i=0;i<5;i++){
                    if(i%2==0){
                        long t=SystemClock.elapsedRealtimeNanos();assertEquals(expected,legacy(d,offset,30));before[i]=SystemClock.elapsedRealtimeNanos()-t;
                        t=SystemClock.elapsedRealtimeNanos();assertEquals(expected,actual(db,offset,30));after[i]=SystemClock.elapsedRealtimeNanos()-t;
                    }else{
                        long t=SystemClock.elapsedRealtimeNanos();assertEquals(expected,actual(db,offset,30));after[i]=SystemClock.elapsedRealtimeNanos()-t;
                        t=SystemClock.elapsedRealtimeNanos();assertEquals(expected,legacy(d,offset,30));before[i]=SystemClock.elapsedRealtimeNanos()-t;
                    }
                }
                Log.i("TG_ARCHIVE_BENCH","fixture=visual_40000; count="+visualCount+"; offset="+offset+
                    "; legacy_p50_ms="+median(before)+"; indexed_p50_ms="+median(after));
            }
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");}
    }
}
