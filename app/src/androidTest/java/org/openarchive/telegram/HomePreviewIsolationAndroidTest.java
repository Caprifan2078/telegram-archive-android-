package org.openarchive.telegram;

import android.app.Instrumentation;
import android.database.sqlite.SQLiteDatabase;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real Activity preview read and deterministic queue isolation, no private archives. */
@RunWith(AndroidJUnit4.class)
public final class HomePreviewIsolationAndroidTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();

    private static Field field(String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static void await(CountDownLatch latch,String message)throws Exception{
        assertTrue(message,latch.await(15,TimeUnit.SECONDS));
    }
    private static Runnable blocker(CountDownLatch entered,CountDownLatch release){
        return ()->{
            entered.countDown();
            try{release.await(30,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
        };
    }

    @Test public void foregroundAndHomeReadsCannotBlockEachOthersQueues()throws Exception{
        MainActivity a=rule.getActivity();
        String key="qa_preview_"+UUID.randomUUID().toString().replace("-","");
        String dbName="telegram_"+key+".db";
        File file=a.getDatabasePath(dbName);assertTrue(file.getParentFile().isDirectory()||file.getParentFile().mkdirs());
        try(SQLiteDatabase fixture=SQLiteDatabase.openOrCreateDatabase(file,null)){
            fixture.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY,date_text TEXT,body TEXT,media TEXT)");
            fixture.execSQL("INSERT INTO messages VALUES(1,'2026-12-01 10:00','fixture preview',NULL)");
        }
        ExecutorService foreground=(ExecutorService)field("worker").get(a);
        CountDownLatch foregroundEntered=new CountDownLatch(1),releaseForeground=new CountDownLatch(1);
        CountDownLatch homeEntered=new CountDownLatch(1),releaseHome=new CountDownLatch(1);
        CountDownLatch actualPreview=new CountDownLatch(1),foregroundReady=new CountDownLatch(1);
        AtomicReference<TextView> target=new AtomicReference<>();
        AtomicReference<Boolean> priorHome=new AtomicReference<>();
        Method preview=MainActivity.class.getDeclaredMethod("loadHomePreview",String.class,TextView.class,int.class);
        preview.setAccessible(true);
        try{
            foreground.execute(blocker(foregroundEntered,releaseForeground));
            await(foregroundEntered,"foreground blocker did not start");
            // Production loadHomePreview must succeed while foreground work is blocked.
            inst.runOnMainSync(()->{
                try{
                    priorHome.set(field("home").getBoolean(a));field("home").setBoolean(a,true);
                    TextView v=new TextView(a);target.set(v);
                    ((LinearLayout)field("list").get(a)).addView(v);
                    v.addTextChangedListener(new TextWatcher(){
                        public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                        public void onTextChanged(CharSequence s,int start,int before,int count){
                            if(s.toString().startsWith("fixture preview"))actualPreview.countDown();
                        }
                        public void afterTextChanged(Editable e){}
                    });
                    preview.invoke(a,key,v,field("loadToken").getInt(a));
                }catch(Exception e){throw new AssertionError(e);}
            });
            await(actualPreview,"home preview was blocked by foreground queue");
            releaseForeground.countDown();
            inst.runOnMainSync(()->{
                try{
                    HomePreviewQueue q=(HomePreviewQueue)field("homePreviewQueue").get(a);
                    q.submit(field("loadToken").getInt(a),blocker(homeEntered,releaseHome));
                }catch(Exception e){throw new AssertionError(e);}
            });
            await(homeEntered,"home preview blocker did not start");
            foreground.execute(foregroundReady::countDown);
            await(foregroundReady,"foreground work was blocked by home previews");
        }finally{
            releaseForeground.countDown();releaseHome.countDown();
            inst.runOnMainSync(()->{
                try{
                    TextView v=target.get();if(v!=null&&v.getParent() instanceof LinearLayout)((LinearLayout)v.getParent()).removeView(v);
                    if(priorHome.get()!=null)field("home").setBoolean(a,priorHome.get());
                }catch(Exception e){throw new AssertionError(e);}
            });
            a.deleteDatabase(dbName);
        }
    }
}
