package org.openarchive.telegram;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Real encrypted archives, actual activity routing, and a deterministic slow-import barrier. */
public final class FreshImportQueueRegressionTest {
    private static Object field(Object o,String name){
        try{java.lang.reflect.Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static EditText input(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){EditText found=input(group.getChildAt(i));if(found!=null)return found;}
        }
        return null;
    }
    private static File fixture(Context ctx,String label,int messages,boolean encrypted)throws Exception{
        File html=File.createTempFile("queue-html-", ".html",ctx.getCacheDir());
        File media=File.createTempFile("queue-media-", ".bin",ctx.getCacheDir());
        File zip=new File(ctx.getCacheDir(),label+"-"+UUID.randomUUID()+".zip");
        char[] secret="queue-test-password".toCharArray();
        try{
            try(BufferedWriter out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(html),java.nio.charset.StandardCharsets.UTF_8))){
                out.write("<div class='history'>");
                for(int i=1;i<=messages;i++){
                    out.write("<div class='message default' id='message"+i+"'><div class='body'><div class='from_name'>"+(i%2==0?"Анна":"Борис")+"</div><div class='date details' title='2026-03-01 11:15:00'></div><div class='text'>"+label+" сообщение "+i+" — встреча, документы, фото 😀</div>");
                    if(i%20==0)out.write("<a href='files/payload.pdf'>Вложение</a>");
                    out.write("</div></div>");
                }
                out.write("</div>");
            }
            byte[] buffer=new byte[128*1024];Random rng=new Random(messages);
            try(OutputStream out=new FileOutputStream(media)){
                for(int n=0;n<64;n++){rng.nextBytes(buffer);out.write(buffer);}
            }
            try(ZipFile writer=new ZipFile(zip,encrypted?secret:null)){
                ZipParameters p=new ZipParameters();p.setFileNameInZip("messages.html");
                p.setEncryptFiles(encrypted);
                if(encrypted){p.setEncryptionMethod(EncryptionMethod.AES);p.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);}
                writer.addFile(html,p);
                p.setFileNameInZip("files/payload.pdf");writer.addFile(media,p);
            }
            return zip;
        }catch(Exception e){zip.delete();throw e;}
        finally{Arrays.fill(secret,(char)0);html.delete();media.delete();}
    }
    private static void waitUntil(String reason,java.util.function.BooleanSupplier ready,long timeout){
        long end=android.os.SystemClock.elapsedRealtime()+timeout;
        while(!ready.getAsBoolean()&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(80);
        assertTrue(reason,ready.getAsBoolean());
    }
    @Test public void cancellingActiveImportDoesNotCancelNextArchive()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs=ViewerUi.appearance(ctx);
        String oldRegistry=prefs.getString("archive_registry",null),oldActive=prefs.getString("active_archive",null);
        File first=fixture(ctx,"cancelled-first",200,true),next=fixture(ctx,"successful-next",100,false);
        CountDownLatch release=new CountDownLatch(1);
        ArrayList<String> added=new ArrayList<>();
        try{
            prefs.edit().putString("archive_registry","[]").putString("active_archive","default").commit();
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    Intent two=new Intent();
                    ClipData clip=ClipData.newRawUri("first",Uri.fromFile(first));
                    clip.addItem(new ClipData.Item(Uri.fromFile(next)));two.setClipData(clip);
                    a.onActivityResult(57,Activity.RESULT_OK,two);
                });
                AtomicReference<AlertDialog> dialog=new AtomicReference<>();
                waitUntil("Password dialog must appear",()->{
                    scenario.onActivity(a->{Object d=field(a,"archivePasswordDialog");if(d instanceof AlertDialog&&((AlertDialog)d).isShowing())dialog.set((AlertDialog)d);});
                    return dialog.get()!=null;
                },30000);
                CountDownLatch reached=new CountDownLatch(1);
                scenario.onActivity(a->{
                    ((ExecutorService)field(a,"freshImportWorker")).execute(()->{
                        reached.countDown();
                        try{release.await(90,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                    });
                    EditText pass=input(dialog.get().getWindow().getDecorView());
                    assertNotNull(pass);pass.setText("queue-test-password");
                    assertTrue(dialog.get().getButton(AlertDialog.BUTTON_POSITIVE).performClick());
                });
                assertTrue(reached.await(15,TimeUnit.SECONDS));
                scenario.onActivity(a->{
                    android.widget.Button cancel=(android.widget.Button)field(a,"cancelImportButton");
                    assertTrue(cancel.isShown());assertTrue(cancel.isEnabled());assertTrue(cancel.performClick());
                    assertFalse(cancel.isEnabled());
                    Object active=field(a,"freshImport");assertNotNull(active);
                    assertTrue(((ImportCancellation)field(active,"cancellation")).cancelled());
                    assertEquals(1,((Deque<?>)field(a,"freshImportQueue")).size());
                });
                release.countDown();
                waitUntil("Cancelled archive must not block next job",()->{
                    boolean[] done={false};
                    scenario.onActivity(a->{
                        JSONArray list=(JSONArray)field(a,"archives");
                        added.clear();
                        for(int i=0;i<list.length();i++)added.add(list.optJSONObject(i).optString("key"));
                        done[0]=field(a,"freshImport")==null&&((Deque<?>)field(a,"freshImportQueue")).isEmpty();
                        if(done[0]){
                            assertEquals(1,list.length());assertEquals(next.getName(),list.optJSONObject(0).optString("name"));
                            assertEquals(View.GONE,((View)field(a,"importProgressPanel")).getVisibility());
                        }
                    });
                    return done[0];
                },90000);
                MessageDb db=new MessageDb(ctx,added.get(0));
                try{assertEquals(100,db.totalMessages());}finally{db.close();}
            }
        }finally{
            release.countDown();
            for(String key:added){ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(new File(new File(ctx.getFilesDir(),"telegram_imports"),key));}
            first.delete();next.delete();
            SharedPreferences.Editor restore=prefs.edit();
            if(oldRegistry==null)restore.remove("archive_registry");else restore.putString("archive_registry",oldRegistry);
            if(oldActive==null)restore.remove("active_archive");else restore.putString("active_archive",oldActive);
            restore.commit();
        }
    }
    @Test public void threeNewArchivesQueueAndExistingChatRemainsUsable()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        SharedPreferences prefs=ViewerUi.appearance(ctx);
        String oldRegistry=prefs.getString("archive_registry",null),oldActive=prefs.getString("active_archive",null);
        String existing="queue_"+UUID.randomUUID().toString().replace("-","");
        File[] zips=new File[3];
        int[] counts={12000,8000,4000};
        ArrayList<String> added=new ArrayList<>();
        CountDownLatch release=new CountDownLatch(1);
        MessageDb seed=new MessageDb(ctx,existing);
        try{
            android.database.sqlite.SQLiteDatabase sql=seed.getWritableDatabase();
            for(int i=1;i<=1000;i++)seed.stage(sql,"QA","2026-01-01 12:00","QUEUE_EXISTING_"+i,null,"");
            seed.publishStaged(sql);seed.close();
            for(int i=0;i<3;i++)zips[i]=fixture(ctx,"queue-"+i,counts[i],i==0);
            prefs.edit().putString("archive_registry",new JSONArray().put(new JSONObject().put("key",existing).put("name","Existing queue QA").put("tree","")).toString()).putString("active_archive",existing).commit();
            UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                UiObject2 chat=device.wait(Until.findObject(By.textContains("Existing queue QA")),15000);
                assertNotNull(chat);chat.click();
                assertNotNull(device.wait(Until.findObject(By.text("QUEUE_EXISTING_1")),15000));
                final long start=android.os.SystemClock.elapsedRealtime();
                scenario.onActivity(a->a.onActivityResult(57,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(zips[0]))));
                AtomicReference<AlertDialog> dialog=new AtomicReference<>();
                waitUntil("Encrypted ZIP must prompt",()->{
                    scenario.onActivity(a->{Object d=field(a,"archivePasswordDialog");if(d instanceof AlertDialog&&((AlertDialog)d).isShowing())dialog.set((AlertDialog)d);});
                    return dialog.get()!=null;
                },30000);
                android.util.Log.i("ImportQueueQA","password_ui_ms="+(android.os.SystemClock.elapsedRealtime()-start));
                CountDownLatch reached=new CountDownLatch(1);
                scenario.onActivity(a->{
                    // Hold extraction after authentication. On the old shared
                    // worker this would also prevent loading the original chat.
                    ExecutorService importer;
                    try{importer=(ExecutorService)field(a,"freshImportWorker");}
                    catch(AssertionError legacy){importer=(ExecutorService)field(a,"worker");}
                    importer.execute(()->{
                        reached.countDown();
                        try{release.await(90,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                    });
                    EditText pass=input(dialog.get().getWindow().getDecorView());
                    assertNotNull(pass);pass.setText("queue-test-password");
                    assertTrue(dialog.get().getButton(AlertDialog.BUTTON_POSITIVE).performClick());
                });
                assertTrue(reached.await(15,TimeUnit.SECONDS));
                long navigation=android.os.SystemClock.elapsedRealtime();
                device.pressBack();
                assertNotNull("Back must open chat list while import is blocked",device.wait(Until.findObject(By.text("Мои переписки")),10000));
                scenario.onActivity(a->{
                    Intent two=new Intent();
                    ClipData clip=ClipData.newRawUri("second",Uri.fromFile(zips[1]));
                    clip.addItem(new ClipData.Item(Uri.fromFile(zips[2])));
                    two.setClipData(clip);a.onActivityResult(57,Activity.RESULT_OK,two);
                    assertEquals(2,((Deque<?>)field(a,"freshImportQueue")).size());
                    assertFalse("Fresh import must not hold in-place import lock",(boolean)field(a,"importing"));
                });
                chat=device.wait(Until.findObject(By.textContains("Existing queue QA")),10000);
                assertNotNull(chat);chat.click();
                assertNotNull("Existing chat must load while archive worker is deliberately blocked",device.wait(Until.findObject(By.text("QUEUE_EXISTING_1")),10000));
                android.util.Log.i("ImportQueueQA","existing_chat_back_and_open_ms="+(android.os.SystemClock.elapsedRealtime()-navigation));
                scenario.onActivity(a->{
                    assertEquals(existing,field(a,"activeKey"));assertFalse((boolean)field(a,"home"));
                    assertNotNull(field(a,"freshImport"));
                    assertEquals(2,((Deque<?>)field(a,"freshImportQueue")).size());
                });
                release.countDown();
                long importStart=android.os.SystemClock.elapsedRealtime();
                waitUntil("All three archives must publish in FIFO order",()->{
                    final boolean[] done={false};
                    scenario.onActivity(a->{
                        JSONArray list=(JSONArray)field(a,"archives");
                        added.clear();
                        for(int i=1;i<list.length();i++)added.add(list.optJSONObject(i).optString("key"));
                        done[0]=field(a,"freshImport")==null&&((Deque<?>)field(a,"freshImportQueue")).isEmpty()&&list.length()==4;
                        if(done[0]){
                            assertEquals(existing,field(a,"activeKey"));assertFalse((boolean)field(a,"home"));
                            for(int i=0;i<3;i++)assertEquals(zips[i].getName(),list.optJSONObject(i+1).optString("name"));
                        }
                    });
                    return done[0];
                },180000);
                assertNotNull(device.wait(Until.findObject(By.text("QUEUE_EXISTING_1")),10000));
                for(int i=0;i<3;i++){
                    MessageDb imported=new MessageDb(ctx,added.get(i));
                    try{
                        assertEquals(counts[i],imported.totalMessages());
                        assertTrue(imported.page(0,1,"",false,"",false,false).get(0).body.startsWith("queue-"+i+" сообщение 1"));
                        try(android.database.Cursor attachments=imported.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM attachments",null)){
                            assertTrue(attachments.moveToFirst());assertEquals(counts[i]/20,attachments.getInt(0));
                        }
                    }
                    finally{imported.close();}
                }
                android.util.Log.i("ImportQueueQA","imported=3 messages=24000 media_bytes="+(3L*8*1024*1024)+" elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-importStart));
            }
        }finally{
            release.countDown();seed.close();
            for(String key:added){ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(new File(new File(ctx.getFilesDir(),"telegram_imports"),key));}
            ctx.deleteDatabase(DeepChatContext.dbName(existing));
            for(File z:zips)if(z!=null)z.delete();
            SharedPreferences.Editor restore=prefs.edit();
            if(oldRegistry==null)restore.remove("archive_registry");else restore.putString("archive_registry",oldRegistry);
            if(oldActive==null)restore.remove("active_archive");else restore.putString("active_archive",oldActive);
            restore.remove("read_id_"+existing).remove("read_top_"+existing).remove("read_offset_"+existing).commit();
        }
    }
}
