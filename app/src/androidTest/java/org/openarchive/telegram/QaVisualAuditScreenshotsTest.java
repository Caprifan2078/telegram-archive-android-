package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.view.View;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import androidx.test.uiautomator.UiDevice;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/**
 * Non-mutating visual QA. Screenshots contain ONLY synthetic conversations,
 * staged in a throwaway local database and restored after capture.
 */
@RunWith(AndroidJUnit4.class)
public final class QaVisualAuditScreenshotsTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private final UiDevice device=UiDevice.getInstance(inst);

    private Object get(MainActivity a,String n)throws Exception{
        Field f=MainActivity.class.getDeclaredField(n);f.setAccessible(true);return f.get(a);
    }
    private void put(MainActivity a,String n,Object v)throws Exception{
        Field f=MainActivity.class.getDeclaredField(n);f.setAccessible(true);f.set(a,v);
    }
    private void method(MainActivity a,String name,Class<?>[] types,Object... args)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);m.invoke(a,args);
    }
    private void ui(MainActivity a,String name)throws Exception{
        inst.runOnMainSync(()->{
            try{method(a,name,new Class<?>[0]);}
            catch(Exception e){throw new AssertionError(e);}
        });
    }
    private void idle(MainActivity a)throws Exception{
        CountDownLatch latch=new CountDownLatch(1);
        ((ExecutorService)get(a,"worker")).execute(latch::countDown);
        assertTrue("Worker stuck on "+get(a,"screen"),latch.await(20,TimeUnit.SECONDS));
        inst.waitForIdleSync();
        Thread.sleep(250);
    }
    private void awaitPackage(MainActivity a,boolean picker){
        long deadline=android.os.SystemClock.uptimeMillis()+15000;
        while(android.os.SystemClock.uptimeMillis()<deadline){
            String pkg=device.getCurrentPackageName();
            boolean ready=picker?pkg!=null&&(pkg.contains("documentsui")||pkg.contains("intentresolver")||pkg.contains("resolver")):a.getPackageName().equals(pkg);
            if(ready){device.waitForIdle();android.os.SystemClock.sleep(350);return;}
            android.os.SystemClock.sleep(150);
        }
        fail("Wrong foreground window, picker="+picker+" actual="+device.getCurrentPackageName());
    }
    private void awaitText(String text){
        assertNotNull("Expected visible content before capture: "+text,
            device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.textContains(text)),20000));
        device.waitForIdle();
    }
    private void rejectPinkScreen(File png)throws Exception{
        android.graphics.Bitmap image=android.graphics.BitmapFactory.decodeFile(png.getAbsolutePath());
        assertNotNull("Invalid screenshot",image);
        try{
            long pink=0,total=0;
            for(int y=image.getHeight()/10;y<image.getHeight()*9/10;y+=4)
                for(int x=0;x<image.getWidth();x+=4){
                    int p=image.getPixel(x,y),r=android.graphics.Color.red(p),g=android.graphics.Color.green(p),b=android.graphics.Color.blue(p);
                    if(r>=145&&b>=100&&r-g>=55&&b-g>=35)pink++;
                    total++;
                }
            assertTrue("Unexpected saturated pink/magenta area: "+pink+"/"+total,pink*100<total*3);
        }finally{image.recycle();}
    }
    private boolean visiblyDifferent(File first,File second){
        android.graphics.Bitmap a=android.graphics.BitmapFactory.decodeFile(first.getAbsolutePath());
        android.graphics.Bitmap b=android.graphics.BitmapFactory.decodeFile(second.getAbsolutePath());
        assertNotNull("Missing baseline screenshot",a);assertNotNull("Missing picker screenshot",b);
        try{
            if(a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight())return true;
            int changed=0,total=0;
            for(int y=a.getHeight()*8/100;y<a.getHeight()*92/100;y+=12)
                for(int x=0;x<a.getWidth();x+=12){
                    int p=a.getPixel(x,y),q=b.getPixel(x,y);
                    if(Math.abs(android.graphics.Color.red(p)-android.graphics.Color.red(q))>20||
                        Math.abs(android.graphics.Color.green(p)-android.graphics.Color.green(q))>20||
                        Math.abs(android.graphics.Color.blue(p)-android.graphics.Color.blue(q))>20)changed++;
                    total++;
                }
            return total>0&&changed*100>=total*5;
        }finally{a.recycle();b.recycle();}
    }
    private void shot(MainActivity a,String name)throws Exception{
        idle(a);
        awaitPackage(a,name.equals("02-import"));
        File folder=a.getExternalFilesDir("visual-audit");
        assertNotNull(folder);assertTrue(folder.isDirectory()||folder.mkdirs());
        File png=new File(folder,name+".png");
        assertTrue("Screenshot failed: "+name,device.takeScreenshot(png));
        if(name.equals("02-import")){
            File home=new File(folder,"01-home.png");
            long deadline=android.os.SystemClock.uptimeMillis()+10000;
            while(!visiblyDifferent(home,png)&&android.os.SystemClock.uptimeMillis()<deadline){
                android.os.SystemClock.sleep(350);
                awaitPackage(a,true);
                assertTrue("Picker screenshot failed on retry",device.takeScreenshot(png));
            }
            assertTrue("Picker capture must not be a duplicate of the home screen",visiblyDifferent(home,png));
        }
        assertTrue("Screenshot too small: "+name,png.length()>12000);
        if(!name.equals("02-import"))rejectPinkScreen(png);
        // Scoped storage hides Android/data from host ADB. Publish ONLY synthetic
        // emulator captures to MediaStore Pictures, which survives test-app uninstall.
        android.content.ContentValues values=new android.content.ContentValues();
        values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME,name+".png");
        values.put(android.provider.MediaStore.Images.Media.MIME_TYPE,"image/png");
        values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,"Pictures/TelegramViewerVisualAudit");
        values.put(android.provider.MediaStore.Images.Media.IS_PENDING,1);
        android.net.Uri saved=a.getContentResolver().insert(
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
        assertNotNull("MediaStore did not create screenshot",saved);
        try(java.io.InputStream in=new java.io.FileInputStream(png);
            java.io.OutputStream out=a.getContentResolver().openOutputStream(saved)){
            assertNotNull("MediaStore output stream unavailable",out);
            byte[] buffer=new byte[32768];int count;
            while((count=in.read(buffer))!=-1)out.write(buffer,0,count);
        }
        android.content.ContentValues ready=new android.content.ContentValues();
        ready.put(android.provider.MediaStore.Images.Media.IS_PENDING,0);
        a.getContentResolver().update(saved,ready,null,null);
        System.out.println("VISUAL_CAPTURE "+name+" "+png.getAbsolutePath()+" bytes="+png.length());
    }

    private void copyMediaFixture(String asset,File destination)throws Exception{
        assertTrue(destination.getParentFile().isDirectory()||destination.getParentFile().mkdirs());
        try(java.io.InputStream in=inst.getContext().getAssets().open(asset);
            java.io.OutputStream out=new java.io.FileOutputStream(destination)){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
    }
    @Test public void captureRealMainScreens()throws Exception {
        MainActivity a=rule.getActivity();
        String key="visual"+UUID.randomUUID().toString().replace("-","");
        String key2="visual"+UUID.randomUUID().toString().replace("-","");
        MessageDb synthetic=new MessageDb(a,key);
        MessageDb second=new MessageDb(a,key2);
        SQLiteDatabase sql=synthetic.getWritableDatabase();
        synthetic.clearStage(sql);
        String[] lines={
            "Привет! Это пример переписки для проверки интерфейса.",
            "Всё хорошо, давай обсудим фотографии и поездку.",
            "Сегодня получилось скачать наш архив сообщений.",
            "А где находится функция поиска по истории?",
            "Нажми на название чата, там собраны фотографии и файлы.",
            "Очень удобно. А экспорт в PDF есть?",
            "Да, отдельная кнопка PDF вверху переписки.",
            "Завтра сможем продолжить обсуждение?",
            "Конечно, примерно после 17:00.",
            "Отправлю список задач.",
            "Сначала надо закончить оформление.",
            "Хорошая идея, минимализм лучше перегруженных меню.",
            "Это ещё один пример текстового сообщения.",
            "Важно, чтобы можно было быстро найти нужный день."
        };
        for(int i=0;i<lines.length;i++){
            String d=String.format(java.util.Locale.ROOT,"2026-11-%02d %02d:15:00",1+i/5,10+i%5);
            // Local fake file names exercise populated gallery layout without
            // putting a real person's photos into public CI artifacts.
            String path=i==1?"photos/qa_photo01.jpg":i==4?"photos/qa_photo02.jpg":
                i==6?"video/qa_video01.mp4":null;
            String kind=i==6?"video":path==null?"":"image";
            long id=synthetic.stage(sql,i%2==0?"Александр":"Мария",d,lines[i],path,kind);
            if(path!=null)synthetic.stageAttachment(sql,id,path,kind);
        }
        synthetic.publishStaged(sql);
        assertEquals("Fixture must include both photos",2,synthetic.mediaCount("image"));
        assertEquals("Fixture must include photos and video",3,synthetic.mediaCount("visual"));
        // Real dated events exercise the actual timeline, not only its empty state.
        java.util.List<MessageDb.Item> chatItems=synthetic.page(0,14,"",false,"",false,false);
        assertTrue("Synthetic chat missing timeline anchors",chatItems.size()>=10);
        synthetic.addRelationshipEvent("Первый разговор","Начало общей истории",chatItems.get(1).id,0);
        synthetic.addRelationshipEvent("Планы на поездку","Обсудили будущую встречу",chatItems.get(8).id,0);
        SQLiteDatabase sql2=second.getWritableDatabase();
        second.clearStage(sql2);
        second.stage(sql2,"Студент","2026-11-03 11:20:00","Завтра сдаём контрольную работу.",null,"");
        second.publishStaged(sql2);
        Object oldDb=get(a,"db"),oldKey=get(a,"activeKey"),oldName=get(a,"activeName"),
            oldHome=get(a,"home"),oldScreen=get(a,"screen"),oldFolder=get(a,"folder"),oldArchives=get(a,"archives");
        String oldActive=a.getPreferences(Context.MODE_PRIVATE).getString("active_archive","default");
        String oldRegistry=a.getPreferences(Context.MODE_PRIVATE).getString("archive_registry","[]");
        String oldGroups=a.getPreferences(Context.MODE_PRIVATE)
            .getString(MultiConversationRegistry.PREF_KEY,null);
        Object oldQ=get(a,"q"),oldDeep=get(a,"deep"),oldDualKey=get(a,"dualSecondKey"),
            oldDualName=get(a,"dualSecondName"),oldMultiGroup=get(a,"multiTimelineGroupId"),
            oldMultiPage=get(a,"multiTimelinePage"),oldMultiPerSource=get(a,"multiTimelinePerSource");
        File mediaRoot=new File(a.getCacheDir(),"visual-media-"+key);
        try{
            assertTrue(mediaRoot.mkdirs());
            copyMediaFixture("photo.png",new File(mediaRoot,"photos/qa_photo01.jpg"));
            copyMediaFixture("regular-video.mp4",new File(mediaRoot,"video/qa_video01.mp4"));
            // qa_photo02 deliberately remains absent.
            JSONArray entries=new JSONArray();
            entries.put(new JSONObject().put("key",key).put("name","Семья и друзья").put("tree",""));
            entries.put(new JSONObject().put("key",key2).put("name","Учебная группа").put("tree",""));
            inst.runOnMainSync(()->{
                try{
                    put(a,"archives",entries);put(a,"activeKey",key);put(a,"activeName","Семья и друзья");
                    put(a,"db",synthetic);put(a,"folder",null);put(a,"home",true);put(a,"screen","chat");
                    method(a,"renderHome",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"01-home");
            ui(a,"chooseFolder");shot(a,"02-import");
            device.pressBack();awaitPackage(a,false);inst.waitForIdleSync();
            ui(a,"showSideMenu");awaitText("Telegram Archive");shot(a,"03-drawer");
            device.pressBack();inst.waitForIdleSync();
            ui(a,"renderHome");
            inst.runOnMainSync(()->{
                try{method(a,"showChatActions",new Class<?>[]{String.class,String.class},key,"Семья и друзья");}
                catch(Exception e){throw new AssertionError(e);}
            });
            awaitText(a.getString(R.string.vis_rename));shot(a,"04-chat-actions");
            device.pressBack();inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                try{put(a,"home",false);put(a,"screen","chat");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            assertNotNull("Chat must actually finish loading before a visual capture",
                device.wait(androidx.test.uiautomator.Until.findObject(
                    androidx.test.uiautomator.By.text("Мария")),20000));
            awaitText("История сообщений");
            // A stale accessibility author can survive one transition; require a visible actual message body.
            long deadline=android.os.SystemClock.uptimeMillis()+20000;
            boolean body=false;
            while(android.os.SystemClock.uptimeMillis()<deadline&&!body){
                for(String line:lines)if(device.hasObject(androidx.test.uiautomator.By.textContains(line))){body=true;break;}
                if(!body)android.os.SystemClock.sleep(150);
            }
            assertTrue("No actual message body visible before capture",body);
            assertNotNull("Disconnected inline photo must explain unavailable preview",
                device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.descContains(
                    "qa_photo01.jpg · нажми для открытия, удерживай для действий · Предпросмотр недоступен")),10000));
            shot(a,"05-chat");
            inst.runOnMainSync(()->{
                try{put(a,"folder",new DocumentFolder(a.getContentResolver(),mediaRoot));method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            assertNotNull("Connected inline photo must decode",
                device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.descContains(
                    "qa_photo01.jpg · нажми для открытия, удерживай для действий · Предпросмотр готов")),15000));
            shot(a,"05-chat-connected");
            ui(a,"showConversationInfo");device.waitForIdle();shot(a,"06-chat-info");
            device.pressBack();inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                try{View anchor=(View)get(a,"headerActions");method(a,"showConversationMenu",new Class<?>[]{View.class},anchor);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"07-chat-menu");
            device.pressBack();inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                try{put(a,"screen","media");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            inst.runOnMainSync(()->{
                try{
                    put(a,"folder",new DocumentFolder(a.getContentResolver(),mediaRoot));
                    put(a,"mediaKind","visual");put(a,"mediaOffset",0);method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            androidx.test.uiautomator.UiObject2 missing=device.wait(androidx.test.uiautomator.Until.findObject(
                androidx.test.uiautomator.By.descContains("qa_photo02.jpg")),20000);
            assertNotNull("Missing photo must actually be present in gallery",missing);
            assertNotNull("Missing fixture must expose its preview state on the named tile",
                device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.descContains(
                    "qa_photo02.jpg · нажми для открытия, удерживай для действий · Предпросмотр недоступен")),20000));
            assertNotNull("Real photo must expose successful preview on named tile",
                device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.descContains(
                    "qa_photo01.jpg · нажми для открытия, удерживай для действий · Предпросмотр готов")),20000));
            shot(a,"08-media");
            inst.runOnMainSync(()->{
                try{put(a,"screen","relationships");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"09-chronology-home");
            inst.runOnMainSync(()->{
                try{put(a,"chronologySection","calendar");put(a,"screen","chronology");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"10-chronology-periods");
            inst.runOnMainSync(()->{
                try{put(a,"screen","analytics");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"11-analytics");
            // Tap the actual accessible section chips; don't fake the panel by calling render methods.
            String[][] walkthrough={
                {"Графики","12-analytics-graphs"},
                {"Ритм","13-analytics-rhythm"},
                {"Участники","14-analytics-people"},
                {"Медиа и слова","15-analytics-content"},
                {"Обзор","16-analytics-overview-return"}
            };
            for(String[] step:walkthrough){
                androidx.test.uiautomator.UiObject2 chip=device.wait(
                    androidx.test.uiautomator.Until.findObject(
                        androidx.test.uiautomator.By.desc("Раздел анализа: "+step[0])),5000);
                assertNotNull("Analytics tab disappeared: "+step[0],chip);
                chip.click();
                shot(a,step[1]);
            }
            // Additional routes missing from earlier visual audits:
            // search modes, favorites, notes, cinema, dual chats, help, and groups.
            inst.runOnMainSync(()->{
                try{put(a,"q","архив");put(a,"deep",false);put(a,"screen","search");
                    method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"17-search-quick");
            inst.runOnMainSync(()->{
                try{put(a,"deep",true);method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"18-search-deep");
            inst.runOnMainSync(()->{
                try{put(a,"screen","favorites");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"19-favorites");
            inst.runOnMainSync(()->{
                try{put(a,"screen","saved");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"20-notes");
            inst.runOnMainSync(()->{
                try{put(a,"screen","cinema");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            awaitText("3 файла");
            assertNull("Incorrect Russian file count",device.findObject(androidx.test.uiautomator.By.textContains("1 файлов")));
            shot(a,"21-cinema");
            inst.runOnMainSync(()->{
                try{
                    put(a,"dualSecondKey",key2);put(a,"dualSecondName","Учебная группа");
                    put(a,"screen","dual_memories");method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"22-dual-memories");
            inst.runOnMainSync(()->{
                try{put(a,"screen","dual_compare");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"23-dual-compare");
            inst.runOnMainSync(()->{
                try{put(a,"screen","help");method(a,"showPage",new Class<?>[0]);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"24-help");
            a.getPreferences(Context.MODE_PRIVATE).edit()
                .putString(MultiConversationRegistry.PREF_KEY,"[]").commit();
            String group=MultiConversationRegistry.create(
                a.getPreferences(Context.MODE_PRIVATE),"Вася");
            java.util.Set<String> registered=new java.util.HashSet<>(
                java.util.Arrays.asList(key,key2));
            MultiConversationRegistry.add(a.getPreferences(Context.MODE_PRIVATE),
                group,key,"Telegram",registered);
            MultiConversationRegistry.add(a.getPreferences(Context.MODE_PRIVATE),
                group,key2,"Второй аккаунт",registered);
            inst.runOnMainSync(()->{
                try{
                    put(a,"home",true);put(a,"screen","chat");
                    method(a,"renderHome",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"25-multi-chat-home");
            inst.runOnMainSync(()->{
                try{method(a,"openMultiTimeline",new Class<?>[]{String.class},group);}
                catch(Exception e){throw new AssertionError(e);}
            });
            shot(a,"26-multi-timeline");
            // MediaStore screenshots stay available to CI after app uninstall.
        }finally{
            idle(a);
            inst.runOnMainSync(()->{
                try{
                    put(a,"db",oldDb);put(a,"activeKey",oldKey);put(a,"activeName",oldName);
                    put(a,"home",oldHome);put(a,"screen",oldScreen);put(a,"folder",oldFolder);
                    put(a,"archives",oldArchives);
                    put(a,"q",oldQ);put(a,"deep",oldDeep);
                    put(a,"dualSecondKey",oldDualKey);put(a,"dualSecondName",oldDualName);
                    put(a,"multiTimelineGroupId",oldMultiGroup);
                    put(a,"multiTimelinePage",oldMultiPage);
                    put(a,"multiTimelinePerSource",oldMultiPerSource);
                    android.content.SharedPreferences.Editor edit=a.getPreferences(Context.MODE_PRIVATE).edit()
                        .putString("active_archive",oldActive).putString("archive_registry",oldRegistry);
                    if(oldGroups==null)edit.remove(MultiConversationRegistry.PREF_KEY);
                    else edit.putString(MultiConversationRegistry.PREF_KEY,oldGroups);
                    edit.commit();
                    method(a,"showPage",new Class<?>[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            synthetic.close();second.close();
            ArchiveFileImport.deleteTree(mediaRoot);
            a.deleteDatabase("telegram_"+key+".db");a.deleteDatabase("telegram_"+key2+".db");
        }
    }
}
