package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AnalyticsReadCancellationTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static Field field(String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static Object get(MainActivity a,String name)throws Exception{return field(name).get(a);}
    private static void set(MainActivity a,String name,Object value)throws Exception{field(name).set(a,value);}
    private static void show(MainActivity a)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod("showPage");m.setAccessible(true);m.invoke(a);
    }
    private void idle(ExecutorService worker)throws Exception{
        CountDownLatch done=new CountDownLatch(1);worker.execute(done::countDown);
        assertTrue(done.await(20,TimeUnit.SECONDS));inst.waitForIdleSync();
    }
    private static final class ProbeDb extends MessageDb {
        final CountDownLatch entered=new CountDownLatch(1),cancelled=new CountDownLatch(1);
        final AtomicBoolean stoppedBeforeSql=new AtomicBoolean();
        final AtomicReference<CancellationSignal> signal=new AtomicReference<>();
        ProbeDb(Context c,String key){super(c,key);}
        @Override ChatAnalytics.Snapshot analytics(CancellationSignal s){
            signal.set(s);
            s.setOnCancelListener(cancelled::countDown);entered.countDown();
            try{
                if(!cancelled.await(20,TimeUnit.SECONDS))throw new AssertionError("obsolete analytics was not cancelled");
            }catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
            finally{s.setOnCancelListener(null);}
            try{return super.analytics(s);}
            catch(OperationCanceledException expected){stoppedBeforeSql.set(true);throw expected;}
        }
    }
    @Test public void navigationCancelsRunningAnalyticsAndReadsNextPage()throws Exception{
        MainActivity a=rule.getActivity();String key="analyticscancel_"+UUID.randomUUID().toString().replace("-","");
        ProbeDb db=new ProbeDb(a,key);
        ExecutorService worker=(ExecutorService)get(a,"worker");
        Map<String,Object> before=new LinkedHashMap<>();
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<25;i++)db.stage(sql,"QA","2026-12-01 10:00","cancel fixture "+i,null,"");
            db.publishStaged(sql);idle(worker);idle(worker);
            inst.runOnMainSync(()->{try{
                for(String n:new String[]{"db","folder","activeKey","home","screen","q","byAuthor","deep","onlyMedia","searchOffset","searchLoaded","lastAnalytics"})
                    before.put(n,get(a,n));
                set(a,"db",db);set(a,"folder",null);set(a,"activeKey",key);
                set(a,"home",false);set(a,"screen","analytics");set(a,"lastAnalytics",null);show(a);
            }catch(Exception e){throw new AssertionError(e);}});
            assertTrue("analytics did not start",db.entered.await(20,TimeUnit.SECONDS));
            inst.runOnMainSync(()->{try{
                set(a,"screen","search");set(a,"q","fixture");set(a,"byAuthor","");
                set(a,"deep",false);set(a,"onlyMedia",false);set(a,"searchOffset",0);set(a,"searchLoaded",30);show(a);
            }catch(Exception e){throw new AssertionError(e);}});
            assertTrue("signal not cancelled",db.cancelled.await(5,TimeUnit.SECONDS));
            idle(worker);idle(worker);
            assertTrue(db.stoppedBeforeSql.get());assertTrue(db.signal.get().isCanceled());
            inst.runOnMainSync(()->{try{
                assertNull(get(a,"lastAnalytics"));
                assertEquals(25,get(a,"total"));
                assertTrue(((TextView)get(a,"status")).getText().toString().contains("Сообщений: 25"));
            }catch(Exception e){throw new AssertionError(e);}});
            assertEquals(25,db.totalMessages());
        }finally{
            CancellationSignal s=db.signal.get();if(s!=null)s.cancel();
            inst.runOnMainSync(()->{try{
                for(Map.Entry<String,Object> e:before.entrySet())set(a,e.getKey(),e.getValue());
                if(!before.isEmpty())show(a);
            }catch(Exception e){throw new AssertionError(e);}});
            idle(worker);db.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }
    @Test public void cancelledReadCannotReturnPartialDataAndFreshReadStillWorks(){
        Context c=inst.getTargetContext();String key=UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<100;i++){
                long id=db.stage(sql,i%2==0?"Alice":"Bob","2026-12-01 10:00","alpha beta",null,"");
                if(i%2==0)db.stageAttachment(sql,id,"photo/"+i+".jpg","image");
            }
            db.publishStaged(sql);
            CancellationSignal signal=new CancellationSignal();signal.cancel();
            try{db.analytics(signal);fail("cancelled report returned");}catch(OperationCanceledException expected){}
            ChatAnalytics.Snapshot regular=db.analytics(),fresh=db.analytics(new CancellationSignal());
            assertEquals(100,fresh.totalMessages);assertEquals(200,fresh.totalWords);assertEquals(50,fresh.totalMedia);
            assertEquals(regular.days,fresh.days);assertEquals(regular.types,fresh.types);
            assertEquals(regular.totalCharacters,fresh.totalCharacters);assertEquals(100,db.totalMessages());
        }finally{db.close();c.deleteDatabase("telegram_"+key+".db");}
    }
}
