package org.openarchive.telegram;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class AnalyticsCancellationRegressionTest {
    @Test public void abandonedReportStopsAndDatabaseRemainsUsable(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="cancel_"+UUID.randomUUID().toString().replace("-","");
        MessageDb source=new MessageDb(ctx,key);
        try{
            android.database.sqlite.SQLiteDatabase db=source.getWritableDatabase();
            db.beginTransaction();
            try{
                for(int i=0;i<1000;i++)db.execSQL("INSERT INTO messages(id,author,date_text,body) VALUES(?,?,?,?)",new Object[]{i+1,"Synthetic","2026-01-01","test"});
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            AtomicInteger checks=new AtomicInteger();
            try{source.analytics(()->checks.incrementAndGet()>=4);fail("obsolete analytics not cancelled");}
            catch(CancellationException expected){}
            assertEquals(4,checks.get());
            assertEquals(1000,source.totalMessages());
            assertEquals(1000,source.analytics().totalMessages);
        }finally{source.close();ctx.deleteDatabase("telegram_"+key+".db");}
    }
}
