package org.openarchive.telegram;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import androidx.core.content.FileProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Real Activity recreation, SQLite and FileProvider output; deterministic injected
 * picker result because Android 15 bypasses the legacy single-media picker. */
@RunWith(AndroidJUnit4.class)
public final class PickerExportLifecycleTest {
    private static final int MEDIA=91,TEXT=92;
    private static Field field(String name){
        try{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static Object get(MainActivity activity,String name){
        try{return field(name).get(activity);}catch(Exception e){throw new AssertionError(e);}
    }
    private static void set(MainActivity activity,String name,Object value){
        try{field(name).set(activity,value);}catch(Exception e){throw new AssertionError(e);}
    }
    private static long seed(Context context,String key,String body){
        MessageDb database=new MessageDb(context,key);
        try{
            SQLiteDatabase sql=database.getWritableDatabase();
            database.stage(sql,"Synthetic","2026-01-02 12:00",body,null,"");
            database.publishStaged(sql);
            try(Cursor c=sql.rawQuery("SELECT id FROM messages",null)){
                assertTrue(c.moveToFirst());long id=c.getLong(0);assertTrue(id>0);return id;
            }
        }finally{database.close();}
    }
    private static JSONObject entry(String key,File root)throws Exception{
        return new JSONObject().put("key",key).put("name","Synthetic "+key.substring(0,8))
            .put("tree","local:"+root.getAbsolutePath());
    }
    private static void drain(ActivityScenario<MainActivity> scenario)throws Exception{
        CountDownLatch done=new CountDownLatch(1);
        scenario.onActivity(a->((ExecutorService)get(a,"worker")).execute(done::countDown));
        assertTrue("Export worker did not finish",done.await(20,TimeUnit.SECONDS));
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    private static void deliver(MainActivity activity,int request,int result,Uri output){
        activity.onActivityResult(request,result,output==null?null:new Intent().setData(output));
    }
    @Test public void recreatedPickerWritesOnlyOriginalArchiveAndRejectsChangedSource()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String keyA="qa341a_"+UUID.randomUUID().toString().replace("-","");
        String keyB="qa341b_"+UUID.randomUUID().toString().replace("-","");
        String prefsName=new ComponentName(context,MainActivity.class).getShortClassName();
        if(prefsName.startsWith("."))prefsName=prefsName.substring(1);
        SharedPreferences prefs=context.getSharedPreferences(prefsName,Context.MODE_PRIVATE);
        boolean hadRegistry=prefs.contains("archive_registry"),hadActive=prefs.contains("active_archive");
        String oldRegistry=prefs.getString("archive_registry","[]"),oldActive=prefs.getString("active_archive","default");
        File imports=new File(context.getFilesDir(),"telegram_imports");
        assertTrue(imports.isDirectory()||imports.mkdirs());
        File rootA=Files.createTempDirectory(imports.toPath(),"qa341-a-").toFile();
        File rootB=Files.createTempDirectory(imports.toPath(),"qa341-b-").toFile();
        File mediaA=new File(rootA,"media.bin"),mediaB=new File(rootB,"media.bin");
        File textTarget=File.createTempFile("qa341-text-",".txt",imports);
        File mediaTarget=File.createTempFile("qa341-media-",".bin",imports);
        byte[] sourceA=new byte[128*1024+17],sourceB={7,5,3,1},old={8,6,4,2};
        new java.util.Random(341).nextBytes(sourceA);
        String bodyA="Исходный текст 😀\r\nСтрока 2",bodyB="Wrong archive";
        try{
            Files.write(mediaA.toPath(),sourceA);Files.write(mediaB.toPath(),sourceB);
            long idA=seed(context,keyA,bodyA),idB=seed(context,keyB,bodyB);
            assertEquals("Fixture must have same positional ID across chats",idA,idB);
            JSONArray registry=new JSONArray().put(entry(keyA,rootA)).put(entry(keyB,rootB));
            assertTrue(prefs.edit().putString("archive_registry",registry.toString()).putString("active_archive",keyB).commit());
            Uri textUri=FileProvider.getUriForFile(context,context.getPackageName()+".files",textTarget);
            Uri mediaUri=FileProvider.getUriForFile(context,context.getPackageName()+".files",mediaTarget);
            String tokenA="local:"+rootA.getAbsolutePath(),tokenB="local:"+rootB.getAbsolutePath();
            PendingPickerExport.Text text=PendingPickerExport.Text.create(keyA,idA,bodyA);
            PendingPickerExport.Media media=PendingPickerExport.Media.create(keyA,"media.bin",tokenA);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    assertEquals(keyB,get(a,"activeKey"));
                    set(a,"pendingTextExport",text);set(a,"pendingMediaExport",media);
                });
                scenario.recreate();
                scenario.onActivity(a->{
                    assertEquals(keyB,get(a,"activeKey"));
                    PendingPickerExport.Text restored=(PendingPickerExport.Text)get(a,"pendingTextExport");
                    PendingPickerExport.Media restoredMedia=(PendingPickerExport.Media)get(a,"pendingMediaExport");
                    assertNotNull(restored);assertNotNull(restoredMedia);
                    assertEquals(keyA,restored.archive);assertEquals(idA,restored.messageId);assertEquals(text.digest,restored.digest);
                    assertEquals(keyA,restoredMedia.archive);assertEquals(media.rootDigest,restoredMedia.rootDigest);
                    deliver(a,TEXT,Activity.RESULT_OK,textUri);deliver(a,MEDIA,Activity.RESULT_OK,mediaUri);
                    assertNull(get(a,"pendingTextExport"));assertNull(get(a,"pendingMediaExport"));
                });
                drain(scenario);
                assertArrayEquals(bodyA.getBytes(StandardCharsets.UTF_8),Files.readAllBytes(textTarget.toPath()));
                assertArrayEquals(sourceA,Files.readAllBytes(mediaTarget.toPath()));
                assertArrayEquals(sourceA,Files.readAllBytes(mediaA.toPath()));
                assertArrayEquals(sourceB,Files.readAllBytes(mediaB.toPath()));
                assertEquals(bodyA,MessageDb.readPickerExportBody(context,keyA,idA));
                assertEquals(bodyB,MessageDb.readPickerExportBody(context,keyB,idB));

                Files.write(textTarget.toPath(),old);Files.write(mediaTarget.toPath(),old);
                scenario.onActivity(a->{
                    set(a,"pendingTextExport",PendingPickerExport.Text.create(keyA,idA,"Stale snapshot"));
                    set(a,"pendingMediaExport",PendingPickerExport.Media.create(keyA,"media.bin",tokenB));
                    deliver(a,TEXT,Activity.RESULT_OK,textUri);deliver(a,MEDIA,Activity.RESULT_OK,mediaUri);
                });
                drain(scenario);
                assertArrayEquals(old,Files.readAllBytes(textTarget.toPath()));
                assertArrayEquals(old,Files.readAllBytes(mediaTarget.toPath()));

                scenario.onActivity(a->{
                    set(a,"pendingTextExport",text);set(a,"pendingMediaExport",media);
                    deliver(a,TEXT,Activity.RESULT_CANCELED,null);deliver(a,MEDIA,Activity.RESULT_CANCELED,null);
                    assertNull(get(a,"pendingTextExport"));assertNull(get(a,"pendingMediaExport"));
                    // Duplicate/stale callbacks may never write a file.
                    deliver(a,TEXT,Activity.RESULT_OK,textUri);deliver(a,MEDIA,Activity.RESULT_OK,mediaUri);
                });
                drain(scenario);
                assertArrayEquals(old,Files.readAllBytes(textTarget.toPath()));
                assertArrayEquals(old,Files.readAllBytes(mediaTarget.toPath()));
            }
        }finally{
            context.deleteDatabase("telegram_"+keyA+".db");context.deleteDatabase("telegram_"+keyB+".db");
            mediaA.delete();mediaB.delete();rootA.delete();rootB.delete();textTarget.delete();mediaTarget.delete();
            SharedPreferences.Editor edit=prefs.edit();
            if(hadRegistry)edit.putString("archive_registry",oldRegistry);else edit.remove("archive_registry");
            if(hadActive)edit.putString("active_archive",oldActive);else edit.remove("active_archive");
            edit.remove("read_offset_"+keyA).remove("read_id_"+keyA).remove("read_top_"+keyA)
                .remove("read_offset_"+keyB).remove("read_id_"+keyB).remove("read_top_"+keyB);
            assertTrue(edit.commit());
        }
    }

    @Test public void readOnlyMissingArchiveNeverCreatesDatabase()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa341missing_"+UUID.randomUUID().toString().replace("-","");
        File database=context.getDatabasePath("telegram_"+key+".db");
        assertFalse(database.exists());
        try{MessageDb.readPickerExportBody(context,key,1);fail("Missing source must fail before output");}
        catch(IOException expected){}
        assertFalse(database.exists());
        try{MessageDb.readPickerExportBody(context,"../bad",1);fail("Invalid archive key accepted");}
        catch(IOException expected){}
    }
}
