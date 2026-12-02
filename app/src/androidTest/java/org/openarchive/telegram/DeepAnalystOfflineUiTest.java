package org.openarchive.telegram;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

/** Tests the actual separate-process screen with no private archive or downloaded model. */
public class DeepAnalystOfflineUiTest {
    @Test public void relationshipQuestionsAndEvidenceWorkWithoutDownloadedModel() throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        String key="analyst_ui_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"Аня","2026-01-01 10:00","Я люблю тебя",null,"");
            db.stage(sql,"Борис","2026-01-01 10:01","Спасибо",null,"");
            // Exact lexical matches with long excerpts support the multi-packet fixture.
            for(int i=0;i<10;i++)db.stage(sql,"Аня",String.format(java.util.Locale.ROOT,"2026-01-01 10:%02d",i+2),
                "Признания в любви встречались. Я люблю тебя. "+("Подробности "+i+" ").repeat(24),null,"");
            db.publishStaged(sql);
            db.close();
            String query="Какие признания в любви встречались?";
            DeepChatContext retrieved=DeepChatContext.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),query,new java.util.concurrent.atomic.AtomicBoolean());
            java.util.List<String> expected=AnalystEvidenceHandoff.pack(query,retrieved.sources,java.util.Collections.emptyMap(),false,800);
            assertTrue("Fixture must generate multiple packets before testing UI: sources="+retrieved.sources.size()+", packets="+expected.size(),expected.size()>1);
            ctx.startActivity(new Intent(ctx,DeepAnalystActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("archive",key).putExtra("relationships",true)
                .putExtra("question","Какие признания в любви встречались?"));
            AnalyticsUiProbe.require(device,By.text("Взаимоотношения"),"Relationship screen title must be visible");
            AnalyticsUiProbe.require(device,By.text("80 вопросов об отношениях  ›"),"Question library must be visible");
            UiObject2 ask=device.wait(Until.findObject(By.text("Найти источники")),5000);
            assertNotNull("Offline evidence action must be usable",ask);ask.click();
            UiObject2 answer=device.wait(Until.findObject(By.text("Подборка источников · без нейросети")),10000);
            assertNotNull("Results must be revealed without scrolling through model settings",answer);
            assertTrue(answer.getVisibleBounds().height()>0);
            UiObject2 browser=device.findObject(By.textStartsWith("Все источники · "));
            if(browser==null){
                new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().textStartsWith("Все источники · "));
                browser=device.wait(Until.findObject(By.textStartsWith("Все источники · ")),5000);
            }
            assertNotNull("Offline results must expose the source navigator",browser);
            browser.click();
            UiObject2 filter=device.wait(Until.findObject(By.text("Найти в источниках")),5000);
            assertNotNull("Source filter must be usable in the actual dialog",filter);
            UiObject2 field=device.wait(Until.findObject(By.clazz("android.widget.EditText").text("Текст, автор, дата или #ID")),3000);
            if(field==null)field=device.wait(Until.findObject(By.clazz("android.widget.EditText")),3000);
            assertNotNull("Source filter query missing",field);
            field.setText("#999999999999");
            filter.click();
            assertNotNull("Unknown source ID must yield no matches",device.wait(Until.findObject(By.textStartsWith("Совпадений нет · всего ")),5000));
            field.setText("");
            filter=device.wait(Until.findObject(By.text("Найти в источниках")),3000);
            assertNotNull(filter);filter.click();
            assertTrue("Clearing the source filter must restore matches",device.wait(Until.gone(By.textStartsWith("Совпадений нет · всего ")),5000));
            UiObject2 close=device.wait(Until.findObject(By.text("Закрыть")),5000);
            assertNotNull(close);close.click();
            UiObject2 follow=device.findObject(By.text("Уточнить по этой теме  ›"));
            if(follow==null){
                new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().text("Уточнить по этой теме  ›"));
                follow=device.wait(Until.findObject(By.text("Уточнить по этой теме  ›")),5000);
            }
            assertNotNull("Offline results must allow a scoped follow-up",follow);follow.click();
            assertNotNull("Follow-up dialog is visible",device.wait(Until.findObject(By.text("Уточнение темы")),5000));
            java.util.List<UiObject2> fields=device.findObjects(By.clazz("android.widget.EditText"));
            assertEquals("Topic and clarification are distinct editable fields",2,fields.size());
            assertEquals("Какие признания в любви встречались?",fields.get(0).getText());
            fields.get(0).setText("Признания в любви");
            fields.get(1).setText("Кто написал первым?");
            UiObject2 prepare=device.wait(Until.findObject(By.text("Подготовить вопрос")),5000);
            assertNotNull(prepare);prepare.click();
            assertTrue("Follow-up dialog should close",device.wait(Until.gone(By.text("Уточнение темы")),5000));
            UiObject2 prepared=device.wait(Until.findObject(By.clazz("android.widget.EditText").textContains("Кто написал первым?")),5000);
            assertNotNull("Question must preserve explicit topic and clarification",prepared);
            assertTrue(prepared.getText().contains("Признания в любви"));
            UiObject2 history=device.findObject(By.textStartsWith("История анализа · "));
            if(history==null){
                new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().textStartsWith("История анализа · "));
                history=device.wait(Until.findObject(By.textStartsWith("История анализа · ")),5000);
            }
            assertNotNull("Completed offline result must remain available",history);history.click();
            assertNotNull(device.wait(Until.findObject(By.text("История текущего сеанса")),5000));
            UiObject2 previous=device.wait(Until.findObject(By.textContains("Какие признания в любви встречались?")),5000);
            assertNotNull(previous);previous.click();
            assertNotNull(device.wait(Until.findObject(By.text("Предыдущий результат")),5000));
            UiObject2 handoff=device.findObject(By.text("Конспект для другой модели  ›"));
            if(handoff==null){
                new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().text("Конспект для другой модели  ›"));
                handoff=device.wait(Until.findObject(By.text("Конспект для другой модели  ›")),5000);
            }
            assertNotNull("History must expose local handoff",handoff);handoff.click();
            UiObject2 compact=device.wait(Until.findObject(By.text("Мини · до 800 символов (короче цитаты)")),5000);
            assertNotNull(compact);compact.click();
            UiObject2 firstPacket=device.wait(Until.findObject(By.textStartsWith("Блок 1 / ")),5000);
            assertNotNull(firstPacket);firstPacket.click();
            assertNotNull(device.wait(Until.findObject(By.textStartsWith("Блок 1/")),5000));
            UiObject2 back=device.wait(Until.findObject(By.text("Назад")),5000);
            UiObject2 next=device.wait(Until.findObject(By.text("Далее")),5000);
            assertNotNull(back);assertNotNull(next);assertFalse(back.isEnabled());
            assertTrue("Multiple preflight packets must enable Next",next.isEnabled());
            next.click();assertNotNull(device.wait(Until.findObject(By.textStartsWith("Блок 2/")),5000));
            back=device.wait(Until.findObject(By.text("Назад")),5000);
            assertNotNull(back);assertTrue(back.isEnabled());back.click();
            assertNotNull(device.wait(Until.findObject(By.textStartsWith("Блок 1/")),5000));
            back=device.wait(Until.findObject(By.text("Назад")),5000);
            assertNotNull(back);assertFalse(back.isEnabled());
            UiObject2 closePacket=device.wait(Until.findObject(By.text("Закрыть")),5000);
            assertNotNull(closePacket);closePacket.click();
            assertNotNull(device.wait(Until.findObject(By.text("Предыдущий результат")),5000));
            UiObject2 restore=device.wait(Until.findObject(By.text("Вернуть вопрос")),5000);
            assertNotNull(restore);restore.click();
            assertNotNull(device.wait(Until.findObject(By.clazz("android.widget.EditText").text("Какие признания в любви встречались?")),5000));

        }finally{
            device.pressBack();
            device.wait(Until.gone(By.text("Взаимоотношения")),5000);
            db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));
        }
    }
}
