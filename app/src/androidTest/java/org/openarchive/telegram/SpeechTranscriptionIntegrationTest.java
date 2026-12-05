package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class SpeechTranscriptionIntegrationTest {
    static final String RUSSIAN_REFERENCE="Привет. Это проверка голосового сообщения. Один, два, три.";
    static final String ENGLISH_REFERENCE="Hello. This is a voice message test. One, two, three.";
    static void requireQuality(String label,String reference,String hypothesis){
        SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(reference,hypothesis);
        assertTrue(label+" exceeds WER 35% or CER 25%: "+score.report(),score.wer()<=.35&&score.cer()<=.25);
    }
    static void report(String model,String fixture,File file,String reference,String hypothesis,long elapsed)throws IOException{
        android.media.MediaMetadataRetriever metadata=new android.media.MediaMetadataRetriever();
        long duration;
        try{
            metadata.setDataSource(file.getAbsolutePath());
            duration=Long.parseLong(metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
        }finally{metadata.release();}
        assertTrue("Fixture duration must be positive",duration>0);
        SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(reference,hypothesis);
        android.util.Log.i("SpeechBenchmark",model+" fixture="+fixture+" elapsed_ms="+elapsed+" audio_ms="+duration+
            " rtf="+String.format(Locale.ROOT,"%.4f",(double)elapsed/duration)+" "+score.report());
    }
    @Test public void qualityMetricNormalizationAndInsertions(){
        SpeechBenchmarkMetrics.Score perfect=SpeechBenchmarkMetrics.score("Ёж, привет!","[00:00] еж привет.");
        assertEquals(0,perfect.wordErrors);assertEquals(0,perfect.charErrors);
        SpeechBenchmarkMetrics.Score deletion=SpeechBenchmarkMetrics.score("one two three","one three");
        assertEquals(1,deletion.wordErrors);assertEquals(3,deletion.charErrors);
        SpeechBenchmarkMetrics.Score insertion=SpeechBenchmarkMetrics.score("one","one two three");
        assertEquals(2,insertion.wordErrors);assertTrue(insertion.wer()>1);
        assertEquals(1.0,SpeechBenchmarkMetrics.score("test","").wer(),0);
    }
    @Test public void baseRecognizesExplicitEnglish()throws Exception{recognizeEnglish("en");}
    @Test public void baseRecognizesSyntheticEnglish()throws Exception{recognizeEnglish("auto");}
    private void recognizeEnglish(String language)throws Exception{
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),SpeechModelFiles.BASE,cancel,ignored->{});
        File file=fixture("english.ogg");
        try{
            long start=android.os.SystemClock.elapsedRealtime();
            String result=(String)Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",
                Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class)
                .invoke(null,target,Uri.fromFile(file),"base",language,cancel,(Consumer<String>)ignored->{});
            assertNotNull(result);
            report("base","english.ogg",file,ENGLISH_REFERENCE,result,android.os.SystemClock.elapsedRealtime()-start);
            assertFalse("English recognition returned empty text",SpeechBenchmarkMetrics.normalized(result).isEmpty());
            requireQuality("Base English "+language,ENGLISH_REFERENCE,result);
        }finally{file.delete();}
    }
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private File fixture(String name)throws Exception{
        File out=File.createTempFile("speech-fixture-",name,target.getCacheDir());
        try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("qa-speech/"+name);
            OutputStream stream=new FileOutputStream(out)){
            byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)stream.write(buf,0,n);
        }return out;
    }
    @Test public void actualOggMp3Mp4DecodeAndNoAudioRejection()throws Exception{
        for(String name:new String[]{"voice.ogg","song.mp3","round.mp4"}){
            File media=fixture(name);
            try{
                long[] samples={0};double[] peak={0};
                AudioTranscriptDecoder.decode(target,Uri.fromFile(media),new AtomicBoolean(),(pcm,rate,start)->{
                    assertTrue(rate>=8000&&rate<=96000);assertTrue(pcm.length<=rate*AudioTranscriptDecoder.WINDOW_SECONDS);
                    samples[0]+=pcm.length;for(float v:pcm)peak[0]=Math.max(peak[0],Math.abs(v));
                });
                assertTrue(name+" must decode real sound",samples[0]>8000&&peak[0]>0.01);
            }finally{media.delete();}
        }
        File silent=fixture("no-audio.mp4");
        try{
            try{AudioTranscriptDecoder.decode(target,Uri.fromFile(silent),new AtomicBoolean(),(p,r,t)->fail("No audio"));fail("Expected missing audio");}
            catch(IOException expected){assertTrue(expected.getMessage().contains("нет звуковой дорожки"));}
        }finally{silent.delete();}
    }
    @Test public void tinyRecognizesSyntheticRussian()throws Exception{
        recognizeRussian(SpeechModelFiles.TINY,"voice.ogg");
    }
    @Test public void baseRecognizesSyntheticRussian()throws Exception{
        recognizeRussian(SpeechModelFiles.BASE,"voice.ogg");
    }
    private void recognizeRussian(SpeechModelFiles.Spec spec,String name)throws Exception{
        Class<?> runtime=Class.forName("org.openarchive.telegram.LocalSpeechRuntime");
        java.lang.reflect.Method recognize=runtime.getMethod("recognize",Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class);
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
        File file=fixture(name);
        try{
            long started=android.os.SystemClock.elapsedRealtime();
            java.util.List<String> progress=new java.util.ArrayList<>();
            String text;
            try{
                text=(String)recognize.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)progress::add);
            }catch(java.lang.reflect.InvocationTargetException failure){
                android.util.Log.i("SpeechBenchmark",spec.key+" failure after progress="+progress);
                if(failure.getCause() instanceof Exception)throw (Exception)failure.getCause();
                throw failure;
            }
            long retries=progress.stream().filter(s->s.startsWith("Повторы в ответе")).count();
            assertTrue("At most one recovery attempt",retries<=1);
            assertFalse("Loop output must never be accepted",SpeechQualityPolicy.repeatedLoop(text));
            android.util.Log.i("SpeechBenchmark",spec.key+" recovery_attempts="+retries);
            long elapsed=android.os.SystemClock.elapsedRealtime()-started;
            assertNotNull(text);report(spec.key,name,file,RUSSIAN_REFERENCE,text,elapsed);
            String lower=text.toLowerCase(Locale.ROOT);
            int hits=0;for(String expected:new String[]{"привет","провер","голос","сообщен","один","два","три"})if(lower.contains(expected))hits++;
            android.util.Log.i("SpeechBenchmark",spec.key+" elapsed_ms="+elapsed+" expected_terms="+hits+"/7");
            assertTrue("Real model must recognize at least two expected Russian terms; "+spec.key+" -> "+text,hits>=2);
            requireQuality(spec.key+" Russian",RUSSIAN_REFERENCE,text);
        }finally{file.delete();}
    }

}
