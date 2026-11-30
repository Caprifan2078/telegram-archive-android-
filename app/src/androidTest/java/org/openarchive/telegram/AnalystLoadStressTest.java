package org.openarchive.telegram;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnalystLoadStressTest {
    @Test public void repeatedReadOnlyRetrievalOnThirtyThousandMessages(){
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="stress_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(context,key);
        final int count=30000;
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long early=0,late=0;
            sql.beginTransaction();
            try{
                for(int i=0;i<count;i++){
                    long id=db.stage(sql,i%2==0?"Анна":"Борис","2026-02-01 12:00",
                        i==1?"ноутбук ранняя запись":i==count-2?"ноутбук поздняя запись":"Обычная запись "+i,null,"");
                    if(i==1)early=id;if(i==count-2)late=id;
                }
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
            File file=context.getDatabasePath(DeepChatContext.dbName(key));
            long start=SystemClock.elapsedRealtime();
            long[] times=new long[12];
            for(int i=0;i<times.length;i++){
                long t=SystemClock.elapsedRealtime();
                DeepChatContext result=DeepChatContext.read(file,"ноутбук",new AtomicBoolean());
                assertEquals(count,result.total);
                assertTrue(result.hasTopicEvidence);
                assertTrue(result.sources.size()<=DeepChatContext.MAX_SOURCES);
                final long a=early,b=late;
                assertTrue(result.sources.stream().anyMatch(x->x.id==a));
                assertTrue(result.sources.stream().anyMatch(x->x.id==b));
                assertTrue(result.prompt("ноутбук").length()<=DeepChatContext.MAX_PROMPT_CHARS);
                times[i]=SystemClock.elapsedRealtime()-t;
            }
            java.util.Arrays.sort(times);
            assertEquals(count,db.totalMessages());
            Runtime runtime=Runtime.getRuntime();
            android.util.Log.i("AnalystPerf","stress rows="+count+" repetitions="+times.length+" elapsed_ms="+(SystemClock.elapsedRealtime()-start)+" median_ms="+times[6]+" max_ms="+times[11]+" java_heap_used="+(runtime.totalMemory()-runtime.freeMemory()));
        }finally{db.close();context.deleteDatabase(DeepChatContext.dbName(key));}
    }
}
