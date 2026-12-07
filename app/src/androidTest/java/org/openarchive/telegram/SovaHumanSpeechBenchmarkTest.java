package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import java.io.*;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import static org.junit.Assert.*;

/** Fixed public test split; never log raw speech or hypotheses. */
public final class SovaHumanSpeechBenchmarkTest {
    private static final String DIR="qa-human-speech/";
    private static final int COUNT=12;
    private static final String HOLDOUT_DIR="qa-human-holdout/";
    private static final String STRESS_DIR="qa-human-opus-noise/";
    private static final int HOLDOUT_COUNT=36;
    private static final int HOLDOUT_SEED=257;
    private static final String REVISION="2ee9531804d719cb34f44072355f57f28c22b39e";
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final android.content.res.AssetManager assets=InstrumentationRegistry.getInstrumentation().getContext().getAssets();

    @Test public void tinyHumanRussian()throws Exception{benchmark(SpeechModelFiles.TINY);}
    @Test public void baseHumanRussian()throws Exception{benchmark(SpeechModelFiles.BASE);}
    @Test public void gigaAmHumanRussian()throws Exception{benchmark(SpeechModelFiles.GIGA);}

    /** A conservative pilot gate on pinned human speech, not a universal accuracy certificate. */
    @Test public void gigaAmHumanRussianQualityGate()throws Exception{benchmark(SpeechModelFiles.GIGA,true);}

    @Test public void gigaAmV4HumanRussian()throws Exception{benchmark(SpeechModelFiles.GIGA4);}

    @Test public void gigaAmV3HoldoutRussian()throws Exception{benchmark(SpeechModelFiles.GIGA,false,HOLDOUT_DIR,HOLDOUT_COUNT,HOLDOUT_SEED);}
    @Test public void gigaAmV4HoldoutRussian()throws Exception{benchmark(SpeechModelFiles.GIGA4,false,HOLDOUT_DIR,HOLDOUT_COUNT,HOLDOUT_SEED);}

    @Test public void gigaAmV3NoisyOpus()throws Exception{benchmark(SpeechModelFiles.GIGA,false,STRESS_DIR,COUNT,231);}
    @Test public void gigaAmV4NoisyOpus()throws Exception{benchmark(SpeechModelFiles.GIGA4,false,STRESS_DIR,COUNT,231);}

    @Test public void gigaAmV3CleanEnhanced()throws Exception{benchmark(SpeechModelFiles.GIGA,false,DIR,COUNT,231,true);}
    @Test public void gigaAmV3NoisyOpusEnhanced()throws Exception{benchmark(SpeechModelFiles.GIGA,false,STRESS_DIR,COUNT,231,true);}

    @Test public void gigaAmV3RecoveredRussian()throws Exception{
        exerciseInterruptedBundle(SpeechModelFiles.GIGA);
        benchmark(SpeechModelFiles.GIGA,true);
    }
    @Test public void gigaAmV4RecoveredRussian()throws Exception{
        exerciseInterruptedBundle(SpeechModelFiles.GIGA4);
        benchmark(SpeechModelFiles.GIGA4);
    }

    /** Simulate the exact directory states left by interrupted promotion, on real pinned weights. */
    private void exerciseInterruptedBundle(SpeechModelFiles.Spec spec)throws Exception{
        AtomicBoolean cancel=new AtomicBoolean();
        File root=target.getNoBackupFilesDir();
        File installed=SpeechModelFiles.install(root,spec,cancel,ignored->{});
        assertEquals(SpeechModelFiles.directory(root,spec),installed);
        SpeechModelFiles.verify(root,spec,cancel);
        String prefix=spec==SpeechModelFiles.GIGA4?"gigaam-v4-":"gigaam-";
        for(String phase:new String[]{"stage","old"}){
            File displaced=new File(installed.getParentFile(),prefix+phase+"-qa272-"+java.util.UUID.randomUUID());
            assertFalse(displaced.exists());
            assertTrue("Simulate interrupted promotion",installed.renameTo(displaced));
            try{
                assertFalse(installed.exists());
                java.util.List<String> progress=new java.util.ArrayList<>();
                assertEquals(installed,SpeechModelFiles.install(root,spec,cancel,progress::add));
                assertEquals("Recovery must take the local path, not download",
                    java.util.Collections.singletonList("Проверенная модель восстановлена из прерванной установки."),progress);
                assertFalse("The recovered directory must be moved into place",displaced.exists());
                SpeechModelFiles.verify(root,spec,cancel);
                android.util.Log.i("SovaSpeechQA","model="+spec.key+" recovered="+phase+" verified=true");
            }finally{
                if(!installed.exists()&&displaced.exists())
                    assertTrue("Restore test model after failure",displaced.renameTo(installed));
            }
        }
    }

    private JSONArray manifest(String dir,int count,int seed)throws Exception{
        try(InputStream in=assets.open(dir+"manifest.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IOException("Oversized benchmark manifest");out.write(buf,0,n);}
            JSONObject m=new JSONObject(out.toString("UTF-8"));
            assertEquals("bond005/sova_rudevices",m.getString("dataset"));
            assertEquals(REVISION,m.getString("revision"));
            assertEquals("test",m.getString("split"));
            assertEquals(seed,m.getInt("seed"));
            if(STRESS_DIR.equals(dir)){
                assertEquals(258,m.getInt("stress_seed"));
                assertEquals(10,m.getInt("snr_db"));
                assertEquals("16k",m.getString("bitrate"));
            }
            assertEquals(count,m.getJSONArray("samples").length());
            return m.getJSONArray("samples");
        }
    }

    private void benchmark(SpeechModelFiles.Spec spec)throws Exception{benchmark(spec,false);}

    private void benchmark(SpeechModelFiles.Spec spec,boolean enforcePilotGate)throws Exception{
        benchmark(spec,enforcePilotGate,DIR,COUNT,231);
    }

    private void benchmark(SpeechModelFiles.Spec spec,boolean enforcePilotGate,String dir,int count,int seed)throws Exception{
        benchmark(spec,enforcePilotGate,dir,count,seed,false);
    }

    private void benchmark(SpeechModelFiles.Spec spec,boolean enforcePilotGate,String dir,int count,int seed,boolean enhance)throws Exception{
        JSONArray entries=manifest(dir,count,seed);
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
        Class<?> runtime=Class.forName("org.openarchive.telegram.LocalSpeechRuntime");
        java.lang.reflect.Method method=enhance?runtime.getDeclaredMethod("recognizeWithEnhancement",
            Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class,boolean.class,boolean.class):
            runtime.getMethod("recognize",Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class);
        if(enhance)method.setAccessible(true);
        long installedBytes=0;
        for(String name:spec.names)installedBytes+=new File(SpeechModelFiles.directory(target.getNoBackupFilesDir(),spec),name).length();
        android.util.Log.i("SovaSpeechQA","model="+spec.key+" installed_bytes="+installedBytes);
        SpeechMemorySampler sampler=new SpeechMemorySampler(target);
        try{
        int words=0,errors=0,chars=0,charErrors=0,failures=0,passed=0,completed=0;
        long durationSamples=0,elapsed=0;
        HashSet<Integer> rows=new HashSet<>();
        HashSet<String> hashes=new HashSet<>();
        for(int i=0;i<entries.length();i++){
            JSONObject row=entries.getJSONObject(i);
            String extension=STRESS_DIR.equals(dir)?".ogg":".wav";
            String name=String.format(Locale.ROOT,"sample-%03d%s",i,extension);
            assertEquals(name,row.getString("name"));
            assertTrue("Duplicate corpus row",rows.add(row.getInt("row")));
            String hash=row.getString("sha256");
            assertTrue("Duplicate recording",hashes.add(hash));
            String reference=row.getString("reference");
            assertTrue("Missing reference",SpeechBenchmarkMetrics.normalized(reference).split(" ").length>=4);
            long samples=row.getLong("samples");
            assertTrue("Unexpected duration",samples>=16000&&samples<=160000);
            File file=File.createTempFile("human-speech-",extension,target.getCacheDir());
            try{
                try(InputStream in=assets.open(dir+name);OutputStream out=new FileOutputStream(file)){
                    byte[] buf=new byte[8192];int n;long size=0;
                    while((n=in.read(buf))!=-1){size+=n;if(size>400000)throw new IOException("Oversized audio");out.write(buf,0,n);}
                }
                assertEquals("Fixture checksum mismatch",hash,SpeechModelFiles.hash(file,cancel));
                String output="";
                long started=android.os.SystemClock.elapsedRealtime();
                boolean failed=false;
                try{
                    String decoded=(String)(enhance?
                        method.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)ignored->{},true,true):
                        method.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)ignored->{}));
                    if(decoded!=null)output=decoded;
                    if(SpeechBenchmarkMetrics.normalized(output).isEmpty()||SpeechQualityPolicy.repeatedLoop(output)){
                        output="";failed=true;
                    }
                }catch(java.lang.reflect.InvocationTargetException exception){
                    Throwable cause=exception.getCause();
                    if(cause instanceof InterruptedIOException||cause instanceof InterruptedException)throw (Exception)cause;
                    if(cause instanceof Error)throw new AssertionError("Native inference error: "+cause.getClass().getSimpleName());
                    failed=true;
                    android.util.Log.i("SovaSpeechQA","model="+spec.key+" sample="+i+" error_type="+(cause==null?"unknown":cause.getClass().getSimpleName()));
                }
                elapsed+=android.os.SystemClock.elapsedRealtime()-started;
                durationSamples+=samples;
                if(failed)failures++;else completed++;
                SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(reference,output);
                words+=score.words;errors+=score.wordErrors;chars+=score.chars;charErrors+=score.charErrors;
                if(!failed&&score.wer()<=.35&&score.cer()<=.25)passed++;
                android.util.Log.i("SovaSpeechQA","model="+spec.key+" sample="+i+" failed="+failed+" "+score.report());
            }finally{file.delete();}
        }
        assertEquals(count,completed+failures);
        double microWer=(double)errors/words;
        double microCer=(double)charErrors/chars;
        double rtf=elapsed*16.0/durationSamples;
        android.util.Log.i("SovaSpeechQA",String.format(Locale.ROOT,
            "summary model=%s attempted=%d completed=%d failed=%d quality_pass=%d micro_wer=%.4f (%d/%d) micro_cer=%.4f (%d/%d) rtf=%.4f",
            spec.key,count,completed,failures,passed,microWer,errors,words,microCer,charErrors,chars,rtf));
        assertTrue("All human speech inferences failed for "+spec.key,completed>0);
        if(enforcePilotGate){
            assertEquals("Every pinned human speech clip must complete",COUNT,completed);
            assertEquals("No decoder errors are accepted by the GigaAM pilot gate",0,failures);
            assertTrue("At least 10/12 clips must meet per-clip WER 35% and CER 25%; got "+passed,passed>=10);
            assertTrue("GigaAM aggregate human-speech WER must be <=20%; got "+microWer,microWer<=0.20);
            assertTrue("GigaAM aggregate human-speech CER must be <=8%; got "+microCer,microCer<=0.08);
            assertTrue("GigaAM must remain faster than 2x real time on the CI emulator; RTF="+rtf,rtf<=2.0);
        }
        }finally{
            sampler.close();
            android.util.Log.i("SovaSpeechQA","model="+spec.key+" "+sampler.report());
        }
    }
}
