package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

/** Public human speech through the actual inline control and private native service. */
public final class InlineNativeSpeechE2eTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final android.content.res.AssetManager assets=InstrumentationRegistry.getInstrumentation().getContext().getAssets();

    private TextView control(InlineTranscriptView v){
        return (TextView)((ViewGroup)v.getChildAt(0)).getChildAt(0);
    }
    private void awaitExpanded(ActivityScenario<MainActivity> scenario,InlineTranscriptView v)throws Exception{
        long until=SystemClock.uptimeMillis()+120000;
        boolean[] expanded={false};
        while(!expanded[0]&&SystemClock.uptimeMillis()<until){
            scenario.onActivity(a->expanded[0]="Скрыть расшифровку".contentEquals(control(v).getContentDescription()));
            if(!expanded[0])SystemClock.sleep(100);
        }
        assertTrue("Inline recognition must display result",expanded[0]);
    }

    @Test public void actualRussianSpeechIsSavedAndReopenedWithoutSource()throws Exception{
        JSONObject manifest;
        try(InputStream in=assets.open("qa-human-speech/manifest.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){assertTrue(out.size()+n<=65536);out.write(buf,0,n);}
            manifest=new JSONObject(out.toString("UTF-8"));
        }
        assertEquals("bond005/sova_rudevices",manifest.getString("dataset"));
        assertEquals("2ee9531804d719cb34f44072355f57f28c22b39e",manifest.getString("revision"));
        assertEquals("test",manifest.getString("split"));
        assertEquals(231,manifest.getInt("seed"));
        JSONObject sample=manifest.getJSONArray("samples").getJSONObject(0);
        assertEquals("sample-000.wav",sample.getString("name"));
        String key=TranscriptStore.identity("qa278",UUID.randomUUID().toString());
        File dir=new File(target.getFilesDir(),"telegram_imports");
        assertTrue(dir.isDirectory()||dir.mkdirs());
        File audio=File.createTempFile("qa278-", ".wav",dir);
        AtomicBoolean cancel=new AtomicBoolean();
        try{
            try(InputStream in=assets.open("qa-human-speech/sample-000.wav");FileOutputStream out=new FileOutputStream(audio)){
                byte[] buf=new byte[8192];int n,total=0;
                while((n=in.read(buf))!=-1){total+=n;assertTrue(total<=400000);out.write(buf,0,n);}
            }
            assertEquals(sample.getString("sha256"),SpeechModelFiles.hash(audio,cancel));
            SpeechModelFiles.install(target.getNoBackupFilesDir(),SpeechModelFiles.GIGA,cancel,ignored->{});
            Uri uri=androidx.core.content.FileProvider.getUriForFile(target,target.getPackageName()+".files",audio);
            try(SpeechSettingsStore settings=new SpeechSettingsStore(target);
                ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                SpeechSettingsStore.Snapshot original=settings.read();
                try{
                    settings.setModel("gigaam");settings.setLanguage("ru");
                    AtomicInteger resolves=new AtomicInteger();
                    AtomicReference<InlineTranscriptView> view=new AtomicReference<>();
                    try(TranscriptStore store=new TranscriptStore(target)){assertNull(store.get(key));}
                    scenario.onActivity(a->{
                        InlineTranscriptView v=new InlineTranscriptView(a,key,(ok,fail)->{
                            resolves.incrementAndGet();ok.accept(uri);
                        },()->{},0xffffffff,0xffbbbbbb,0xff99ccff,true);
                        view.set(v);
                        ViewGroup root=a.findViewById(android.R.id.content);
                        root.addView(v,new ViewGroup.LayoutParams(-1,-2));
                        control(v).performClick();
                    });
                    awaitExpanded(scenario,view.get());
                    assertEquals(1,resolves.get());
                    String pid=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                        .executeShellCommand("pidof "+target.getPackageName()+":speech").trim();
                    assertTrue("Private speech process must exist",pid.matches("[0-9]+"));
                    assertNotEquals(Integer.toString(android.os.Process.myPid()),pid);
                    final String saved;
                    try(TranscriptStore store=new TranscriptStore(target)){
                        TranscriptStore.Entry entry=store.get(key);
                        assertNotNull("Native service must persist result",entry);
                        assertEquals("gigaam",entry.model);assertEquals("ru",entry.language);assertFalse(entry.corrected);
                        saved=entry.text;
                    }
                    SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(sample.getString("reference"),saved);
                    assertTrue("Pinned sample WER "+score.wer(),score.wer()<=0.35);
                    assertTrue("Pinned sample CER "+score.cer(),score.cer()<=0.25);
                    scenario.onActivity(a->{
                        InlineTranscriptView v=view.get();
                        TextView text=(TextView)((ViewGroup)v.getChildAt(1)).getChildAt(0);
                        assertEquals(TranscriptDisplay.inline(saved,false),text.getText().toString());
                        ((ViewGroup)v.getParent()).removeView(v);
                    });
                    assertTrue("Remove only synthetic source",audio.delete());
                    scenario.onActivity(a->{
                        InlineTranscriptView v=new InlineTranscriptView(a,key,(ok,fail)->{
                            resolves.incrementAndGet();fail.run();
                        },()->{},0xffffffff,0xffbbbbbb,0xff99ccff,true);
                        view.set(v);
                        ViewGroup root=a.findViewById(android.R.id.content);
                        root.addView(v,new ViewGroup.LayoutParams(-1,-2));
                        control(v).performClick();
                    });
                    awaitExpanded(scenario,view.get());
                    assertEquals("Cache reopen must not resolve source",1,resolves.get());
                    scenario.onActivity(a->{
                        InlineTranscriptView v=view.get();
                        TextView text=(TextView)((ViewGroup)v.getChildAt(1)).getChildAt(0);
                        assertEquals(TranscriptDisplay.inline(saved,false),text.getText().toString());
                        ((ViewGroup)v.getParent()).removeView(v);
                    });
                    android.util.Log.i("QA278InlineNative","PASS native inline, persisted text, source-free reopen; "+score.report());
                }finally{settings.setModel(original.model);settings.setLanguage(original.language);}
            }
        }finally{
            audio.delete();
            try(TranscriptStore store=new TranscriptStore(target)){
                store.getWritableDatabase().delete("transcripts","source_key=?",new String[]{key});
            }
        }
    }
}
