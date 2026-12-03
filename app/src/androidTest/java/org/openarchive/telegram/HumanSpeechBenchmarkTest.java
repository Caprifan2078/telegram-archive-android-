package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Human speech, fixed test split; the same source and encoding for every model. */
public final class HumanSpeechBenchmarkTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private InputStream asset(String name)throws IOException{
        return InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("qa-speech/fleurs/"+name);
    }
    private String reference(String name)throws IOException{
        try(InputStream in=asset(name+".txt");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8).trim();
        }
    }
    @Test public void tiny()throws Exception{evaluate(SpeechModelFiles.TINY,0.65);}
    @Test public void base()throws Exception{evaluate(SpeechModelFiles.BASE,0.50);}
    @Test public void gigaam()throws Exception{evaluate(SpeechModelFiles.GIGA,0.50);}
    private void evaluate(SpeechModelFiles.Spec spec,double maxWer)throws Exception{
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
        java.lang.reflect.Method recognize=Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",
            Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class);
        int[] errors={0,0},words={0,0},charErrors={0,0},chars={0,0};
        for(int i=0;i<4;i++){
            String stem="ru-"+i,ref=reference(stem);
            for(int encoding=0;encoding<2;encoding++){
                String name=stem+(encoding==0?".wav":".ogg");
                File file=File.createTempFile("human-",name,target.getCacheDir());
                try{
                    try(InputStream in=asset(name);OutputStream out=new FileOutputStream(file)){
                        byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    }
                    long start=android.os.SystemClock.elapsedRealtime();
                    String hypothesis=(String)recognize.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)ignored->{});
                    assertNotNull(hypothesis);
                    SpeechTranscriptionIntegrationTest.report(spec.key,name,file,ref,hypothesis,android.os.SystemClock.elapsedRealtime()-start);
                    SpeechBenchmarkMetrics.Score score=SpeechBenchmarkMetrics.score(ref,hypothesis);
                    errors[encoding]+=score.wordErrors;words[encoding]+=score.words;
                    charErrors[encoding]+=score.charErrors;chars[encoding]+=score.chars;
                }finally{file.delete();}
            }
        }
        for(int e=0;e<2;e++)android.util.Log.i("SpeechBenchmark",String.format(Locale.ROOT,
            "human aggregate model=%s codec=%s wer=%.4f (%d/%d) cer=%.4f (%d/%d)",spec.key,e==0?"wav":"opus",
            (double)errors[e]/words[e],errors[e],words[e],(double)charErrors[e]/chars[e],charErrors[e],chars[e]));
        assertTrue("WAV pilot WER exceeds "+maxWer+": "+(double)errors[0]/words[0],(double)errors[0]/words[0]<=maxWer);
        assertTrue("Opus pilot WER exceeds "+maxWer+": "+(double)errors[1]/words[1],(double)errors[1]/words[1]<=maxWer);
    }
}
