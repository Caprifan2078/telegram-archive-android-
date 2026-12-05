package org.openarchive.telegram;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MediaUpgradeRegressionTest {
    @Test public void migrateNineRetainsMessagesAndFixesMediaCategories() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String suffix=UUID.randomUUID().toString().replace("-","");
        String filename="telegram_"+suffix+".db";
        SQLiteDatabase db=context.openOrCreateDatabase(filename,Context.MODE_PRIVATE,null);
        try {
            db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY,body TEXT)");
            db.execSQL("CREATE TABLE attachments(id INTEGER PRIMARY KEY,message_id INTEGER,path TEXT,kind TEXT)");
            db.execSQL("INSERT INTO messages(id,body) VALUES(1,'preserve')");
            db.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(1,1,'gifs/smile.gif','video')");
            db.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(2,1,'voice_messages/voice.ogg','audio')");
            db.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(3,1,'stickers/test.webp','image')");
            db.execSQL("INSERT INTO attachments(id,message_id,path,kind) VALUES(4,1,'video_files/test.mp4','video')");
            db.execSQL("CREATE TABLE favorites(message_id INTEGER PRIMARY KEY)");
            db.execSQL("INSERT INTO favorites(message_id) VALUES(1)");
            db.setVersion(9);
        } finally {db.close();}
        MessageDb migrated=new MessageDb(context,suffix);
        try{
            SQLiteDatabase active=migrated.getWritableDatabase();
            assertEquals(16,active.getVersion());
            assertEquals(MessageMark.NONE,migrated.messageMark(1));
            assertFalse(migrated.isMessageCollapsed(1));
            assertTrue(migrated.setMessageMark(1,MessageMark.RED));
            assertTrue(migrated.setMessageCollapsed(1,true));
            assertEquals(MessageMark.RED,migrated.messageMark(1));
            assertTrue(migrated.isMessageCollapsed(1));
            assertTrue(migrated.setMessageCollapsed(1,false));
            try(Cursor c=active.rawQuery("SELECT kind FROM attachments ORDER BY id",null)){
                assertTrue(c.moveToFirst());assertEquals("gif",c.getString(0));
                assertTrue(c.moveToNext());assertEquals("voice",c.getString(0));
                assertTrue(c.moveToNext());assertEquals("sticker",c.getString(0));
                assertTrue(c.moveToNext());assertEquals("video",c.getString(0));
            }
            try(Cursor c=active.rawQuery("SELECT body FROM messages WHERE id=1",null)){
                assertTrue(c.moveToFirst());assertEquals("preserve",c.getString(0));
            }
            assertTrue(migrated.isFavorite(1));
        } finally {migrated.close();context.deleteDatabase(filename);}
    }
    private static void collectChoiceLabels(android.view.View node,java.util.List<String> labels){
        if(node instanceof android.widget.TextView&&FontDialog.CHOICE_LABEL_TAG.equals(node.getTag())){
            assertTrue("Choice text must be actionable",node.isClickable());
            labels.add(((android.widget.TextView)node).getText().toString());
        }
        if(node instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)node;
            for(int i=0;i<group.getChildCount();i++)collectChoiceLabels(group.getChildAt(i),labels);
        }
    }
    @Test public void attachmentActionsHaveNoDuplicateOpenOrDownloadOptions()throws Exception{
        try(androidx.test.core.app.ActivityScenario<MainActivity> scenario=androidx.test.core.app.ActivityScenario.launch(MainActivity.class)){
            for(String[] fixture:new String[][]{{"file","files/test.pdf"},{"image","photos/test.jpg"},{"round","round_video/test.mp4"}}){
                scenario.onActivity(activity->{
                    android.app.AlertDialog dialog=null;
                    try{
                        MessageDb.Attachment attachment=new MessageDb.Attachment();
                        attachment.path=fixture[1];attachment.kind=fixture[0];attachment.date="2026-01-01 12:00:00";
                        java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod("mediaActions",MessageDb.Attachment.class);
                        method.setAccessible(true);dialog=(android.app.AlertDialog)method.invoke(activity,attachment);
                        assertTrue(dialog.isShowing());
                        assertNull("Do not regress to the native grey list",dialog.getListView());
                        java.util.List<String> labels=new java.util.ArrayList<>();
                        collectChoiceLabels(dialog.getWindow().getDecorView(),labels);
                        assertEquals("Exactly one Downloads action",1,java.util.Collections.frequency(labels,"Сохранить в Загрузки"));
                        assertEquals("No repeated labels",labels.size(),new java.util.HashSet<>(labels).size());
                        assertFalse(labels.contains("Открыть полностью"));
                        if("round".equals(fixture[0]))assertTrue(labels.contains("Полный экран / PiP"));
                        else assertTrue(labels.contains("Открыть вложение"));
                        assertTrue(labels.contains("Перейти к сообщению"));
                        assertTrue(labels.contains("Добавить в коллекцию"));
                        // QA189 added provenance as a distinct, useful action.
                        // Assert the whole menu contract, not just its old length.
                        java.util.Set<String> expected=new java.util.LinkedHashSet<>(java.util.Arrays.asList(
                            "Перейти к сообщению","Реквизиты вложения","Изменить отметку «Избранное»",
                            "Сохранить в Загрузки","Выбрать несколько файлов","Добавить в коллекцию"));
                        if("round".equals(fixture[0])){
                            expected.add("Плавающий кружок");
                            expected.add("Полный экран / PiP");
                            expected.add("Внешний плеер");
                            expected.add("Разобрать медиа локальным ИИ");
                            expected.add("Сохранить в галерею");
                            java.lang.reflect.Method speech=MainActivity.class.getDeclaredMethod("speechRuntimeBundled");
                            speech.setAccessible(true);
                            expected.add(Boolean.TRUE.equals(speech.invoke(activity))?"Расшифровать звук локально":"Сохранённая расшифровка");
                        }else{
                            expected.add("Открыть вложение");
                            if("image".equals(fixture[0])){
                                expected.add("Разобрать медиа локальным ИИ");
                                expected.add("Сохранить в галерею");
                            }
                        }
                        assertEquals("Unexpected menu contract for "+fixture[0],expected,new java.util.LinkedHashSet<>(labels));
                    }catch(Exception e){throw new AssertionError(e);}
                    finally{if(dialog!=null)dialog.dismiss();}
                });
            }
        }
    }
}
