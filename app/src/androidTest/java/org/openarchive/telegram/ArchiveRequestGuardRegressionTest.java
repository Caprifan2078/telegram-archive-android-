package org.openarchive.telegram;
import android.app.Instrumentation;
import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ArchiveRequestGuardRegressionTest {
    @Rule public ActivityTestRule<MainActivity> activity=new ActivityTestRule<>(MainActivity.class);
    @Test public void sameIdFromOtherArchiveAndStaleGenerationAreRejected()throws Exception{
        MainActivity a=activity.getActivity();
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        Context ctx=inst.getTargetContext();
        String key=UUID.randomUUID().toString().replace("-","");
        MessageDb other=new MessageDb(ctx,key);
        try{
            inst.runOnMainSync(()->{
                try{
                    Field db=MainActivity.class.getDeclaredField("db");db.setAccessible(true);
                    Field epoch=MainActivity.class.getDeclaredField("loadToken");epoch.setAccessible(true);
                    Method current=MainActivity.class.getDeclaredMethod("currentArchiveRequest",MessageDb.class,int.class);
                    current.setAccessible(true);
                    MessageDb source=(MessageDb)db.get(a);int token=epoch.getInt(a);
                    assertNotNull(source);
                    assertEquals(true,current.invoke(a,source,token));
                    assertEquals(false,current.invoke(a,source,token-1));
                    assertEquals(false,current.invoke(a,other,token));
                }catch(Exception e){throw new AssertionError(e);}
            });
        }finally{other.close();ctx.deleteDatabase("telegram_"+key+".db");}
    }
}
