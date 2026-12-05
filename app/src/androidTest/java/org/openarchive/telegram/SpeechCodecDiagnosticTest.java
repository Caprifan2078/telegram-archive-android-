package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import static org.junit.Assert.*;

/** Compare codecs on the same recorded utterance and models on a second reference.
 * A diagnostic matrix reports all cells, even when individual hypotheses are poor.
 * It does not replace the strict release quality tests.
 */
public final class SpeechCodecDiagnosticTest {
    private static final String SECOND="Завтра утром встречаемся возле станции метро. Возьми документы и позвони мне.";
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private File fixture(String name)throws IOException{
        File out=File.createTempFile("speech-codec-","-"+name,target.getCacheDir());
        try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("qa-speech/"+name);
            OutputStream stream=new FileOutputStream(out)){
            byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)stream.write(buf,0,n);
            return out;
        }catch(IOException failure){out.delete();throw failure;}
    }
    private static final String[] CODECS={"voice.ogg","voice16.wav","voice16.ogg","song.mp3","round.mp4"};
    @Test public void actualCodecGeometryAndSignal()throws Exception{
        for(String name:CODECS){
            File media=fixture(name);
            try{
                long[] samples={0},duration={0};double[] squares={0},peak={0};
                AudioTranscriptDecoder.decode(target,Uri.fromFile(media),new AtomicBoolean(),(pcm,rate,start)->{
                    assertTrue(rate>=8000&&rate<=96000);assertTrue(pcm.length<=rate*AudioTranscriptDecoder.WINDOW_SECONDS);
                    if(name.endsWith(".wav"))assertEquals(16000,rate);
                    samples[0]+=pcm.length;duration[0]+=pcm.length*1000L/rate;
                    for(float v:pcm){
                        assertTrue(Float.isFinite(v)&&Math.abs(v)<=1f);
                        squares[0]+=(double)v*v;peak[0]=Math.max(peak[0],Math.abs(v));
                    }
                    android.util.Log.i("SpeechBenchmark","codec="+name+" rate="+rate+" samples="+pcm.length+" start_ms="+start);
                });
                assertTrue("Unexpected duration "+name,duration[0]>=5300&&duration[0]<=6400);
                assertTrue("Missing waveform "+name,samples[0]>0&&peak[0]>.01);
                android.util.Log.i("SpeechBenchmark",String.format(Locale.ROOT,
                    "codec=%s duration_ms=%d peak=%.5f rms=%.5f",name,duration[0],peak[0],Math.sqrt(squares[0]/samples[0])));
            }finally{media.delete();}
        }
    }
    @Test public void whisperBaseCodecMatrix()throws Exception{matrix(SpeechModelFiles.BASE);}
    @Test public void whisperTinyCodecMatrix()throws Exception{matrix(SpeechModelFiles.TINY);}
    @Test public void gigaAmCodecMatrix()throws Exception{matrix(SpeechModelFiles.GIGA);}
    private void matrix(SpeechModelFiles.Spec spec)throws Exception{
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
        java.lang.reflect.Method method=Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",
            Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class);
        int completed=0,accurate=0;double sum=0;
        for(String name:new String[]{"voice.ogg","voice16.wav","voice16.ogg","song.mp3","other16.wav"}){
            File file=fixture(name);
            try{
                String reference=name.equals("other16.wav")?SECOND:SpeechTranscriptionIntegrationTest.RUSSIAN_REFERENCE;
                long start=android.os.SystemClock.elapsedRealtime();
                String output;
                try{
                    output=(String)method.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)ignored->{});
                }catch(java.lang.reflect.InvocationTargetException failure){
                    Throwable cause=failure.getCause();
                    android.util.Log.i("SpeechBenchmark","matrix model="+spec.key+" fixture="+name+" error="+cause);
                    continue;
                }
                assertNotNull(output);
                assertFalse("Decoder loop must not be returned",SpeechQualityPolicy.repeatedLoop(output));
                SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(reference,output);
                SpeechTranscriptionIntegrationTest.report(spec.key,name,file,reference,output,android.os.SystemClock.elapsedRealtime()-start);
                completed++;sum+=score.wer();if(score.wer()<=.35)accurate++;
                android.util.Log.i("SpeechBenchmark","matrix model="+spec.key+" fixture="+name+" hypothesis="+output.replace('\n',' '));
            }finally{file.delete();}
        }
        android.util.Log.i("SpeechBenchmark","matrix_summary model="+spec.key+" completed="+completed+"/5 wer_le_35="+accurate+"/5 mean_completed_wer="+(completed==0?"n/a":Double.toString(sum/completed)));
        // A matrix must not silently pass when every inference fails.
        assertTrue("No successful inference in matrix for "+spec.key,completed>0);
    }
}
