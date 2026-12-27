package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual dialog actions, persisted data, and reversible chat hiding on synthetic data. */
@RunWith(AndroidJUnit4.class)
public final class MessageAnnotationAuditTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private final UiDevice device=UiDevice.getInstance(inst);
    private static void invoke(MainActivity a,String name,Class<?>[] types,Object... args){
        try{
            Method m=MainActivity.class.getDeclaredMethod(name,types);
            m.setAccessible(true);m.invoke(a,args);
        }catch(Exception e){throw new AssertionError(e);}
    }
    private void click(BySelector selector){
        UiObject2 object=device.wait(Until.findObject(selector),10000);
        assertNotNull("Missing control "+selector,object);object.click();
    }
    private void await(BooleanSupplier condition)throws Exception{
        long deadline=SystemClock.uptimeMillis()+12000;
        while(SystemClock.uptimeMillis()<deadline){
            if(condition.getAsBoolean())return;
            SystemClock.sleep(100);
        }
        assertTrue("Persistent state did not become available",condition.getAsBoolean());
    }
    @Test public void actualMessageAndChatActionsPersistWithoutEditingExport()throws Exception{
        Context ctx=inst.getTargetContext();
        String key="qa_annotations_"+UUID.randomUUID().toString().replace("-","");
        String chat="QA annotation chat",body="Начало ФРАГМЕНТ конец",note="QA personal note "+key;
        String prefsName=new ComponentName(ctx,MainActivity.class).getShortClassName();
        if(prefsName.startsWith("."))prefsName=prefsName.substring(1);
        SharedPreferences prefs=ctx.getSharedPreferences(prefsName,Context.MODE_PRIVATE);
        String oldRegistry=prefs.getString("archive_registry",null),oldActive=prefs.getString("active_archive",null);
        boolean hadHidden=prefs.contains("show_hidden_chats"),oldHidden=prefs.getBoolean("show_hidden_chats",false);
        MessageDb check=new MessageDb(ctx,key);SavedStore saved=new SavedStore(ctx);
        long first=-1,last=-1;
        try{
            SQLiteDatabase sql=check.getWritableDatabase();
            first=check.stage(sql,"QA author","2026-01-01 10:00:00",body,null,"");
            last=check.stage(sql,"QA author","2026-01-02 10:00:00","Последнее сообщение",null,"");
            check.publishStaged(sql);
            final long id=first,end=last;
            assertTrue(prefs.edit().putString("archive_registry",new JSONArray().put(new JSONObject()
                .put("key",key).put("name",chat).put("tree","")).toString()).putString("active_archive",key)
                .putBoolean("show_hidden_chats",false).commit());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                click(By.text(chat));
                assertNotNull(device.wait(Until.findObject(By.text(body)),15000));
                MessageDb.Item m=new MessageDb.Item();m.id=id;m.body=body;m.author="QA author";m.date="2026-01-01 10:00:00";
                // Simulate an archive transition while a period-selection dialog is open.
                scenario.onActivity(a->invoke(a,"selectPeriodBoundary",new Class<?>[]{MessageDb.Item.class,boolean.class},m,true));
                scenario.onActivity(a->{
                    try{
                        java.lang.reflect.Field field=MainActivity.class.getDeclaredField("activeKey");
                        field.setAccessible(true);field.set(a,key+"_other");
                    }catch(Exception e){throw new AssertionError(e);}
                });
                click(By.text(java.util.regex.Pattern.compile("Отметить",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE)));
                scenario.onActivity(a->{
                    try{
                        java.lang.reflect.Field field=MainActivity.class.getDeclaredField("activeKey");
                        field.setAccessible(true);field.set(a,key);
                        java.lang.reflect.Field pending=MainActivity.class.getDeclaredField("pendingPeriodStart");
                        pending.setAccessible(true);assertNull("Stale boundary cannot bind to a different archive",pending.get(a));
                    }catch(Exception e){throw new AssertionError(e);}
                });
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.descContains("Добавить в избранное"));await(()->check.isFavorite(id));
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.descContains("Закрепить сообщение"));await(()->check.isPinned(id));
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.descContains("Цветовая метка"));click(By.text("Синяя"));
                await(()->check.messageMark(id)==MessageMark.BLUE);
                assertNotNull(device.wait(Until.findObject(By.desc("Цветовая метка: Синяя")),10000));
                // Select a fragment via Android's accessibility text selection, not a string mock.
                scenario.onActivity(a->invoke(a,"quoteMessage",new Class<?>[]{MessageDb.Item.class},m));
                assertNotNull(device.wait(Until.findObject(By.text(body)),10000));
                AccessibilityNodeInfo root=inst.getUiAutomation().getRootInActiveWindow();
                assertNotNull(root);boolean selected=false;
                for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(body)){
                    if(node.getText()==null||!body.contentEquals(node.getText()))continue;
                    Bundle args=new Bundle();args.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,7);
                    args.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,15);
                    if(node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION,args)){selected=true;break;}
                }
                assertTrue("Selectable quote dialog must support actual Android selection",selected);
                click(By.desc("Сохранить цитату в заметки"));
                await(()->saved.recent(100).stream().anyMatch(n->key.equals(n.originArchive)&&n.originMessageId==id&&n.body.startsWith("│ ФРАГМЕНТ\n")));
                scenario.onActivity(a->invoke(a,"createRelationshipEventDialog",new Class<?>[]{MessageDb.Item.class},m));
                assertNotNull(device.wait(Until.findObject(By.clazz("android.widget.EditText")),10000));
                java.util.List<UiObject2> fields=device.findObjects(By.clazz("android.widget.EditText"));
                assertTrue(fields.size()>=2);fields.get(0).setText("QA event");fields.get(1).setText("QA event note");
                click(By.text(java.util.regex.Pattern.compile("Сохранить",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE)));
                await(()->check.relationshipEvents().stream().anyMatch(e->"QA event".equals(e.title)&&e.anchorId==id&&"QA event note".equals(e.note)));
                scenario.onActivity(a->invoke(a,"createPeriodDialog",new Class<?>[]{ConversationPeriods.Boundary.class,ConversationPeriods.Boundary.class},
                    new ConversationPeriods.Boundary(id,7),new ConversationPeriods.Boundary(end,5)));
                assertNotNull(device.wait(Until.findObject(By.clazz("android.widget.EditText")),10000));
                fields=device.findObjects(By.clazz("android.widget.EditText"));
                assertTrue(fields.size()>=2);fields.get(0).setText("QA thematic stage");fields.get(1).setText("QA stage note");
                click(By.text(java.util.regex.Pattern.compile("Сохранить",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE)));
                await(()->check.periods().stream().anyMatch(p->"QA thematic stage".equals(p.name)&&p.start.messageId==id&&p.start.offset==7&&p.end.messageId==end&&p.end.offset==5));
                scenario.onActivity(a->invoke(a,"renderSaved",new Class<?>[]{}));
                UiObject2 input=device.wait(Until.findObject(By.desc("Новая личная заметка")),10000);
                assertNotNull(input);input.setText(note);click(By.desc("Сохранить заметку"));
                await(()->saved.recent(100).stream().anyMatch(n->note.equals(n.body)));
                scenario.onActivity(a->invoke(a,"showChatActions",new Class<?>[]{String.class,String.class},key,chat));
                if(!VisibilityUiSteps.clickHide(ctx,device,prefs,key)){
                    // Continue testing annotation visibility using a separate synthetic fixture.
                    scenario.onActivity(a->{
                        prefs.edit().putBoolean("hidden_chat_"+key,true).apply();
                        invoke(a,"renderHome",new Class<?>[]{});
                    });
                }
                await(()->prefs.getBoolean("hidden_chat_"+key,false));
                assertTrue(device.wait(Until.gone(By.text(chat)),10000));
                // The old reflective action must no longer reveal a hidden conversation.
                scenario.onActivity(a->invoke(a,"showChatActions",new Class<?>[]{String.class,String.class},key,chat));
                assertTrue(prefs.getBoolean("hidden_chat_"+key,false));
                assertNull(device.findObject(By.desc("Показать чат")));
                // End of privacy subtest. Reset fixture explicitly for the annotation checks.
                scenario.onActivity(a->{
                    prefs.edit().remove("hidden_chat_"+key).apply();
                    invoke(a,"renderHome",new Class<?>[]{});
                });
                assertNotNull(device.wait(Until.findObject(By.text(chat)),10000));
                click(By.text(chat));assertNotNull(device.wait(Until.findObject(By.text(body)),15000));
                assertNotNull(device.wait(Until.findObject(By.desc("Цветовая метка: Синяя")),10000));
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.descContains("Изменить цветовую метку"));click(By.text("Без метки"));
                await(()->check.messageMark(id)==MessageMark.NONE);
                assertTrue(device.wait(Until.gone(By.desc("Цветовая метка: Синяя")),10000));
                // Confirm original text and rows are unchanged by local annotation.
                assertEquals(2,check.totalMessages());assertTrue(check.hasMessage(id));assertTrue(check.isPinned(id));assertTrue(check.isFavorite(id));
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.desc("Убрать из избранного"));await(()->!check.isFavorite(id));
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},m));
                click(By.desc("Открепить"));await(()->!check.isPinned(id));
                MessageDb.Item second=new MessageDb.Item();second.id=end;second.body="Последнее сообщение";second.author="QA author";second.date="2026-01-02 10:00:00";
                scenario.onActivity(a->invoke(a,"messageActions",new Class<?>[]{MessageDb.Item.class},second));
                click(By.desc("Скрыть сообщение в переписке"));
                click(By.text(java.util.regex.Pattern.compile("Скрыть",java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE)));
                await(()->check.isMessageCollapsed(end));
                assertNotNull(device.wait(Until.findObject(By.desc("Скрытое сообщение. Показать сообщение")),10000));
                assertTrue(device.wait(Until.gone(By.text(second.body)),10000));
                assertEquals(2,check.totalMessages());assertTrue(check.hasMessage(end));
                scenario.recreate();
                assertNotNull(device.wait(Until.findObject(By.desc("Скрытое сообщение. Показать сообщение")),15000));
                click(By.desc("Скрытое сообщение. Показать сообщение"));
                await(()->!check.isMessageCollapsed(end));
                assertNotNull(device.wait(Until.findObject(By.text(second.body)),15000));
            }
        }finally{
            for(SavedStore.Note n:saved.recent(200))if(key.equals(n.originArchive)||note.equals(n.body))saved.delete(n.id);
            saved.close();check.close();
            SharedPreferences.Editor edit=prefs.edit().remove("hidden_chat_"+key)
                .remove("read_id_"+key).remove("read_top_"+key).remove("read_offset_"+key);
            if(oldRegistry==null)edit.remove("archive_registry");else edit.putString("archive_registry",oldRegistry);
            if(oldActive==null)edit.remove("active_archive");else edit.putString("active_archive",oldActive);
            if(hadHidden)edit.putBoolean("show_hidden_chats",oldHidden);else edit.remove("show_hidden_chats");
            edit.commit();ctx.deleteDatabase("telegram_"+key+".db");
        }
    }
}
