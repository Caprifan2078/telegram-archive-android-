package org.openarchive.telegram;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.io.*;
import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class RoundRingContinuityTest {
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    private static Object field(Object object,String name)throws Exception{
        Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);
    }
    private static RoundSeekRing ring(View v){
        if(v instanceof RoundSeekRing)return (RoundSeekRing)v;
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){RoundSeekRing r=ring(group.getChildAt(i));if(r!=null)return r;}
        }
        return null;
    }
    private void awaitPlayer(ActivityScenario<MainActivity> scenario,boolean floating)throws Exception{
        long deadline=SystemClock.uptimeMillis()+20000;
        AtomicBoolean ready=new AtomicBoolean();
        while(!ready.get()&&SystemClock.uptimeMillis()<deadline){
            scenario.onActivity(a->{try{
                android.media.MediaPlayer p=(android.media.MediaPlayer)field(a,"player");
                View strip=(View)field(a,"playerStrip");
                View panel=(View)field(a,"floatingPanel");
                View tile=(View)field(a,"inlineHolder");
                RoundSeekRing seek=tile==null?null:ring(tile);
                ready.set(Boolean.TRUE.equals(field(a,"roundDecoderPrepared"))&&Boolean.TRUE.equals(field(a,"roundFrameSeen"))&&p!=null&&p.isPlaying()&&strip.isShown()&&(panel!=null)==floating&&seek!=null&&seek.isShown());
            }catch(IllegalStateException preparing){}catch(Exception e){throw new AssertionError(e);}});
            if(!ready.get())SystemClock.sleep(150);
        }
        assertTrue("Actual round decoder, ring and persistent strip must be present; floating="+floating,ready.get());
    }
    private void awaitTransport(ActivityScenario<MainActivity> scenario,boolean playing)throws Exception{
        long deadline=SystemClock.uptimeMillis()+20000;
        AtomicBoolean ready=new AtomicBoolean();
        while(!ready.get()&&SystemClock.uptimeMillis()<deadline){
            scenario.onActivity(a->{try{
                android.media.MediaPlayer p=(android.media.MediaPlayer)field(a,"player");
                MessageDb.Attachment attachment=(MessageDb.Attachment)field(a,"playingAttachment");
                View strip=(View)field(a,"playerStrip");
                ready.set(Boolean.TRUE.equals(field(a,"roundDecoderPrepared"))&&p!=null&&
                    p.isPlaying()==playing&&attachment!=null&&"short-round.mp4".equals(attachment.path)&&strip.isShown());
            }catch(IllegalStateException preparing){}catch(Exception e){throw new AssertionError(e);}});
            if(!ready.get())SystemClock.sleep(150);
        }
        assertTrue("Prepared round with exact attachment and visible strip; playing="+playing,ready.get());
    }
    @Test public void clockwiseRingMapsCardinalPointsAndRejectsCenter(){
        assertEquals(0,RoundSeekRing.progressAt(50,0,50,50));
        assertEquals(250,RoundSeekRing.progressAt(100,50,50,50));
        assertEquals(500,RoundSeekRing.progressAt(50,100,50,50));
        assertEquals(750,RoundSeekRing.progressAt(0,50,50,50));
        assertFalse(RoundSeekRing.edge(50,50,50,50,43,10));
        assertTrue(RoundSeekRing.edge(93,50,50,50,43,10));
    }
    @Test public void actualRoundKeepsPlayerWhenScrollingAndRebuildingChat()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="round_ring_"+UUID.randomUUID().toString().replace("-","");
        String otherKey=key+"_other";
        File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        File clip=new File(folder,"short-round.mp4");
        try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("short-round.mp4");OutputStream out=new FileOutputStream(clip)){
            byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
        String name=new ComponentName(ctx,MainActivity.class).getShortClassName();if(name.startsWith("."))name=name.substring(1);
        SharedPreferences prefs=ctx.getSharedPreferences(name,Context.MODE_PRIVATE);
        String registry=prefs.getString("archive_registry",null),active=prefs.getString("active_archive",null);
        try{
            MessageDb db=new MessageDb(ctx,key);
            try{
                SQLiteDatabase sql=db.getWritableDatabase();
                long first=db.stage(sql,"Synthetic","2026-01-01 12:00","",null,"");
                db.stageAttachment(sql,first,"short-round.mp4","round");
                for(int i=0;i<100;i++)db.stage(sql,"Synthetic","2026-01-01 12:01","Round scroll marker "+i,null,"");
                db.publishStaged(sql);
            }finally{db.close();}
            MessageDb otherDb=new MessageDb(ctx,otherKey);
            try{
                SQLiteDatabase sql=otherDb.getWritableDatabase();
                otherDb.stage(sql,"Other","2026-01-02 12:00","FOREIGN_CHAT_MARKER",null,"");
                otherDb.publishStaged(sql);
            }finally{otherDb.close();}
            String entry=new JSONArray().put(new JSONObject().put("key",key).put("name","QA ring chat").put("tree","local:"+folder.getAbsolutePath()))
                .put(new JSONObject().put("key",otherKey).put("name","QA foreign chat").put("tree","")).toString();
            assertTrue(prefs.edit().putString("archive_registry",entry).putString("active_archive",key).commit());
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                UiObject2 chat=device.wait(Until.findObject(By.text("QA ring chat")),15000);assertNotNull(chat);chat.click();
                UiObject2 tile=device.wait(Until.findObject(By.descStartsWith("Видеосообщение ·")),15000);assertNotNull(tile);
                int initialWidth=tile.getVisibleBounds().width();
                scenario.onActivity(a->{try{
                    View list=(View)field(a,"list");
                    float density=a.getResources().getDisplayMetrics().density;
                    int width=Math.round(list.getWidth()/density),gutter=Math.round(list.getPaddingRight()/density);
                    java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod("bubbleInset");
                    method.setAccessible(true);
                    int expected=ChatControlSizing.inlineRound(width,gutter,(int)method.invoke(a));
                    assertEquals("Round must use actual available width",Math.round(expected*density),initialWidth);
                }catch(Exception e){throw new AssertionError(e);}});
                tile.click();
                awaitPlayer(scenario,false);
                scenario.onActivity(a1->{try{
                    View holder=(View)field(a1,"inlineHolder");
                    assertEquals("Playback must not enlarge the round",initialWidth,holder.getWidth());
                }catch(Exception e){throw new AssertionError(e);}});
                device.executeShellCommand("screencap -p /sdcard/Download/round-ring-inline.png");
                UiObject2 viewport=device.wait(Until.findObject(By.clazz("android.widget.ScrollView")),5000);assertNotNull(viewport);
                Rect bounds=viewport.getVisibleBounds();
                // Gesture on the empty side of the chat, outside the seek ring.
                int x=bounds.right-12;
                for(int i=0;i<4;i++){device.swipe(x,bounds.bottom-40,x,bounds.top+40,20);SystemClock.sleep(250);}
                awaitPlayer(scenario,true);
                device.executeShellCommand("screencap -p /sdcard/Download/round-ring-floating.png");
                scenario.onActivity(a->{try{
                    java.lang.reflect.Method method=MainActivity.class.getDeclaredMethod("showPage");method.setAccessible(true);method.invoke(a);
                }catch(Exception e){throw new AssertionError(e);}});
                // A reload may return the original source into view; either target
                // is valid but the player strip and exact attachment must survive.
                long deadline=SystemClock.uptimeMillis()+20000;AtomicBoolean retained=new AtomicBoolean();
                while(!retained.get()&&SystemClock.uptimeMillis()<deadline){
                    scenario.onActivity(a->{try{
                        View strip=(View)field(a,"playerStrip");
                        MessageDb.Attachment playing=(MessageDb.Attachment)field(a,"playingAttachment");
                        android.media.MediaPlayer p=(android.media.MediaPlayer)field(a,"player");
                        retained.set(Boolean.TRUE.equals(field(a,"roundDecoderPrepared"))&&strip.isShown()&&playing!=null&&"short-round.mp4".equals(playing.path)&&p!=null&&p.isPlaying());
                    }catch(IllegalStateException preparing){}catch(Exception e){throw new AssertionError(e);}});
                    if(!retained.get())SystemClock.sleep(150);
                }
                assertTrue("Same-chat rebuild must retain round and visible transport",retained.get());
                scenario.onActivity(a->{try{
                    android.widget.Button pause=(android.widget.Button)field(a,"playerPause");pause.performClick();
                    assertTrue(((View)field(a,"playerStrip")).isShown());
                }catch(Exception e){throw new AssertionError(e);}});
                awaitTransport(scenario,false);
                scenario.onActivity(a->{try{
                    ((android.widget.Button)field(a,"playerPause")).performClick();
                }catch(Exception e){throw new AssertionError(e);}});
                awaitTransport(scenario,true);
                // Deterministically hit the race: initiate a fresh floating decoder and
                // press pause in the same main-thread callback, before URI resolution
                // and onPrepared can run. The old implementation discarded this tap.
                scenario.onActivity(a->{try{
                    MessageDb.Attachment attachment=(MessageDb.Attachment)field(a,"playingAttachment");
                    java.lang.reflect.Method move=MainActivity.class.getDeclaredMethod("showFloatingRound",MessageDb.Attachment.class,int.class,boolean.class);
                    move.setAccessible(true);move.invoke(a,attachment,0,true);
                    assertNull("New decoder must not exist yet",field(a,"player"));
                    android.widget.Button pause=(android.widget.Button)field(a,"playerPause");
                    pause.performClick();
                    assertEquals("Pending pause must update the visible transport","▶",pause.getText().toString());
                }catch(Exception e){throw new AssertionError(e);}});
                awaitTransport(scenario,false);
                scenario.onActivity(a->{try{
                    ((android.widget.Button)field(a,"playerPause")).performClick();
                }catch(Exception e){throw new AssertionError(e);}});
                awaitTransport(scenario,true);
                // Actual navigation, not a synthetic change to private fields.
                device.pressBack();
                assertNotNull(device.wait(Until.findObject(By.text("Мои переписки")),15000));
                awaitPlayer(scenario,true);
                UiObject2 speed=device.wait(Until.findObject(By.desc("Скорость воспроизведения")),5000);
                assertNotNull(speed);speed.click();
                UiObject2 rate=device.wait(Until.findObject(By.desc("1.5×")),5000);
                assertNotNull(rate);rate.click();
                awaitTransport(scenario,true);
                scenario.onActivity(a1->{try{
                    assertEquals(1.5f,((android.media.MediaPlayer)field(a1,"player")).getPlaybackParams().getSpeed(),0.01f);
                }catch(Exception e){throw new AssertionError(e);}});
                scenario.onActivity(a->{try{
                    View panel=(View)field(a,"floatingPanel");
                    assertNotNull(panel);
                    int target=Math.round(148*a.getResources().getDisplayMetrics().density);
                    assertEquals("Home round must not shrink to a tiny thumbnail",target,panel.getWidth());
                }catch(Exception e){throw new AssertionError(e);}});
                device.executeShellCommand("screencap -p /sdcard/Download/round-home-transport.png");
                scenario.onActivity(a1->{try{
                    View floating=(View)field(a1,"floatingPanel"),host=(View)field(a1,"scrollHost");
                    Rect bubbleBounds=new Rect(),chatBounds=new Rect();
                    assertTrue(floating.getGlobalVisibleRect(bubbleBounds));
                    assertTrue(host.getGlobalVisibleRect(chatBounds));
                    assertFalse("Home round must not overlap any chat-list click targets",Rect.intersects(bubbleBounds,chatBounds));
                }catch(Exception e){throw new AssertionError(e);}});
                // The transport strip must navigate to the exact source, not just toggle.
                final android.media.MediaPlayer[] sameDecoder={null};
                final int[] pausedAt={0};
                final long[] sourceId={0};
                scenario.onActivity(a1->{try{
                    ((android.widget.Button)field(a1,"playerPause")).performClick();
                    sameDecoder[0]=(android.media.MediaPlayer)field(a1,"player");
                    pausedAt[0]=sameDecoder[0].getCurrentPosition();
                    sourceId[0]=((MessageDb.Attachment)field(a1,"playingAttachment")).messageId;
                    View labels=(View)field(a1,"playerText");
                    assertTrue("Source navigation must be accessible by tapping the player title",labels.performClick());
                }catch(Exception e){throw new AssertionError(e);}});
                assertNotNull(device.wait(Until.findObject(By.text("Медиа — по названию чата")),15000));
                long returnDeadline=SystemClock.uptimeMillis()+15000;AtomicBoolean returned=new AtomicBoolean();
                while(!returned.get()&&SystemClock.uptimeMillis()<returnDeadline){
                    scenario.onActivity(a1->{try{
                        if(field(a1,"floatingPanel")!=null||!(boolean)field(a1,"roundDecoderPrepared"))return;
                        assertSame("Returning a prepared round must not restart its decoder",sameDecoder[0],field(a1,"player"));
                        assertEquals(sourceId[0],field(a1,"lastAppliedJumpId"));
                        assertFalse("Paused round must remain paused",sameDecoder[0].isPlaying());
                        assertTrue("Paused position must survive the move",Math.abs(pausedAt[0]-sameDecoder[0].getCurrentPosition())<120);
                        returned.set(true);
                    }catch(Exception e){throw new AssertionError(e);}});
                    if(!returned.get())SystemClock.sleep(100);
                }
                assertTrue("Clicking the mini-player must return to the inline round",returned.get());
                scenario.onActivity(a1->{try{((android.widget.Button)field(a1,"playerPause")).performClick();}catch(Exception e){throw new AssertionError(e);}});
                awaitTransport(scenario,true);
                device.pressBack();
                assertNotNull(device.wait(Until.findObject(By.text("Мои переписки")),15000));
                awaitPlayer(scenario,true);
                UiObject2 other=device.wait(Until.findObject(By.text("QA foreign chat")),5000);
                assertNotNull(other);other.click();
                assertNotNull(device.wait(Until.findObject(By.text("FOREIGN_CHAT_MARKER")),15000));
                awaitPlayer(scenario,true);
                scenario.onActivity(a1->{try{
                    assertSame("Opening another chat must not replace the round decoder",sameDecoder[0],field(a1,"player"));
                    assertEquals(key,field(a1,"roundPlaybackArchive"));
                    assertEquals(otherKey,field(a1,"activeKey"));
                }catch(Exception e){throw new AssertionError(e);}});
                // Background while viewing another archive. Only the original
                // archive contains the MP4; resolving against the visible chat fails.
                scenario.onActivity(a1->{try{
                    ((android.widget.Button)field(a1,"playerPause")).performClick();
                    pausedAt[0]=((android.media.MediaPlayer)field(a1,"player")).getCurrentPosition();
                }catch(Exception e){throw new AssertionError(e);}});
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED);
                scenario.onActivity(a1->{try{
                    assertNull(field(a1,"player"));assertNull(field(a1,"floatingPanel"));
                    assertEquals(key,field(a1,"suspendedRoundArchive"));
                    assertNotNull("Foreign-chat backgrounding must retain the origin session",field(a1,"suspendedRound"));
                }catch(Exception e){throw new AssertionError(e);}});
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
                awaitTransport(scenario,false);
                scenario.onActivity(a1->{try{
                    sameDecoder[0]=(android.media.MediaPlayer)field(a1,"player");
                    assertEquals(otherKey,field(a1,"activeKey"));assertEquals(key,field(a1,"roundPlaybackArchive"));
                    assertTrue("Restore must retain paused time",Math.abs(pausedAt[0]-sameDecoder[0].getCurrentPosition())<250);
                    ((android.widget.Button)field(a1,"playerPause")).performClick();
                }catch(Exception e){throw new AssertionError(e);}});
                awaitPlayer(scenario,true);
                UiObject2 floating=device.wait(Until.findObject(By.descStartsWith("Плавающее видеосообщение")),5000);
                assertNotNull(floating);floating.click();
                assertNotNull(device.wait(Until.findObject(By.text("Медиа — по названию чата")),15000));
                awaitPlayer(scenario,false);
                scenario.onActivity(a1->{try{
                    assertSame("Floating round tap must return without recreating decoder",sameDecoder[0],field(a1,"player"));
                    assertEquals(key,field(a1,"activeKey"));
                    assertEquals(sourceId[0],field(a1,"lastAppliedJumpId"));
                    assertEquals(1.5f,sameDecoder[0].getPlaybackParams().getSpeed(),0.01f);
                }catch(Exception e){throw new AssertionError(e);}});
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED);
                scenario.onActivity(a1->{try{
                    assertNull("No overlay outside the Activity",field(a1,"floatingPanel"));
                    assertNull("No decoder outside the Activity",field(a1,"player"));
                }catch(Exception e){throw new AssertionError(e);}});
                scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
                awaitTransport(scenario,true);
            }
        }finally{
            SharedPreferences.Editor edit=prefs.edit();
            if(registry==null)edit.remove("archive_registry");else edit.putString("archive_registry",registry);
            if(active==null)edit.remove("active_archive");else edit.putString("active_archive",active);
            edit.remove("read_offset_"+key).remove("read_id_"+key).remove("read_top_"+key);edit.commit();
            edit.remove("read_offset_"+otherKey).remove("read_id_"+otherKey).remove("read_top_"+otherKey).commit();
            ctx.deleteDatabase("telegram_"+key+".db");ctx.deleteDatabase("telegram_"+otherKey+".db");clip.delete();folder.delete();
        }
    }
}
