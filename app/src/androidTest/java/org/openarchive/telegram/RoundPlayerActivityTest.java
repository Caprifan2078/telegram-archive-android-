package org.openarchive.telegram;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.VideoView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.*;
import java.util.UUID;

/** Verifies that Telegram's circular MP4 launches in the app player, not just a raw codec. */
@RunWith(AndroidJUnit4.class)
public class RoundPlayerActivityTest {
    private static VideoView findVideo(View node){
        if(node instanceof VideoView)return (VideoView)node;
        if(node instanceof ViewGroup){
            ViewGroup group=(ViewGroup)node;
            for(int i=0;i<group.getChildCount();i++){
                VideoView v=findVideo(group.getChildAt(i));if(v!=null)return v;
            }
        }
        return null;
    }
    @Test public void roundVideoActivityOpensAndAllowsSeeking()throws Exception{
        Context testContext=InstrumentationRegistry.getInstrumentation().getContext();
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file=new File(target.getCacheDir(),"round-ui-test-"+UUID.randomUUID()+".mp4");
        try(InputStream in=testContext.getAssets().open("short-round.mp4");OutputStream out=new FileOutputStream(file)){
            byte[] buffer=new byte[16384];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
        Activity activity=null;
        try{
            Intent intent=new Intent(target,RoundPlayerActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setData(Uri.fromFile(file));
            activity=InstrumentationRegistry.getInstrumentation().startActivitySync(intent);
            assertTrue(activity instanceof RoundPlayerActivity);
            VideoView video=findVideo(activity.getWindow().getDecorView());
            assertNotNull("App's VideoView missing",video);
            int attempts=0;
            while(video.getDuration()<=0&&attempts++<40)SystemClock.sleep(100);
            assertTrue("MP4 not prepared in activity",video.getDuration()>1000);
            final VideoView player=video;
            final RoundPlayerActivity round=(RoundPlayerActivity)activity;
            // The synthetic H.264 clip has exactly one keyframe at t=0.
            // Pause first: elapsed playback time must not be mistaken for seeking.
            InstrumentationRegistry.getInstrumentation().runOnMainSync(player::pause);
            java.lang.reflect.Method seek=RoundPlayerActivity.class.getDeclaredMethod("seekVideoTo",int.class);
            seek.setAccessible(true);
            java.util.concurrent.atomic.AtomicReference<Throwable> failure=new java.util.concurrent.atomic.AtomicReference<>();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
                try{seek.invoke(round,900);}catch(Exception e){failure.set(e);}
            });
            if(failure.get()!=null)throw new AssertionError("Seek call failed",failure.get());
            int actual=player.getCurrentPosition();
            long deadline=SystemClock.uptimeMillis()+2500;
            while(actual<600 && SystemClock.uptimeMillis()<deadline){
                SystemClock.sleep(80);
                actual=player.getCurrentPosition();
            }
            assertFalse("Seek should not require restarting playback",player.isPlaying());
            assertTrue("Paused seek snapped to keyframe 0 instead of 900ms; current="+actual,
                actual>=600&&actual<=1200);
        }finally{
            if(activity!=null){Activity finalActivity=activity;
                InstrumentationRegistry.getInstrumentation().runOnMainSync(finalActivity::finish);}
            file.delete();
        }
    }
    @Test public void roundPlayerStopsUiPollingWhenPausedAndResumesWithoutAutoplay()throws Exception{
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File file=new File(target.getCacheDir(),"round-pause-"+UUID.randomUUID()+".mp4");
        try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("short-round.mp4");
            OutputStream out=new FileOutputStream(file)){
            byte[] buffer=new byte[16384];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
        Intent intent=new Intent(target,RoundPlayerActivity.class).setData(Uri.fromFile(file));
        try(androidx.test.core.app.ActivityScenario<RoundPlayerActivity> scenario=androidx.test.core.app.ActivityScenario.launch(intent)){
            java.lang.reflect.Field handler=RoundPlayerActivity.class.getDeclaredField("ui"),ticker=RoundPlayerActivity.class.getDeclaredField("update");
            handler.setAccessible(true);ticker.setAccessible(true);
            java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();
            long deadline=SystemClock.uptimeMillis()+15000;
            while(!ready.get()&&SystemClock.uptimeMillis()<deadline){
                scenario.onActivity(a->{VideoView v=findVideo(a.getWindow().getDecorView());ready.set(v!=null&&v.getDuration()>1000);});
                if(!ready.get())SystemClock.sleep(100);
            }
            assertTrue("Actual round video not ready",ready.get());
            scenario.onActivity(a->{try{
                assertTrue("Visible player needs position updates",((android.os.Handler)handler.get(a)).hasCallbacks((Runnable)ticker.get(a)));
            }catch(IllegalAccessException e){throw new AssertionError(e);}});
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED);
            scenario.onActivity(a->{try{
                assertFalse("Paused player must stop UI polling immediately",((android.os.Handler)handler.get(a)).hasCallbacks((Runnable)ticker.get(a)));
                assertFalse("Paused video must not continue playing",findVideo(a.getWindow().getDecorView()).isPlaying());
            }catch(IllegalAccessException e){throw new AssertionError(e);}});
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            scenario.onActivity(a->{try{
                assertTrue("Position updates must resume",((android.os.Handler)handler.get(a)).hasCallbacks((Runnable)ticker.get(a)));
                assertFalse("Returning must not start previously paused video",findVideo(a.getWindow().getDecorView()).isPlaying());
            }catch(IllegalAccessException e){throw new AssertionError(e);}});
        }finally{file.delete();}
    }

}
