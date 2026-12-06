package org.openarchive.telegram;
import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import static org.junit.Assert.*;

/** Same native model, same audio, different window policy. No raw text in reports. */
public final class LongSpeechBoundaryBenchmarkTest {
    private static final String DIR="qa-human-long/";
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final android.content.res.AssetManager assets=InstrumentationRegistry.getInstrumentation().getContext().getAssets();
    @Test public void compareFixedAndAdaptiveGigaAm()throws Exception{benchmark(SpeechModelFiles.GIGA);}
    @Test public void compareFixedAndAdaptiveGigaAmV4()throws Exception{benchmark(SpeechModelFiles.GIGA4);}
    private void benchmark(SpeechModelFiles.Spec spec)throws Exception{
        JSONArray entries;
        try(InputStream in=assets.open(DIR+"manifest.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IOException("Oversized manifest");out.write(buf,0,n);}
            JSONObject manifest=new JSONObject(out.toString("UTF-8"));
            assertEquals("2ee9531804d719cb34f44072355f57f28c22b39e",manifest.getString("revision"));
            entries=manifest.getJSONArray("samples");
        }
        assertEquals(3,entries.length());
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
        java.lang.reflect.Method method=Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getDeclaredMethod("recognizeWithBoundaryMode",
            Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class,boolean.class);
        method.setAccessible(true);
        SpeechMemorySampler sampler=new SpeechMemorySampler(target);
        try{
        int[] errors=new int[2],words=new int[2],charErrors=new int[2],chars=new int[2],failures=new int[2];
        long[] elapsed=new long[2];long durationSamples=0;
        int changed=0;
        for(int i=0;i<entries.length();i++){
            JSONObject row=entries.getJSONObject(i);
            String name="long-"+i+".wav";
            assertEquals(name,row.getString("name"));
            long samples=row.getLong("samples");
            assertTrue(samples>40L*16000&&samples<90L*16000);
            durationSamples+=samples;
            File file=File.createTempFile("long-human-",".wav",target.getCacheDir());
            try{
                try(InputStream in=assets.open(DIR+name);OutputStream out=new FileOutputStream(file)){
                    byte[] buf=new byte[32768];int n;long size=0;
                    while((n=in.read(buf))!=-1){size+=n;if(size>3000000)throw new IOException("Oversized fixture");out.write(buf,0,n);}
                }
                assertEquals(row.getString("sha256"),SpeechModelFiles.hash(file,cancel));
                Uri uri=Uri.fromFile(file);
                List<Long> fixed=new ArrayList<>(),adaptive=new ArrayList<>();
                AudioTranscriptDecoder.decode(target,uri,cancel,(p,r,t)->fixed.add(t),false);
                AudioTranscriptDecoder.decode(target,uri,cancel,(p,r,t)->adaptive.add(t),true);
                assertTrue(fixed.size()>=3&&adaptive.size()>=3);
                if(!fixed.equals(adaptive))changed++;
                android.util.Log.i("LongSpeechQA","fixture="+i+" fixed_starts="+fixed+" adaptive_starts="+adaptive);
                for(int pass=0;pass<2;pass++){
                    // Alternate order to limit first-run warmup bias.
                    int mode=(pass+i)%2;
                    long start=android.os.SystemClock.elapsedRealtime();
                    String text="";
                    boolean failed=false;
                    try{
                        String result=(String)method.invoke(null,target,uri,spec.key,"ru",cancel,(Consumer<String>)ignored->{},mode==1);
                        if(result==null||SpeechBenchmarkMetrics.normalized(result).isEmpty()||SpeechQualityPolicy.repeatedLoop(result))failed=true;
                        else text=result;
                    }catch(java.lang.reflect.InvocationTargetException e){
                        Throwable cause=e.getCause();
                        if(cause instanceof InterruptedIOException||cause instanceof InterruptedException)throw (Exception)cause;
                        if(cause instanceof Error)throw new AssertionError("Native inference error: "+cause.getClass().getSimpleName());
                        failed=true;
                    }
                    elapsed[mode]+=android.os.SystemClock.elapsedRealtime()-start;
                    if(failed)failures[mode]++;
                    SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(row.getString("reference"),text);
                    errors[mode]+=score.wordErrors;words[mode]+=score.words;
                    charErrors[mode]+=score.charErrors;chars[mode]+=score.chars;
                    android.util.Log.i("LongSpeechQA","mode="+(mode==0?"fixed":"adaptive")+" sample="+i+" failed="+failed+" "+score.report());
                }
            }finally{file.delete();}
        }
        for(int m=0;m<2;m++)android.util.Log.i("LongSpeechQA",String.format(Locale.ROOT,
            "summary mode=%s attempted=3 failed=%d micro_wer=%.4f (%d/%d) micro_cer=%.4f (%d/%d) rtf=%.4f changed_fixtures=%d",
            m==0?"fixed":"adaptive",failures[m],(double)errors[m]/words[m],errors[m],words[m],(double)charErrors[m]/chars[m],charErrors[m],chars[m],elapsed[m]*16.0/durationSamples,changed));
        assertEquals("Fixed baseline must complete",0,failures[0]);
        assertEquals("Adaptive mode must complete",0,failures[1]);
        assertTrue("No fixture actually exercised changed boundaries",changed>0);
        // Diagnostic, not an accuracy certificate: the measured difference decides future tuning.
        }finally{
            sampler.close();
            android.util.Log.i("LongSpeechQA","model="+spec.key+" "+sampler.report());
        }
    }
}
