package org.openarchive.telegram;

import android.app.Instrumentation;
import android.database.sqlite.SQLiteDatabase;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Tap real analytics sections with a disposable two-author Telegram-style archive. */
@RunWith(AndroidJUnit4.class)
public final class AnalyticsSectionNavigationRegressionTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation instrument=InstrumentationRegistry.getInstrumentation();

    private Object field(MainActivity activity,String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity);
    }
    private void put(MainActivity activity,String name,Object v)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(activity,v);
    }
    private Object invoke(MainActivity activity,String name)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name);m.setAccessible(true);return m.invoke(activity);
    }
    private View find(View v,String label,boolean description){
        // Clickable analytics word rows are ViewGroups, not only TextViews.
        if(description&&label.equals(String.valueOf(v.getContentDescription())))return v;
        if(!description&&v instanceof TextView){
            TextView t=(TextView)v;
            if(label.equals(t.getText().toString()))return t;
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View hit=find(group.getChildAt(i),label,description);
                if(hit!=null)return hit;
            }
        }
        return null;
    }
    private View has(MainActivity a,String label){
        return find(a.getWindow().getDecorView(),label,false);
    }
    private void navigate(MainActivity a,String label,String expectedSection)throws Exception{
        instrument.runOnMainSync(()->{
            try{
                View chip=find(a.getWindow().getDecorView(),"Раздел анализа: "+label,true);
                assertNotNull("Missing section navigation "+label,chip);
                assertTrue("Tab must be clickable: "+label,chip.isClickable());
                chip.performClick();
                assertEquals(expectedSection,field(a,"analyticsSection"));
                View active=find(a.getWindow().getDecorView(),"Раздел анализа: "+label,true);
                assertNotNull("Current tab must remain after render",active);
                assertTrue("Chosen section should be selected",active.isSelected());
                assertTrue("Chosen tab must stay visible",active.isShown());
            }catch(Exception e){throw new AssertionError(e);}
        });
        instrument.waitForIdleSync();
    }
    private void idle(MainActivity a)throws Exception{
        CountDownLatch wait=new CountDownLatch(1);
        ((ExecutorService)field(a,"worker")).execute(wait::countDown);
        assertTrue("Analytics SQLite work stalled",wait.await(20,TimeUnit.SECONDS));
        instrument.waitForIdleSync();
    }

    @Test public void allStatisticsStayReachableWithoutOneEnormousScreen()throws Exception{
        MainActivity a=rule.getActivity();
        String key="qa_analytics_sections_"+UUID.randomUUID().toString().replace("-","");
        MessageDb synthetic=new MessageDb(a,key);
        SQLiteDatabase sql=synthetic.getWritableDatabase();
        synthetic.clearStage(sql);
        for(int i=0;i<42;i++){
            int day=i/5+1;
            synthetic.stage(sql,i%2==0?"Анна":"Борис",
                String.format(java.util.Locale.ROOT,"2026-11-%02d %02d:30:00",day,10+(i%5)),
                i%2==0?"Встретимся завтра?":"Хорошо, до встречи!",null,"");
        }
        synthetic.publishStaged(sql);
        Object db=field(a,"db"),keyBefore=field(a,"activeKey"),
            nameBefore=field(a,"activeName"),home=field(a,"home"),
            screen=field(a,"screen"),section=field(a,"analyticsSection");
        try{
            instrument.runOnMainSync(()->{
                try{
                    put(a,"db",synthetic);put(a,"activeKey",key);put(a,"activeName","QA Analytics");
                    put(a,"home",false);put(a,"screen","analytics");
                    put(a,"analyticsSection","overview");invoke(a,"showPage");
                }catch(Exception error){throw new AssertionError(error);}
            });
            idle(a);
            instrument.runOnMainSync(()->{
                assertNull("No redundant giant hero below the app bar",has(a,"ЛОКАЛЬНАЯ СТАТИСТИКА"));
                assertNotNull(has(a,"Сводка"));
                // Five tabs must fit in one accessible row on a 360dp phone.
                String[] labels={"Обзор","Графики","Ритм","Участники","Медиа и слова"};
                View first=find(a.getWindow().getDecorView(),"Раздел анализа: Обзор",true);
                assertNotNull(first);
                for(String label:labels){
                    View tab=find(a.getWindow().getDecorView(),"Раздел анализа: "+label,true);
                    assertNotNull("Missing section "+label,tab);
                    assertSame("All five tabs belong in one compact row",first.getParent(),tab.getParent());
                    assertTrue("A compact tab should not consume 60dp of height",
                        tab.getHeight()<=Math.round(50*a.getResources().getDisplayMetrics().density));
                }
                assertNull("Heatmap must be lazy",has(a,"Тепловая карта · день недели × час"));
                assertNull("Participants must be lazy",has(a,"Кто сколько написал"));
            });
            // A real click opens the analyst; a colored preset runs the SQLite query.
            androidx.test.uiautomator.UiDevice device=androidx.test.uiautomator.UiDevice.getInstance(instrument);
            instrument.runOnMainSync(()->{
                View entry=has(a,"Задать вопрос о переписке");
                assertNotNull("Analyst entry missing",entry);entry.performClick();
            });
            try{
                AnalyticsUiProbe.require(device,androidx.test.uiautomator.By.text("Аналитик переписки"),"Analyst dialog title must be visible");
                androidx.test.uiautomator.UiObject2 preset=device.wait(androidx.test.uiautomator.Until.findObject(
                    androidx.test.uiautomator.By.desc("Готовый вопрос: Кто первый написал?")),10000);
                assertNotNull("Ready-made question missing",preset);preset.click();
                idle(a);
                assertNotNull("Answer must contain actual synthetic author",device.wait(
                    androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.textContains("Анна · 2026-11-01 10:30:00")),10000));
                assertNotNull("Answer must have a source message",device.wait(
                    androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.textContains("Открыть сообщение")),10000));
            }finally{
                androidx.test.uiautomator.UiObject2 close=device.wait(androidx.test.uiautomator.Until.findObject(
                    androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("Закрыть",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE))),5000);
                if(close!=null)close.click();else device.pressBack();
                instrument.waitForIdleSync();
            }
            navigate(a,"Графики","trends");
            instrument.runOnMainSync(()->{
                assertNotNull(has(a,"Графики активности"));
                assertNotNull(has(a,"Вся история переписки · по годам"));
                assertNull(has(a,"Тепловая карта · день недели × час"));
            });
            navigate(a,"Ритм","rhythm");
            instrument.runOnMainSync(()->{
                assertNotNull(has(a,"Тепловая карта · день недели × час"));
                assertNull(has(a,"Вся история переписки · по годам"));
                View fullDay=find(a.getWindow().getDecorView(),
                    "Активность за 24 часа · максимум 9 сообщений в час",true);
                assertTrue("Actual 24-hour overview must be present",fullDay instanceof HourlyActivityChart);
                assertTrue("Full-day plot must fit the screen",fullDay.getWidth()>0&&fullDay.getWidth()<=a.getResources().getDisplayMetrics().widthPixels);
                assertNotNull("Peak visible without horizontal scrolling",has(a,"Пик: 10:00–11:59 · по 9 сообщений в час"));
                View toggle=find(a.getWindow().getDecorView(),"Развернуть точные значения по часам",true);
                assertNotNull("Exact hour disclosure is required",toggle);
                assertNull("Do not build the detailed scroll chart before it is opened",
                    find(a.getWindow().getDecorView(),"23:00–23:59: 0 сообщений",true));
                assertTrue(toggle.performClick());
                View zero=find(a.getWindow().getDecorView(),"23:00–23:59: 0 сообщений",true);
                View busy=find(a.getWindow().getDecorView(),"10:00–10:59: 9 сообщений",true);
                assertNotNull("Last hour remains reachable",zero);assertNotNull("Actual SQL count preserved",busy);
                assertTrue(zero.performClick());assertNotNull(has(a,"23:00–23:59 · 0 сообщений"));
                assertTrue(busy.performClick());assertNotNull(has(a,"10:00–10:59 · 9 сообщений"));
                assertTrue(toggle.performClick());assertFalse("Collapsed detail must be hidden",busy.isShown());
            });
            navigate(a,"Участники","people");
            instrument.runOnMainSync(()->{
                assertNotNull(has(a,"Кто сколько написал"));
                assertNotNull(has(a,"Интервал между сообщениями участников"));
                assertNull("Session details must not overload the initial page",has(a,"Сессий (пауза от 6 ч / разрыв)"));
                View rhythm=has(a,"Сессии и подробности  ▾");
                assertNotNull("Detailed session metrics remain discoverable",rhythm);
                rhythm.performClick();
                assertNotNull(has(a,"Сессий (пауза от 6 ч / разрыв)"));
                assertNotNull(has(a,"Сессий с несколькими авторами"));
                rhythm.performClick();
                assertFalse("Collapsed details must be hidden",has(a,"Сессий (пауза от 6 ч / разрыв)").isShown());
                assertNull(has(a,"Самые частые слова"));
                View details=has(a,"Подробности  ▾");
                assertNotNull("Participant breakdown must remain available on tap",details);
                details.performClick();
                assertNotNull("Expanded participant must show media breakdown",
                    has(a,"Вложений пока нет"));
            });
            navigate(a,"Медиа и слова","content");
            instrument.runOnMainSync(()->{
                assertNotNull(has(a,"Медиатека по типам"));
                assertNotNull("Empty attachments should not show eight zero rows",
                    has(a,"В этой переписке пока нет медиа и файлов."));
                assertNull("Zero-only media categories waste screen space",has(a,"Обычные видео"));
                assertNotNull(has(a,"Самые частые слова"));
                assertNotNull("Vocabulary should default to meaningful words",
                    has(a,"Значимые слова · показать все  ▾"));
                View keyword=find(a.getWindow().getDecorView(),
                    "Найти слово «встретимся» в переписке. Употреблено 21 раз",true);
                assertNotNull("Words must become interactive ranked bars",keyword);
                assertTrue("Ranked word rows should be clickable",keyword.isClickable());
                assertNull(has(a,"Графики активности"));
                try{
                    assertEquals(Boolean.TRUE,invoke(a,"backWithinHistory"));
                    assertEquals("overview",field(a,"analyticsSection"));
                    assertNotNull(has(a,"Сводка"));
                }catch(Exception e){throw new AssertionError(e);}
            });
            assertEquals("Browsing analysis must not modify messages",42,synthetic.totalMessages());
        }finally{
            idle(a);
            instrument.runOnMainSync(()->{
                try{
                    put(a,"db",db);put(a,"activeKey",keyBefore);put(a,"activeName",nameBefore);
                    put(a,"home",home);put(a,"screen",screen);put(a,"analyticsSection",section);
                    invoke(a,"showPage");
                }catch(Exception error){throw new AssertionError(error);}
            });
            synthetic.close();a.deleteDatabase("telegram_"+key+".db");
        }
    }
}
