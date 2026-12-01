package org.openarchive.telegram;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.util.UUID;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** Uses only synthetic data. No model or real archive is required for the UI test. */
public class TranscriptWorkspaceRegressionTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @Test public void generatedNotesAreIdempotentButPreserveDistinctContent()throws Exception{
        String key="qa140_"+UUID.randomUUID().toString().replace("-","");
        try{
            long first;
            try(SavedStore store=new SavedStore(target)){
                first=store.addGeneratedNoteOnce("QA generated transcript · attachment #1",key,1);
                assertTrue(first>0);
            }
            try(SavedStore store=new SavedStore(target)){
                assertEquals(first,store.addGeneratedNoteOnce("QA generated transcript · attachment #1",key,1));
                assertNotEquals(first,store.addGeneratedNoteOnce("QA corrected transcript · attachment #1",key,1));
                assertNotEquals(first,store.addGeneratedNoteOnce("QA generated transcript · attachment #1",key,2));
                assertNotEquals(first,store.addGeneratedNoteOnce("QA generated transcript · attachment #2",key,1));
                try(android.database.Cursor c=store.getReadableDatabase().rawQuery("SELECT count(*) FROM saved_notes WHERE origin_archive=?",new String[]{key})){
                    assertTrue(c.moveToFirst());assertEquals(4,c.getInt(0));
                }
            }
        }finally{
            try(SavedStore store=new SavedStore(target)){
                store.getWritableDatabase().delete("saved_notes","origin_archive=?",new String[]{key});
            }
        }
    }

    @Test public void transcriptWorkspaceGroupsSettingsAndHidesEmptyActions()throws Exception{
        String key="qa140ui_"+UUID.randomUUID().toString().replace("-","");
        MessageDb archive=new MessageDb(target,key);
        try{
            SQLiteDatabase sql=archive.getWritableDatabase();
            long id=archive.stage(sql,"QA","2026-01-01 12:00","Synthetic audio",null,"");
            archive.stageAttachment(sql,id,"voice/synthetic.ogg","voice");
            archive.publishStaged(sql);
        }finally{archive.close();}
        File testDir=new File(target.getFilesDir(),"telegram_imports");
        assertTrue(testDir.isDirectory()||testDir.mkdirs());
        File dummy=File.createTempFile("qa140-ui-", ".ogg",testDir);
        try{
            Intent launch=new Intent(target,MediaTranscriptActivity.class)
                .setData(androidx.core.content.FileProvider.getUriForFile(target,target.getPackageName()+".files",dummy))
                .putExtra("archive",key).putExtra("message",1L).putExtra("attachment",1L)
                .putExtra("kind","voice").putExtra("path","voice/synthetic.ogg")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION);
            // The Activity is in :speech. UiAutomator verifies the actual separate-process UI.
            target.startActivity(launch);
            assertNotNull(device.wait(Until.findObject(By.text("Расшифровка медиа")),15000));
            assertNotNull(device.wait(Until.findObject(By.text("Распознать звук")),5000));
            assertNull(device.findObject(By.textStartsWith("Язык:")));
            assertNull(device.findObject(By.text("Сделать конспект")));
            assertNull(device.findObject(By.text("В заметки")));
            UiObject2 settings=device.findObject(By.textStartsWith("Настройки ·"));
            assertNotNull(settings);settings.click();
            assertNotNull(device.wait(Until.findObject(By.textStartsWith("Язык:")),5000));
            assertNotNull(device.wait(Until.findObject(By.text("Скачать / проверить модель")),5000));
            device.findObject(By.textStartsWith("Настройки ·")).click();
            assertTrue(device.wait(Until.gone(By.textStartsWith("Язык:")),5000));
            assertNotNull(device.findObject(By.text("Распознать звук")));
        }finally{
            device.pressBack();
            dummy.delete();target.deleteDatabase("telegram_"+key+".db");
        }
    }
}
