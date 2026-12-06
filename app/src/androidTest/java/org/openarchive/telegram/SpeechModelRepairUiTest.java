package org.openarchive.telegram;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.io.*;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic corrupt model, no network consent, and real :speech repair dialog. */
public final class SpeechModelRepairUiTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private UiObject2 require(BySelector selector){
        UiObject2 item=device.wait(Until.findObject(selector),20000);
        assertNotNull("Missing control: "+selector,item);
        return item;
    }

    @Test public void decliningRepairPreservesManualTranscriptAndModelFiles()throws Exception{
        String archive="qa270_"+UUID.randomUUID().toString().replace("-","");
        String key=TranscriptStore.identity(archive,"voice");
        String corrected="QA270 ручное исправление сохранено";
        SpeechModelFiles.Spec spec=SpeechModelFiles.TINY;
        File dir=SpeechModelFiles.directory(target.getNoBackupFilesDir(),spec);
        // Never modify an existing model, even if a different suite installed it.
        assertFalse("Requires a clean isolated emulator without Tiny model",dir.exists());
        File sourceDir=new File(target.getFilesDir(),"telegram_imports");
        assertTrue(sourceDir.isDirectory()||sourceDir.mkdirs());
        File dummy=File.createTempFile("qa270-", ".ogg",sourceDir);
        try{
            assertTrue(dir.mkdirs());
            for(String name:spec.names){
                try(FileOutputStream out=new FileOutputStream(new File(dir,name))){out.write(7);}
            }
            assertTrue(SpeechModelFiles.present(target.getNoBackupFilesDir(),spec));
            try(MessageDb db=new MessageDb(target,archive)){
                SQLiteDatabase sql=db.getWritableDatabase();
                long id=db.stage(sql,"QA","2026-01-01 12:00","Synthetic voice",null,"");
                db.stageAttachment(sql,id,"voice/synthetic.ogg","voice");
                db.publishStaged(sql);
            }
            try(TranscriptStore store=new TranscriptStore(target)){
                store.put(key,new TranscriptStore.Entry(corrected,"tiny","ru",true));
            }
            try(ActivityScenario<MainActivity> foreground=ActivityScenario.launch(MainActivity.class);
                SpeechSettingsStore settings=new SpeechSettingsStore(target)){
                SpeechSettingsStore.Snapshot original=settings.read();
                try{
                    settings.setModel(spec.key);
                    settings.setLanguage("ru");
                    Intent intent=new Intent(target,MediaTranscriptActivity.class)
                        .setData(androidx.core.content.FileProvider.getUriForFile(target,target.getPackageName()+".files",dummy))
                        .putExtra("archive",archive).putExtra("message",1L).putExtra("attachment",1L)
                        .putExtra("kind","voice").putExtra("path","voice/synthetic.ogg").putExtra("transcript_key",key)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    foreground.onActivity(activity->activity.startActivity(intent));
                    require(By.text("Расшифровка медиа"));
                    require(By.text(corrected));
                    require(By.text("Распознать заново")).click();
                    require(By.text("Заменить исправленный текст?"));
                    require(By.text("Распознать заново").clazz("android.widget.Button").packageName(target.getPackageName())).click();
                    require(By.text("Восстановить модель?"));
                    require(By.text("Отмена")).click();
                    assertTrue(device.wait(Until.gone(By.text("Восстановить модель?")),5000));
                    require(By.text(corrected));
                    try(TranscriptStore store=new TranscriptStore(target)){
                        TranscriptStore.Entry saved=store.get(key);
                        assertNotNull(saved);assertTrue(saved.corrected);
                        assertEquals(corrected,saved.text);
                    }
                    for(String name:spec.names){
                        File file=new File(dir,name);
                        assertEquals(1L,file.length());
                        try(FileInputStream in=new FileInputStream(file)){assertEquals(7,in.read());}
                    }
                }finally{
                    device.pressBack();
                    settings.setModel(original.model);settings.setLanguage(original.language);
                }
            }
        }finally{
            for(String name:spec.names)new File(dir,name).delete();
            dir.delete();dummy.delete();
            target.deleteDatabase("telegram_"+archive+".db");
            try(TranscriptStore store=new TranscriptStore(target)){
                store.getWritableDatabase().delete("transcripts","source_key=?",new String[]{key});
            }
        }
    }
}
