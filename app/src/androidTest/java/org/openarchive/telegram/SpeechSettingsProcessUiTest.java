package org.openarchive.telegram;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.core.app.ActivityScenario;
import androidx.test.uiautomator.*;
import java.io.File;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real settings picker in :speech; keep a main-process SQLite reader open across writes. */
public final class SpeechSettingsProcessUiTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private UiObject2 require(BySelector selector) {
        UiObject2 item=device.wait(Until.findObject(selector),15000);
        if(item==null) android.util.Log.e("QA263SpeechUI","Missing "+selector+"; current package="+device.getCurrentPackageName());
        assertNotNull("Missing control: "+selector,item);
        return item;
    }

    private void requireExpandedPanel(String summary){
        String text=require(By.textStartsWith(summary)).getText();
        assertTrue("Direct settings must be expanded: "+text,text.endsWith("▾"));
    }
    private UiObject2 requireLanguage(String label)throws Exception{
        UiObject2 item=device.wait(Until.findObject(By.text(label)),1500);
        if(item==null){
            // A small viewport can clip a visible control below the fold.
            // Do not open a collapsed panel here; requireExpandedPanel checks that separately.
            UiScrollable scroll=new UiScrollable(new UiSelector().className("android.widget.ScrollView").scrollable(true));
            scroll.setMaxSearchSwipes(5);
            scroll.scrollIntoView(new UiSelector().text(label));
        }
        return require(By.text(label));
    }

    @Test public void actualSpeechPickerPersistsBothDirectionsAcrossProcesses() throws Exception {
        assertEquals("Instrumentation must be in main process",target.getPackageName(),Application.getProcessName());
        String key="qa263_"+UUID.randomUUID().toString().replace("-","");
        try(MessageDb archive=new MessageDb(target,key)){
            SQLiteDatabase sql=archive.getWritableDatabase();
            long id=archive.stage(sql,"QA","2026-01-01 12:00","Synthetic voice",null,"");
            archive.stageAttachment(sql,id,"voice/synthetic.ogg","voice");
            archive.publishStaged(sql);
        }
        File testDir=new File(target.getFilesDir(),"telegram_imports");
        assertTrue(testDir.isDirectory()||testDir.mkdirs());
        File dummy=File.createTempFile("qa263-", ".ogg",testDir);
        Intent launch=new Intent(target,MediaTranscriptActivity.class)
            .setData(androidx.core.content.FileProvider.getUriForFile(target,target.getPackageName()+".files",dummy))
            .putExtra("archive",key).putExtra("message",1L).putExtra("attachment",1L)
            .putExtra("kind","voice").putExtra("path","voice/synthetic.ogg")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try(ActivityScenario<MainActivity> foreground=ActivityScenario.launch(MainActivity.class);
            SpeechSettingsStore reader=new SpeechSettingsStore(target)){
            SpeechSettingsStore.Snapshot original=reader.read();
            try{
                reader.setModel("base");
                reader.setLanguage("en");
                foreground.onActivity(activity->{
                    android.util.Log.i("QA263SpeechUI","Launching speech activity from visible main activity");
                    activity.startActivity(MediaTranscriptActivity.directSettings(new Intent(launch).setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)));
                });
                require(By.text("Расшифровка медиа"));
                String pid=device.executeShellCommand("pidof "+target.getPackageName()+":speech").trim();
                assertTrue("Separate speech process must exist",pid.matches("[0-9]+"));
                assertNotEquals("Speech process must differ from test process",Integer.toString(android.os.Process.myPid()),pid);
                requireExpandedPanel("Настройки · base · EN");
                require(By.textStartsWith("Whisper Base ·")); // Must be visible immediately.
                require(By.textStartsWith("Whisper Base ·")).click();
                require(By.text("Модель распознавания"));
                require(By.text("GigaAM v4 · русский · эксперимент · ~247 МБ")).click();
                requireExpandedPanel("Настройки · gigaam_v4 · RU");
                assertFalse("Russian-only experimental model disables language choice",
                    requireLanguage("Язык: русский (GigaAM)").isEnabled());
                assertEquals("gigaam_v4",reader.read().model);
                assertEquals("en",reader.read().language);
                device.pressBack();
                assertTrue("First editor must actually return to main activity",device.wait(Until.gone(By.textStartsWith("Настройки ·")),10000));
                foreground.onActivity(activity->assertFalse(activity.isFinishing()));
                reader.setModel("base");
                reader.setLanguage("auto");
                foreground.onActivity(activity->{
                    android.util.Log.i("QA263SpeechUI","Launching speech activity from visible main activity");
                    activity.startActivity(MediaTranscriptActivity.directSettings(new Intent(launch).setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)));
                });
                require(By.text("Расшифровка медиа"));
                requireExpandedPanel("Настройки · base · авто");
                requireLanguage("Язык: автоматически").click();
                require(By.text("Язык речи"));
                require(By.text("Русский")).click();
                requireExpandedPanel("Настройки · base · RU");
                assertEquals("base",reader.read().model);
                assertEquals("ru",reader.read().language);
                require(By.textStartsWith("Whisper Base ·")).click();
                require(By.text("Автоматически (по языку и памяти)")).click();
                requireExpandedPanel("Настройки · авто → ");
                assertNull("Automatic mode must clear explicit selection",reader.read().model);
                assertTrue("Automatic mode must allow changing language",requireLanguage("Язык: русский").isEnabled());
                requireLanguage("Язык: русский").click();
                require(By.text("Английский")).click();
                requireLanguage("Язык: английский");
                assertNull(reader.read().model);
                assertEquals("en",reader.read().language);
                String automatic=require(By.textStartsWith("Настройки · авто → ")).getText();
                assertFalse("Automatic English must not select Russian-only models",automatic.contains("gigaam"));
                device.pressBack();
                assertTrue(device.wait(Until.gone(By.text("Расшифровка медиа")),10000));
                foreground.onActivity(activity->activity.startActivity(new Intent(launch).setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)));
                require(By.text("Расшифровка медиа"));
                assertTrue("Ordinary workspace must still start collapsed",require(By.textStartsWith("Настройки ·")).getText().endsWith("›"));
            }finally{
                device.pressBack();
                reader.setModel(original.model);
                reader.setLanguage(original.language);
            }
        }finally{
            dummy.delete();
            target.deleteDatabase("telegram_"+key+".db");
        }
    }
}
