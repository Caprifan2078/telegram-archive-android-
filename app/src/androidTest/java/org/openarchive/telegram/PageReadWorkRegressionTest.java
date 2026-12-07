package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual search statistics and latest-only queued gallery reads on a synthetic archive. */
@RunWith(AndroidJUnit4.class)
public final class PageReadWorkRegressionTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static final String TERM="speedfixture";
    private static final class ProbeDb extends MessageDb{
        final AtomicInteger termCounts=new AtomicInteger(),statsCalls=new AtomicInteger();
        final ConcurrentLinkedQueue<Integer> visualOffsets=new ConcurrentLinkedQueue<>();
        ProbeDb(Context c,String key){super(c,key);}
        @Override int count(String q,boolean deep,String author,boolean onlyMedia,boolean favorites){
            if(TERM.equals(q))termCounts.incrementAndGet();
            return super.count(q,deep,author,onlyMedia,favorites);
        }
        @Override SearchStats searchStats(String q,boolean deep,String author,boolean onlyMedia){
            if(TERM.equals(q))statsCalls.incrementAndGet();
            return super.searchStats(q,deep,author,onlyMedia);
        }
        @Override List<Attachment> mediaPage(String kind,int offset,int limit){
            if("visual".equals(kind))visualOffsets.add(offset);
            return super.mediaPage(kind,offset,limit);
        }
    }
    private static Field field(String n)throws Exception{
        Field f=MainActivity.class.getDeclaredField(n);f.setAccessible(true);return f;
    }
    private static Object get(MainActivity a,String n)throws Exception{return field(n).get(a);}
    private static void set(MainActivity a,String n,Object v)throws Exception{field(n).set(a,v);}
    private static void invoke(MainActivity a,String n,Class<?>[] types,Object... args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(n,types);m.setAccessible(true);m.invoke(a,args);
    }
    private static void await(CountDownLatch latch,String message)throws Exception{
        assertTrue(message,latch.await(20,TimeUnit.SECONDS));
    }
    private void settle(ExecutorService worker)throws Exception{
        CountDownLatch end=new CountDownLatch(1);worker.execute(end::countDown);
        await(end,"foreground queue did not drain");inst.waitForIdleSync();
    }

    @Test public void actualSearchUsesOneCountAndFastSeekSkipsObsoletePages()throws Exception{
        MainActivity a=rule.getActivity();
        String key="pageread_"+UUID.randomUUID().toString().replace("-","");
        ProbeDb synthetic=new ProbeDb(a,key);
        ExecutorService worker=(ExecutorService)get(a,"worker");
        Map<String,Object> before=new LinkedHashMap<>();
        CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
        try{
            SQLiteDatabase sql=synthetic.getWritableDatabase();
            for(int i=1;i<=200;i++){
                long id=synthetic.stage(sql,i%2==0?"Alice":"Bob","2026-12-01 10:00",TERM+" "+TERM+" item "+i,null,"");
                synthetic.stageAttachment(sql,id,"fixture/"+i,i%2==0?"image":"video");
            }
            synthetic.publishStaged(sql);
            settle(worker);settle(worker);
            inst.runOnMainSync(()->{
                try{
                    for(String n:new String[]{"db","folder","activeKey","home","screen","q","byAuthor","deep","onlyMedia","searchOffset","searchLoaded","mediaKind","mediaOffset"})
                        before.put(n,get(a,n));
                    set(a,"db",synthetic);set(a,"folder",null);set(a,"activeKey",key);
                    set(a,"home",false);set(a,"screen","search");set(a,"q",TERM);
                    set(a,"byAuthor","Alice");set(a,"deep",false);set(a,"onlyMedia",true);
                    set(a,"searchOffset",0);set(a,"searchLoaded",30);
                    invoke(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            settle(worker);settle(worker);
            inst.runOnMainSync(()->{
                try{
                    assertEquals(200,get(a,"total"));
                    String text=((TextView)get(a,"status")).getText().toString();
                    assertTrue(text,text.contains("Сообщений: 200")&&text.contains("»: 400"));
                    set(a,"deep",true);set(a,"searchOffset",0);set(a,"searchLoaded",30);
                    invoke(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            settle(worker);settle(worker);
            inst.runOnMainSync(()->{
                try{
                    assertEquals(100,get(a,"total"));
                    String text=((TextView)get(a,"status")).getText().toString();
                    assertTrue(text,text.contains("Сообщений: 100")&&text.contains("»: 200"));
                    assertEquals("quick and deep each read stats once",2,synthetic.statsCalls.get());
                    assertEquals("No duplicate term count query",0,synthetic.termCounts.get());
                    set(a,"screen","media");set(a,"mediaKind","visual");set(a,"mediaOffset",0);
                    invoke(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            settle(worker);settle(worker);
            inst.runOnMainSync(()->{
                try{assertEquals(200,get(a,"mediaTotal"));assertEquals(0,get(a,"mediaWindowStart"));}
                catch(Exception e){throw new AssertionError(e);}
            });
            worker.execute(()->{
                entered.countDown();
                try{release.await(30,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
            });
            await(entered,"foreground blocker did not start");
            synthetic.visualOffsets.clear();
            final float[] fractions={.55f,.70f,.91f};
            int first=MediaFastScroller.indexForFraction(fractions[0],200);
            int second=MediaFastScroller.indexForFraction(fractions[1],200);
            int last=MediaFastScroller.indexForFraction(fractions[2],200);
            inst.runOnMainSync(()->{
                try{
                    for(float fraction:fractions)invoke(a,"jumpToMediaFraction",new Class<?>[]{float.class},fraction);
                }catch(Exception e){throw new AssertionError(e);}
            });
            release.countDown();settle(worker);settle(worker);
            assertFalse("Obsolete first page was actually read",synthetic.visualOffsets.contains(first));
            assertFalse("Obsolete second page was actually read",synthetic.visualOffsets.contains(second));
            assertTrue("Latest requested page was not read: "+synthetic.visualOffsets,synthetic.visualOffsets.contains(last));
            inst.runOnMainSync(()->{
                try{
                    assertTrue((int)get(a,"mediaWindowStart")<=last);
                    assertTrue((int)get(a,"mediaLoaded")>last);
                }catch(Exception e){throw new AssertionError(e);}
            });
        }finally{
            release.countDown();
            inst.runOnMainSync(()->{
                try{
                    if(!before.isEmpty()){
                        for(Map.Entry<String,Object> entry:before.entrySet())set(a,entry.getKey(),entry.getValue());
                        invoke(a,"showPage",new Class<?>[0]);
                    }
                }catch(Exception e){throw new AssertionError(e);}
            });
            settle(worker);synthetic.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }
}
