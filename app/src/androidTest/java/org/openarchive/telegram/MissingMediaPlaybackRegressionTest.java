package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** A Telegram HTML export may contain references to media that was not downloaded.
 * The app must not claim to be playing a missing file.
 */
@RunWith(AndroidJUnit4.class)
public class MissingMediaPlaybackRegressionTest {
    @Rule public ActivityTestRule<MainActivity> activity=new ActivityTestRule<>(MainActivity.class);

    private static Object get(MainActivity a,String field) throws Exception {
        Field f=MainActivity.class.getDeclaredField(field);
        f.setAccessible(true);return f.get(a);
    }
    private static void set(MainActivity a,String field,Object value)throws Exception {
        Field f=MainActivity.class.getDeclaredField(field);
        f.setAccessible(true);f.set(a,value);
    }
    /** Production round playback requires a registered origin, not merely a
     * temporary DocumentFolder. Use the same identity contract as real imports. */
    private static void registerFixtureArchive(MainActivity a,String key,File folder)throws Exception{
        org.json.JSONArray original=(org.json.JSONArray)get(a,"archives");
        org.json.JSONArray registry=new org.json.JSONArray(original.toString());
        registry.put(new org.json.JSONObject().put("key",key).put("name","Synthetic media")
            .put("tree","local:"+folder.getAbsolutePath()));
        set(a,"archives",registry);set(a,"activeKey",key);
        set(a,"folder",new DocumentFolder(a.getContentResolver(),folder));
    }
    private static MessageDb.Attachment missing(String kind){
        MessageDb.Attachment a=new MessageDb.Attachment();
        a.kind=kind;a.author="Synthetic";a.date="2026-01-01";
        a.path=kind.equals("round")?"round_video/unavailable.mp4":"voice_messages/unavailable.ogg";
        return a;
    }
    private void assertStripClears() throws Exception {
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        AtomicBoolean hidden=new AtomicBoolean(false);
        long until=SystemClock.uptimeMillis()+7000;
        while(SystemClock.uptimeMillis()<until) {
            inst.runOnMainSync(()->{
                try {
                    LinearLayout strip=(LinearLayout)get(activity.getActivity(),"playerStrip");
                    hidden.set(strip.getVisibility()==View.GONE);
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            if(hidden.get())break;
            SystemClock.sleep(100);
        }
        assertTrue("Missing media left a fake playing strip",hidden.get());
    }
    @Test public void missingVoiceDoesNotLeavePlaybackControlsVisible() throws Exception {
        MainActivity a=activity.getActivity();
        File empty=new File(a.getCacheDir(),"missing-voice-"+UUID.randomUUID());
        assertTrue(empty.mkdirs());
        try{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try {
                    set(a,"folder",new DocumentFolder(a.getContentResolver(),empty));
                    Method voice=MainActivity.class.getDeclaredMethod("voice",MessageDb.Attachment.class,boolean.class);
                    voice.setAccessible(true);
                    LinearLayout tile=(LinearLayout)voice.invoke(a,missing("voice"),false);
                    FrameLayout root=(FrameLayout)get(a,"root");
                    root.addView(tile,new FrameLayout.LayoutParams(-2,-2));
                    LinearLayout inner=(LinearLayout)tile.getChildAt(0);
                    TextView play=(TextView)inner.getChildAt(0);
                    assertTrue(play.performClick());
                    assertEquals(View.VISIBLE,((LinearLayout)get(a,"playerStrip")).getVisibility());
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            assertStripClears();
        }finally{empty.delete();}
    }
    @Test public void galleryVoiceUsesOfflinePlayerInsteadOfExternalApp() throws Exception {
        MainActivity a=activity.getActivity();
        File empty=new File(a.getCacheDir(),"missing-gallery-voice-"+UUID.randomUUID());
        assertTrue(empty.mkdirs());
        try{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{
                    set(a,"folder",new DocumentFolder(a.getContentResolver(),empty));
                    Method open=MainActivity.class.getDeclaredMethod("openMedia",MessageDb.Attachment.class);
                    open.setAccessible(true);
                    open.invoke(a,missing("voice"));
                    assertEquals("Media gallery must use the built-in player",View.VISIBLE,
                        ((LinearLayout)get(a,"playerStrip")).getVisibility());
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            assertStripClears();
        }finally{empty.delete();}
    }
    @Test public void missingRoundDoesNotLeavePlaybackControlsVisible() throws Exception {
        MainActivity a=activity.getActivity();
        File empty=new File(a.getCacheDir(),"missing-round-"+UUID.randomUUID());
        assertTrue(empty.mkdirs());
        try{
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{
                    set(a,"folder",new DocumentFolder(a.getContentResolver(),empty));
                    Method show=MainActivity.class.getDeclaredMethod("showFloatingRound",MessageDb.Attachment.class);
                    show.setAccessible(true);show.invoke(a,missing("round"));
                    assertEquals(View.VISIBLE,((LinearLayout)get(a,"playerStrip")).getVisibility());
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            assertStripClears();
        }finally{empty.delete();}
    }

    @Test public void galleryVoiceKeepsTitleAndHonorsPauseBeforeDecoderReady()throws Exception{
        MainActivity a=activity.getActivity();
        File dir=new File(a.getCacheDir(),"mini-voice-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        Object originalFolder=get(a,"folder");
        Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        try{
            copyAsset("voice-long.ogg",new File(dir,"voice.ogg"));
            MessageDb.Attachment item=missing("voice");item.path="voice.ogg";
            inst.runOnMainSync(()->{
                try{
                    set(a,"folder",new DocumentFolder(a.getContentResolver(),dir));
                    Method open=MainActivity.class.getDeclaredMethod("openMedia",MessageDb.Attachment.class);
                    open.setAccessible(true);open.invoke(a,item);
                    assertTrue((Boolean)get(a,"audioPreparing"));
                    TextView title=(TextView)get(a,"playerText"),time=(TextView)get(a,"playerTime");
                    assertEquals("Голосовое · Synthetic",title.getText().toString());
                    assertEquals("Загрузка…",time.getText().toString());
                    ((View)get(a,"playerPause")).performClick();
                    assertFalse((Boolean)get(a,"audioPlayRequested"));
                }catch(Exception e){throw new AssertionError(e);}
            });
            AtomicBoolean ready=new AtomicBoolean(false);
            long deadline=SystemClock.uptimeMillis()+10000;
            while(SystemClock.uptimeMillis()<deadline&&!ready.get()){
                inst.runOnMainSync(()->{
                    try{
                        android.media.MediaPlayer player=(android.media.MediaPlayer)get(a,"player");
                        if(player==null||(Boolean)get(a,"audioPreparing"))return;
                        assertFalse("Decoder ignored pause during preparation",player.isPlaying());
                        assertEquals("Голосовое · Synthetic",((TextView)get(a,"playerText")).getText().toString());
                        String time=((TextView)get(a,"playerTime")).getText().toString();
                        ready.set(time.contains(" / "));
                    }catch(Exception e){throw new AssertionError(e);}
                });
                SystemClock.sleep(50);
            }
            assertTrue("Prepared voice never published separate timing",ready.get());
            inst.runOnMainSync(()->{
                try{
                    ((View)get(a,"playerPause")).performClick();
                    assertTrue(((android.media.MediaPlayer)get(a,"player")).isPlaying());
                    Method stop=MainActivity.class.getDeclaredMethod("stopPlayback");stop.setAccessible(true);stop.invoke(a);
                    assertEquals(View.GONE,((View)get(a,"playerStrip")).getVisibility());
                    assertEquals("▶",((TextView)get(a,"playerPause")).getText().toString());
                    assertEquals("",((TextView)get(a,"playerTime")).getText().toString());
                }catch(Exception e){throw new AssertionError(e);}
            });
        }finally{
            inst.runOnMainSync(()->{
                try{
                    Method stop=MainActivity.class.getDeclaredMethod("stopPlayback");stop.setAccessible(true);stop.invoke(a);
                    set(a,"folder",originalFolder);
                }catch(Exception e){throw new AssertionError(e);}
            });
            ArchiveFileImport.deleteTree(dir);
        }
    }

    private void copyAsset(String asset,File target)throws Exception{
        try(java.io.InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(asset);
            java.io.OutputStream out=new java.io.FileOutputStream(target)){
            byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
        }
    }
    private String expectedDuration(File file)throws Exception{
        android.media.MediaMetadataRetriever r=new android.media.MediaMetadataRetriever();
        try{
            r.setDataSource(file.getAbsolutePath());
            int seconds=(int)(Long.parseLong(r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION))/1000);
            return String.format(java.util.Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
        }finally{r.release();}
    }
    private TextView requestDuration(MainActivity a,File folder,String archive,String path)throws Exception{
        final TextView[] result=new TextView[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            try{
                set(a,"folder",new DocumentFolder(a.getContentResolver(),folder));set(a,"activeKey",archive);
                result[0]=new TextView(a);result[0].setText("pending");
                Method load=MainActivity.class.getDeclaredMethod("loadDuration",String.class,TextView.class);
                load.setAccessible(true);load.invoke(a,path,result[0]);
            }catch(Exception ex){throw new AssertionError(ex);}
        });
        return result[0];
    }
    private void awaitDuration(TextView target,String expected)throws Exception{
        java.util.concurrent.atomic.AtomicReference<String> value=new java.util.concurrent.atomic.AtomicReference<>("");
        long until=SystemClock.uptimeMillis()+7000;
        while(SystemClock.uptimeMillis()<until){
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->value.set(target.getText().toString()));
            if(expected.equals(value.get()))return;
            SystemClock.sleep(50);
        }
        assertEquals(expected,value.get());
    }
    @Test public void sameMediaPathInDifferentChatsHasItsOwnDuration()throws Exception{
        MainActivity a=activity.getActivity();String key=UUID.randomUUID().toString();
        File first=new File(a.getCacheDir(),"duration-a-"+key),second=new File(a.getCacheDir(),"duration-b-"+key);
        assertTrue(first.mkdirs());assertTrue(second.mkdirs());
        try{
            File one=new File(first,"same.mp4"),two=new File(second,"same.mp4");
            copyAsset("short-round.mp4",one);copyAsset("regular-video.mp4",two);
            String aDuration=expectedDuration(one),bDuration=expectedDuration(two);
            assertNotEquals("Synthetic files must have distinct durations",aDuration,bDuration);
            awaitDuration(requestDuration(a,first,"synthetic-a-"+key,"same.mp4"),aDuration);
            awaitDuration(requestDuration(a,second,"synthetic-b-"+key,"same.mp4"),bDuration);
        }finally{ArchiveFileImport.deleteTree(first);ArchiveFileImport.deleteTree(second);}
    }
    @Test public void durationProbeIsDiscardableButPlaybackWorkSurvives()throws Exception{
        MainActivity a=activity.getActivity();
        File dir=new File(a.getCacheDir(),"duration-queue-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        Object originalFolder=get(a,"folder"),originalKey=get(a,"activeKey");
        java.util.concurrent.ThreadPoolExecutor pool=(java.util.concurrent.ThreadPoolExecutor)get(a,"mediaWorker");
        java.util.concurrent.CountDownLatch occupied=new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch release=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch survivor=new java.util.concurrent.CountDownLatch(1);
        Runnable hold=()->{occupied.countDown();try{release.await(10,java.util.concurrent.TimeUnit.SECONDS);}
            catch(InterruptedException e){Thread.currentThread().interrupt();}};
        try{
            pool.execute(hold);pool.execute(hold);
            assertTrue("Both decoder workers must be occupied",occupied.await(5,java.util.concurrent.TimeUnit.SECONDS));
            final int token=(Integer)get(a,"loadToken");
            TextView target=requestDuration(a,dir,"duration-queue-"+UUID.randomUUID(),"never-present.mp4");
            Runnable nonPreview=survivor::countDown;pool.execute(nonPreview);
            assertTrue("Duration must use disposable preview wrapper",pool.getQueue().stream()
                .anyMatch(r->r instanceof MediaPreviewWork&&((MediaPreviewWork)r).generation==token));
            assertTrue(MediaPreviewWork.discardObsolete(pool.getQueue(),token+1)>0);
            assertTrue("Non-preview media work must remain queued",pool.getQueue().contains(nonPreview));
            release.countDown();
            assertTrue(survivor.await(5,java.util.concurrent.TimeUnit.SECONDS));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->assertEquals("pending",target.getText().toString()));
        }finally{
            release.countDown();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{set(a,"folder",originalFolder);set(a,"activeKey",originalKey);}
                catch(Exception e){throw new AssertionError(e);}
            });
            ArchiveFileImport.deleteTree(dir);
        }
    }

    @Test public void durationIsRetriedWhenMissingFileAppears()throws Exception{
        MainActivity a=activity.getActivity();String key=UUID.randomUUID().toString();
        File folder=new File(a.getCacheDir(),"duration-missing-"+key);assertTrue(folder.mkdirs());
        try{
            awaitDuration(requestDuration(a,folder,"synthetic-"+key,"later.mp4"),"—");
            File media=new File(folder,"later.mp4");copyAsset("short-round.mp4",media);
            awaitDuration(requestDuration(a,folder,"synthetic-"+key,"later.mp4"),expectedDuration(media));
        }finally{ArchiveFileImport.deleteTree(folder);}
    }

    @Test public void floatingRoundResumesAfterDelayedMediaResolution()throws Exception{
        MainActivity a=activity.getActivity();String key=UUID.randomUUID().toString();
        File folder=new File(a.getCacheDir(),"floating-resume-"+key);assertTrue(folder.mkdirs());
        File file=new File(folder,"round.mp4");copyAsset("short-round.mp4",file);
        Object oldRegistry=get(a,"archives"),oldKey=get(a,"activeKey"),oldFolder=get(a,"folder");
        java.util.concurrent.CountDownLatch started=new java.util.concurrent.CountDownLatch(2);
        java.util.concurrent.CountDownLatch release=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService pool=(java.util.concurrent.ExecutorService)get(a,"mediaWorker");
        for(int i=0;i<2;i++)pool.execute(()->{
            started.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}
        });
        try{
            assertTrue("Media workers were not blocked",started.await(5,java.util.concurrent.TimeUnit.SECONDS));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{
                    registerFixtureArchive(a,"synthetic-floating-"+key,folder);
                    set(a,"floatingStart",2000);
                    MessageDb.Attachment note=new MessageDb.Attachment();note.kind="round";note.path="round.mp4";note.author="Synthetic";
                    Method show=MainActivity.class.getDeclaredMethod("showFloatingRound",MessageDb.Attachment.class);
                    show.setAccessible(true);show.invoke(a,note);
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            // Force the old 650 ms resume timer to expire while no player exists.
            SystemClock.sleep(900);release.countDown();
            java.util.concurrent.atomic.AtomicBoolean playing=new java.util.concurrent.atomic.AtomicBoolean();
            long readyDeadline=SystemClock.uptimeMillis()+10000;
            while(!playing.get()&&SystemClock.uptimeMillis()<readyDeadline){
                InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                    try{android.media.MediaPlayer p=(android.media.MediaPlayer)get(a,"player");playing.set(p!=null&&p.isPlaying());}
                    catch(Exception ignored){}
                });
                SystemClock.sleep(40);
            }
            assertTrue("Floating video never started",playing.get());
            java.util.concurrent.atomic.AtomicInteger position=new java.util.concurrent.atomic.AtomicInteger(-1);
            long seekDeadline=SystemClock.uptimeMillis()+1100;
            while(position.get()<1500&&SystemClock.uptimeMillis()<seekDeadline){
                InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                    try{android.media.MediaPlayer p=(android.media.MediaPlayer)get(a,"player");if(p!=null)position.set(p.getCurrentPosition());}
                    catch(Exception ignored){}
                });
                if(position.get()<1500)SystemClock.sleep(40);
            }
            assertTrue("Floating video restarted instead of resuming: "+position.get(),position.get()>=1500);
        }finally{
            release.countDown();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{Method close=MainActivity.class.getDeclaredMethod("closeFloatingRound");close.setAccessible(true);close.invoke(a);
                    set(a,"archives",oldRegistry);set(a,"activeKey",oldKey);set(a,"folder",oldFolder);}
                catch(Exception e){throw new AssertionError(e);}
            });
            ArchiveFileImport.deleteTree(folder);
        }
    }

    private MessageDb seededRoundChat(Context ctx,String key)throws Exception{
        MessageDb db=new MessageDb(ctx,key);android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
        long first=db.stage(sql,"Synthetic","2026-01-01","First","one.mp4","round");
        db.stageAttachment(sql,first,"one.mp4","round");
        long second=db.stage(sql,"Synthetic","2026-01-01","Second","two.mp4","round");
        db.stageAttachment(sql,second,"two.mp4","round");db.publishStaged(sql);return db;
    }
    private void checkAdjacentRequest(int action)throws Exception{
        MainActivity a=activity.getActivity();String key=UUID.randomUUID().toString().replace("-","");
        File folder=new File(a.getCacheDir(),"adjacent-"+key);assertTrue(folder.mkdirs());
        copyAsset("short-round.mp4",new File(folder,"two.mp4"));
        MessageDb oldDb=(MessageDb)get(a,"db");Object oldFolder=get(a,"folder"),oldKey=get(a,"activeKey"),oldRegistry=get(a,"archives");
        MessageDb first=seededRoundChat(a,"next_a_"+key),second=seededRoundChat(a,"next_b_"+key);
        MessageDb.Attachment current=first.attachmentsForMessage(1).get(0);
        java.util.concurrent.ExecutorService executor=(java.util.concurrent.ExecutorService)get(a,"worker");
        java.util.concurrent.CountDownLatch started=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release=new java.util.concurrent.CountDownLatch(1);
        executor.execute(()->{started.countDown();try{release.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}});
        try{
            assertTrue("Background worker not blocked",started.await(5,java.util.concurrent.TimeUnit.SECONDS));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{
                    registerFixtureArchive(a,"next_b_"+key,folder);
                    registerFixtureArchive(a,"next_a_"+key,folder);
                    set(a,"db",first);set(a,"playingAttachment",current);set(a,"roundPlaybackArchive","next_a_"+key);
                    Method next=MainActivity.class.getDeclaredMethod("playAdjacent",boolean.class);
                    next.setAccessible(true);next.invoke(a,true);
                    if(action!=0){
                        // For action 3 let the query post its UI callback while
                        // the main thread is occupied, then close before delivery.
                        if(action==3){release.countDown();executor.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);}
                        Method stop=MainActivity.class.getDeclaredMethod("stopPlayback");stop.setAccessible(true);stop.invoke(a);
                        if(action==2){set(a,"db",second);set(a,"activeKey","next_b_"+key);}
                    }
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            release.countDown();executor.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            java.util.concurrent.atomic.AtomicBoolean floating=new java.util.concurrent.atomic.AtomicBoolean();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{floating.set(get(a,"floatingPanel")!=null);}catch(Exception ex){throw new AssertionError(ex);}
            });
            if(action==0)assertTrue("Current request must open adjacent media",floating.get());
            else assertFalse("Stale adjacent media reopened playback",floating.get());
        }finally{
            release.countDown();executor.submit(()->{}).get(10,java.util.concurrent.TimeUnit.SECONDS);
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{
                    Method close=MainActivity.class.getDeclaredMethod("closeFloatingRound");close.setAccessible(true);close.invoke(a);
                    Method stop=MainActivity.class.getDeclaredMethod("stopPlayback");stop.setAccessible(true);stop.invoke(a);
                    set(a,"db",oldDb);set(a,"folder",oldFolder);set(a,"activeKey",oldKey);set(a,"archives",oldRegistry);
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            first.close();second.close();a.deleteDatabase("telegram_next_a_"+key+".db");a.deleteDatabase("telegram_next_b_"+key+".db");
            ArchiveFileImport.deleteTree(folder);
        }
    }
    @Test public void currentAdjacentRequestStillOpensMedia()throws Exception{checkAdjacentRequest(0);}
    @Test public void closingPlayerCancelsPendingAdjacentRequest()throws Exception{checkAdjacentRequest(1);}
    @Test public void changingChatCancelsPendingAdjacentRequest()throws Exception{checkAdjacentRequest(2);}
    @Test public void closingPlayerDiscardsAlreadyPostedAdjacentResult()throws Exception{checkAdjacentRequest(3);}

}
