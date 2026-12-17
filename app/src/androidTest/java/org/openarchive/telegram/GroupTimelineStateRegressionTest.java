package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Multi-timeline saved-state restore and older-page targeting on a real Android activity. */
@RunWith(AndroidJUnit4.class)
public final class GroupTimelineStateRegressionTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static Object field(MainActivity a,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
    }
    private static void set(MainActivity a,String name,Object value)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    private static void call(MainActivity a,String name,String argument)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,String.class);
        m.setAccessible(true);m.invoke(a,argument);
    }
    private void idle(MainActivity a)throws Exception{
        CountDownLatch latch=new CountDownLatch(1);
        ((ExecutorService)field(a,"worker")).execute(latch::countDown);
        assertTrue("Timeline query should finish",latch.await(20,TimeUnit.SECONDS));
        inst.waitForIdleSync();
    }
    private static View find(View node,String exact){
        if(node instanceof TextView&&exact.equals(((TextView)node).getText().toString()))return node;
        if(node instanceof ViewGroup){
            ViewGroup group=(ViewGroup)node;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),exact);if(found!=null)return found;
            }
        }
        return null;
    }
    private static void seed(MainActivity a,String key,int count,int dayStart,String time,String prefix)throws Exception{
        MessageDb db=new MessageDb(a,key);
        try{
            SQLiteDatabase x=db.getWritableDatabase();
            for(int i=0;i<count;i++){
                String date=LocalDate.of(2025,1,1).plusDays(dayStart+i).format(DATE)+" "+time;
                db.stage(x,prefix,date,prefix+"-"+i,null,"");
            }
            db.publishStaged(x);
        }finally{db.close();}
    }
    private static JSONArray registry(String first,String second)throws Exception{
        return new JSONArray()
            .put(new JSONObject().put("key",first).put("name","Первый"))
            .put(new JSONObject().put("key",second).put("name","Второй"));
    }
    private static String prepareGroup(SharedPreferences prefs,String first,String second)throws Exception{
        prefs.edit().putString(MultiConversationRegistry.PREF_KEY,"[]").commit();
        String group=MultiConversationRegistry.create(prefs,"Группа QA");
        MultiConversationRegistry.add(prefs,group,first,"Первый",new HashSet<>(Arrays.asList(first,second)));
        MultiConversationRegistry.add(prefs,group,second,"Второй",new HashSet<>(Arrays.asList(first,second)));
        return group;
    }
    private static void open(MainActivity a,JSONArray archives,String group)throws Exception{
        set(a,"archives",archives);
        call(a,"openMultiTimeline",group);
    }
    @Test public void timelineStateSurvivesRecreation()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            AtomicReference<MainActivity> ref=new AtomicReference<>();
            scenario.onActivity(a->ref.set(a));
            MainActivity a=ref.get();idle(a);
            SharedPreferences prefs=a.getPreferences(Context.MODE_PRIVATE);
            String oldGroups=prefs.getString(MultiConversationRegistry.PREF_KEY,null);
            String oldRegistry=prefs.getString("archive_registry",null);
            String first=UUID.randomUUID().toString().replace("-","");
            String second=UUID.randomUUID().toString().replace("-","");
            try{
                seed(a,first,40,0,"10:00:00","A");
                seed(a,second,40,40,"11:00:00","B");
                JSONArray synthetic=registry(first,second);
                String group=prepareGroup(prefs,first,second);
                inst.runOnMainSync(()->{
                    try{
                        prefs.edit().putString("archive_registry",synthetic.toString()).commit();
                        open(a,synthetic,group);
                    }catch(Exception e){throw new AssertionError(e);}
                });
                idle(a);
                inst.runOnMainSync(()->{
                    try{set(a,"multiTimelinePage",1);}
                    catch(Exception e){throw new AssertionError(e);}
                });
                scenario.recreate();
                AtomicReference<MainActivity> next=new AtomicReference<>();
                scenario.onActivity(b->next.set(b));
                MainActivity recreated=next.get();
                idle(recreated);
                scenario.onActivity(b->{
                    try{
                        assertEquals("multi_timeline",field(b,"screen"));
                        assertEquals(Boolean.FALSE,field(b,"home"));
                        assertEquals(group,field(b,"multiTimelineGroupId"));
                        assertEquals(GroupTimeline.PAGE_SIZE,field(b,"multiTimelinePerSource"));
                        assertEquals(1,field(b,"multiTimelinePage"));
                        assertNotNull("page 1 content is shown after recreation",find(b.getWindow().getDecorView(),"A-0"));
                        assertNull("page 0 content is not shown after recreation",find(b.getWindow().getDecorView(),"B-79"));
                    }catch(Exception e){throw new AssertionError(e);}
                });
            }finally{
                SharedPreferences.Editor restore=prefs.edit();
                if(oldGroups==null)restore.remove(MultiConversationRegistry.PREF_KEY);
                else restore.putString(MultiConversationRegistry.PREF_KEY,oldGroups);
                if(oldRegistry==null)restore.remove("archive_registry");
                else restore.putString("archive_registry",oldRegistry);
                restore.commit();
                a.deleteDatabase("telegram_"+first+".db");
                a.deleteDatabase("telegram_"+second+".db");
            }
        }
    }
    @Test public void loadingOlderOpensPageWithFirstNewEntry()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            AtomicReference<MainActivity> ref=new AtomicReference<>();
            scenario.onActivity(a->ref.set(a));
            MainActivity a=ref.get();idle(a);
            SharedPreferences prefs=a.getPreferences(Context.MODE_PRIVATE);
            String oldGroups=prefs.getString(MultiConversationRegistry.PREF_KEY,null);
            String oldRegistry=prefs.getString("archive_registry",null);
            String first=UUID.randomUUID().toString().replace("-","");
            String second=UUID.randomUUID().toString().replace("-","");
            try{
                seed(a,first,70,0,"10:00:00","A");
                seed(a,second,70,50,"11:00:00","B");
                JSONArray synthetic=registry(first,second);
                String group=prepareGroup(prefs,first,second);
                inst.runOnMainSync(()->{
                    try{open(a,synthetic,group);}
                    catch(Exception e){throw new AssertionError(e);}
                });
                idle(a);
                Set<String> before=new HashSet<>();
                List<GroupTimeline.Source> sources=Arrays.asList(
                    new GroupTimeline.Source(first,"Первый"),new GroupTimeline.Source(second,"Второй"));
                for(SharedMemories.Entry e:GroupTimeline.read(a,sources,GroupTimeline.PAGE_SIZE).items)
                    before.add(e.archiveKey+":"+e.messageId);
                GroupTimeline.Result full=GroupTimeline.read(a,sources,2*GroupTimeline.PAGE_SIZE);
                int firstNew=-1;
                for(int i=0;i<full.items.size();i++){
                    SharedMemories.Entry e=full.items.get(i);
                    if(!before.contains(e.archiveKey+":"+e.messageId)){firstNew=i;break;}
                }
                assertTrue("older messages must include new entries",firstNew>=0);
                int expectedPage=firstNew/GroupTimeline.PAGE_SIZE;
                int oldPages=Math.max(1,(before.size()+GroupTimeline.PAGE_SIZE-1)/GroupTimeline.PAGE_SIZE);
                assertEquals("fixture must put the first new entry on page 1",1,expectedPage);
                assertNotEquals("old code landing on the next page number must differ",oldPages,expectedPage);
                inst.runOnMainSync(()->{
                    try{
                        View button=find(a.getWindow().getDecorView(),"＋  Загрузить более ранние из каждого источника");
                        assertNotNull("load older button",button);
                        button.performClick();
                    }catch(Exception e){throw new AssertionError(e);}
                });
                idle(a);
                inst.runOnMainSync(()->{
                    try{
                        assertEquals(2*GroupTimeline.PAGE_SIZE,field(a,"multiTimelinePerSource"));
                        assertEquals(expectedPage,field(a,"multiTimelinePage"));
                        assertNotNull("first new entry row is visible on the landed page",
                            find(a.getWindow().getDecorView(),"B-59"));
                    }catch(Exception e){throw new AssertionError(e);}
                });
            }finally{
                SharedPreferences.Editor restore=prefs.edit();
                if(oldGroups==null)restore.remove(MultiConversationRegistry.PREF_KEY);
                else restore.putString(MultiConversationRegistry.PREF_KEY,oldGroups);
                if(oldRegistry==null)restore.remove("archive_registry");
                else restore.putString("archive_registry",oldRegistry);
                restore.commit();
                a.deleteDatabase("telegram_"+first+".db");
                a.deleteDatabase("telegram_"+second+".db");
            }
        }
    }
}
