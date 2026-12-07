package org.openarchive.telegram;

import android.content.Context;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real chat, saved text, no audio source or model: cache must be used. */
public class InlineTranscriptRegressionTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @Test public void cacheOnlyControlNeverStartsRecognitionForMissingText()throws Exception{
        java.util.concurrent.atomic.AtomicInteger resolve=new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger advanced=new java.util.concurrent.atomic.AtomicInteger();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            final InlineTranscriptView[] testView={null};
            scenario.onActivity(a->{
                String missing=TranscriptStore.identity("missing",UUID.randomUUID().toString());
                InlineTranscriptView view=new InlineTranscriptView(a,missing,
                    (success,failure)->resolve.incrementAndGet(),advanced::incrementAndGet,
                    0xffffffff,0xffbbbbbb,0xff99ccff,false);
                testView[0]=view;
                android.view.ViewGroup root=a.findViewById(android.R.id.content);
                root.addView(view,new android.view.ViewGroup.LayoutParams(-1,-2));
                android.view.View control=((android.view.ViewGroup)view.getChildAt(0)).getChildAt(0);
                assertEquals("Проверить сохранённую расшифровку",control.getContentDescription().toString());
                control.performLongClick();control.performClick();
            });
            long deadline=android.os.SystemClock.uptimeMillis()+10000;
            boolean[] idle={false};
            while(!idle[0]&&android.os.SystemClock.uptimeMillis()<deadline){
                scenario.onActivity(a->{
                    android.view.View control=((android.view.ViewGroup)testView[0].getChildAt(0)).getChildAt(0);
                    idle[0]="Проверить сохранённую расшифровку".contentEquals(control.getContentDescription());
                });
                if(!idle[0])android.os.SystemClock.sleep(50);
            }
            assertTrue("Cache miss must settle without model dialog",idle[0]);
            assertEquals(0,resolve.get());assertEquals(0,advanced.get());
            assertNull(device.findObject(By.textStartsWith("Скачать Whisper")));
        }
    }

    @Test public void cacheSurvivesReopeningAndDoesNotNeedSource()throws Exception{
        String archive="qa141_"+UUID.randomUUID().toString().replace("-","");
        String cacheKey=null;
        String prefsName=new ComponentName(target,MainActivity.class).getShortClassName();
        if(prefsName.startsWith("."))prefsName=prefsName.substring(1);
        SharedPreferences prefs=target.getSharedPreferences(prefsName,Context.MODE_PRIVATE);
        boolean hadRegistry=prefs.contains("archive_registry"),hadActive=prefs.contains("active_archive");
        String oldRegistry=prefs.getString("archive_registry","[]"),oldActive=prefs.getString("active_archive","default");
        String transcript="QA141 сохранённый текст без нового распознавания";
        String edited="QA279 corrected text saved in the original chat";
        try{
            try(MessageDb db=new MessageDb(target,archive)){
                SQLiteDatabase sql=db.getWritableDatabase();
                long id=db.stage(sql,"QA","2026-01-01 12:00","Synthetic voice",null,"");
                db.stageAttachment(sql,id,"voice/missing.ogg","voice");
                db.publishStaged(sql);
                java.util.List<MessageDb.Attachment> media=db.mediaPage("voice",0,10);
                assertEquals(1,media.size());
                MessageDb.Attachment attachment=media.get(0);
                cacheKey=TranscriptStore.key(archive,"",attachment);
                assertEquals(cacheKey,TranscriptStore.key(archive,"",db.attachmentsForMessage(attachment.messageId).get(0)));
                MessageDb.Item item=new MessageDb.Item();item.id=attachment.messageId;
                assertEquals(cacheKey,TranscriptStore.key(archive,"",db.attachmentsForMessages(java.util.Collections.singletonList(item)).get(attachment.messageId).get(0)));
                assertNotEquals(cacheKey,TranscriptStore.key(archive+"other","",attachment));
                assertNotEquals(cacheKey,TranscriptStore.key(archive,"local:changed",attachment));
                try(TranscriptStore store=new TranscriptStore(target)){
                    store.put(cacheKey,new TranscriptStore.Entry(transcript,"base","ru",false));
                }
            }
            try(TranscriptStore store=new TranscriptStore(target)){assertEquals(transcript,store.get(cacheKey).text);}
            JSONArray registry=new JSONArray().put(new JSONObject().put("key",archive).put("name","QA inline voice").put("tree",""));
            assertTrue(prefs.edit().putString("archive_registry",registry.toString()).putString("active_archive",archive).commit());
            for(int attempt=0;attempt<2;attempt++){
                final String expected=attempt==0?transcript:edited;
                try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                    UiObject2 chat=device.wait(Until.findObject(By.text("QA inline voice")),15000);
                    assertNotNull("Open synthetic chat on attempt "+attempt,chat);chat.click();
                    final boolean[] runtime={false};
                    scenario.onActivity(activity->{
                        try{Class.forName("org.openarchive.telegram.LocalSpeechRuntime",false,activity.getClassLoader());runtime[0]=true;}
                        catch(ClassNotFoundException|LinkageError unavailable){runtime[0]=false;}
                    });
                    UiObject2 action=device.wait(Until.findObject(By.desc(runtime[0]?
                        "Расшифровать звук локально":"Проверить сохранённую расшифровку")),15000);
                    assertNotNull("Find inline disclosure on attempt "+attempt,action);assertNull("Transcript must start collapsed",device.findObject(By.text(expected)));action.click();
                    UiObject2 result=device.wait(Until.findObject(By.text(expected)),5000);assertNotNull("Saved result should show without model or source",result);
                    UiObject2 hide=device.wait(Until.findObject(By.desc("Скрыть расшифровку")),5000);assertNotNull("Expanded transcript must provide collapse action",hide);
                    assertTrue("Text must be below its own disclosure control",result.getVisibleBounds().top>=hide.getVisibleBounds().bottom);
                    if(attempt==1)assertNotNull("Manual provenance must survive reopen",device.wait(Until.findObject(By.text("Текст с ручными исправлениями")),5000));
                    if(attempt==0){
                        device.executeShellCommand("screencap -p /sdcard/Download/qa142-transcript-expanded.png");
                        UiObject2 actions=device.wait(Until.findObject(By.desc("Действия с расшифровкой")),5000);
                        assertNotNull("Expanded transcript action menu must be visible",actions);actions.click();
                        UiObject2 copy=device.wait(Until.findObject(By.text("Скопировать весь текст")),5000);
                        assertNotNull("Explicit copy menu action",copy);copy.click();device.waitForIdle();
                        scenario.onActivity(activity->{
                            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);
                            android.content.ClipData actual=clipboard.getPrimaryClip();
                            assertNotNull("Explicit copy must put text in clipboard",actual);
                            assertEquals(transcript,actual.getItemAt(0).getText().toString());
                            assertNotNull("Sensitive clipboard extras must exist",actual.getDescription().getExtras());
                            assertTrue("Sensitive preview flag",actual.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE"));
                        });
                        hide=device.wait(Until.findObject(By.desc("Скрыть расшифровку")),5000);
                        assertNotNull("Expanded transcript must provide collapse action",hide);hide.click();assertTrue("Collapse must hide saved text",device.wait(Until.gone(By.text(transcript)),5000));
                        UiObject2 show=device.wait(Until.findObject(By.desc("Показать сохранённую расшифровку")),5000);
                        assertNotNull("Collapsed transcript must expose expand action",show);assertNull("Collapsed transcript must hide action menu",device.findObject(By.desc("Действия с расшифровкой")));
                        device.executeShellCommand("screencap -p /sdcard/Download/qa142-transcript-collapsed.png");
                        show.click();assertNotNull("Re-expansion must restore saved text",device.wait(Until.findObject(By.text(transcript)),5000));
                        UiObject2 menu=device.wait(Until.findObject(By.desc("Действия с расшифровкой")),5000);
                        assertNotNull("Re-expanded transcript action menu",menu);menu.click();
                        UiObject2 advanced=device.wait(Until.findObject(By.text("Заметки, конспект и настройки")),5000);
                        assertNotNull("Advanced workspace menu action",advanced);advanced.click();
                        assertNotNull("Advanced transcript workspace must open",device.wait(Until.findObject(By.text("Расшифровка медиа")),15000));
                        assertNotNull("Cache remains readable without audio",device.wait(Until.findObject(By.text(transcript)),5000));
                        assertNull("No pointless re-recognition without source",device.findObject(By.text("Распознать заново")));
                        assertNotNull("Advanced workspace copy control",device.findObject(By.text("Копировать")));
                        UiObject2 edit=device.wait(Until.findObject(By.text("Уточнить текст")),5000);
                        assertNotNull("Edit control must be available even without original audio",edit);edit.click();
                        assertNotNull(device.wait(Until.findObject(By.text("Уточнить расшифровку")),5000));
                        UiObject2 input=device.wait(Until.findObject(By.clazz("android.widget.EditText")),5000);
                        assertNotNull(input);input.setText(edited);
                        UiObject2 apply=device.wait(Until.findObject(By.res("android","button1").text("Применить")),5000);
                        assertNotNull(apply);
                        // Fail only writes for this unique synthetic transcript. Other rows are untouched.
                        String trigger="qa281_"+UUID.randomUUID().toString().replace("-","");
                        try(TranscriptStore store=new TranscriptStore(target)){
                            assertTrue(TranscriptStore.valid(cacheKey));
                            store.getWritableDatabase().execSQL("CREATE TRIGGER "+trigger+
                                " BEFORE INSERT ON transcripts WHEN NEW.source_key='"+cacheKey+
                                "' BEGIN SELECT RAISE(ABORT, 'qa281 injected failure'); END");
                            try{
                                apply.click();
                                assertNotNull("Actual SQLite write must fail",device.wait(Until.findObject(
                                    By.textStartsWith("Не удалось сохранить исправления.")),10000));
                                assertEquals("Original durable text must survive failed write",transcript,store.get(cacheKey).text);
                                assertNotNull("Draft remains visible",device.wait(Until.findObject(By.text(edited)),5000));
                                device.pressBack();
                                assertNotNull("Unsaved draft requires confirmation",device.wait(Until.findObject(By.text("Исправления не сохранены")),5000));
                                UiObject2 stay=device.wait(Until.findObject(By.text("Остаться")),5000);
                                assertNotNull(stay);stay.click();
                                UiObject2 failedExitRetry=device.wait(Until.findObject(By.text("Повторить сохранение / уточнить")),5000);
                                assertNotNull(failedExitRetry);failedExitRetry.click();
                                UiObject2 exitOnFailure=device.wait(Until.findObject(By.res("android","button3").text("Сохранить и вернуться")),5000);
                                assertNotNull(exitOnFailure);exitOnFailure.click();
                                assertTrue(device.wait(Until.gone(By.text("Уточнить расшифровку")),5000));
                                assertNotNull("Save-and-return must remain open after SQLite failure",device.wait(Until.findObject(By.textStartsWith("Не удалось сохранить исправления.")),10000));
                                assertNotNull(device.findObject(By.text("Расшифровка медиа")));
                                assertEquals("Failed save-and-return must retain the old durable text",transcript,store.get(cacheKey).text);
                                assertNotNull(device.wait(Until.findObject(By.text(edited)),5000));
                            }finally{
                                store.getWritableDatabase().execSQL("DROP TRIGGER IF EXISTS "+trigger);
                            }
                        }
                        UiObject2 retry=device.wait(Until.findObject(By.text("Повторить сохранение / уточнить")),5000);
                        assertNotNull("Failed draft can be retried",retry);retry.click();
                        UiObject2 draft=device.wait(Until.findObject(By.clazz("android.widget.EditText")),5000);
                        assertNotNull(draft);assertEquals("Retry retains draft",edited,draft.getText());
                        UiObject2 retryApply=device.wait(Until.findObject(By.res("android","button3").text("Сохранить и вернуться")),5000);
                        assertNotNull("Explicit durable save-and-return control",retryApply);
                        // Request return as part of the save, without relying on IME or dialog Back dispatch.
                        retryApply.click();
                        assertNotNull("Editor must return only with the durable correction",device.wait(Until.findObject(By.text("Текст с ручными исправлениями")),15000));
                        try(TranscriptStore store=new TranscriptStore(target)){
                            TranscriptStore.Entry saved=store.get(cacheKey);
                            assertNotNull(saved);assertTrue(saved.corrected);assertEquals(edited,saved.text);
                        }
                        assertNotNull("Actual activity result must refresh inline correction",device.wait(Until.findObject(By.text(edited)),10000));
                        assertNotNull("Manual provenance must refresh too",device.wait(Until.findObject(By.text("Текст с ручными исправлениями")),5000));
                        assertNull("Stale automatic text must not be visible",device.findObject(By.text(transcript)));
                    }
                }
            }
        }finally{
            if(cacheKey!=null)try(TranscriptStore store=new TranscriptStore(target)){
                store.getWritableDatabase().delete("transcripts","source_key=?",new String[]{cacheKey});
            }
            target.deleteDatabase("telegram_"+archive+".db");
            SharedPreferences.Editor restore=prefs.edit();
            if(hadRegistry)restore.putString("archive_registry",oldRegistry);else restore.remove("archive_registry");
            if(hadActive)restore.putString("active_archive",oldActive);else restore.remove("active_archive");
            restore.remove("read_offset_"+archive).remove("read_id_"+archive).remove("read_top_"+archive).commit();
        }
    }
}
