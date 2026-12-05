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
public class GigaAmSpeechIntegrationTest {
    @Test public void gigaAmRecognizesSameRussianFixture()throws Exception{
        Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();
        AtomicBoolean cancel=new AtomicBoolean();
        SpeechModelFiles.install(target.getNoBackupFilesDir(),SpeechModelFiles.GIGA,cancel,ignored->{});
        File file=File.createTempFile("gigaam-qa-",".ogg",target.getCacheDir());
        try{
            try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("qa-speech/voice.ogg");OutputStream out=new FileOutputStream(file)){
                byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            }
            long start=android.os.SystemClock.elapsedRealtime();
            String result=(String)Class.forName("org.openarchive.telegram.LocalSpeechRuntime").getMethod("recognize",
                Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class)
                .invoke(null,target,Uri.fromFile(file),"gigaam","ru",cancel,(Consumer<String>)ignored->{});
            assertNotNull(result);
            // Keep the exact QA182 audio and threshold for a before/after comparison.
            SpeechTranscriptionIntegrationTest.report("gigaam","voice.ogg",file,SpeechTranscriptionIntegrationTest.RUSSIAN_REFERENCE,result,android.os.SystemClock.elapsedRealtime()-start);
            String lower=result.toLowerCase(Locale.ROOT);
            int hits=0;for(String expected:new String[]{"привет","провер","голос","сообщен","один","два","три"})if(lower.contains(expected))hits++;
            android.util.Log.i("SpeechBenchmark","gigaam elapsed_ms="+(android.os.SystemClock.elapsedRealtime()-start)+" expected_terms="+hits+"/7");
            assertTrue("GigaAM must meet original recognition threshold: "+result,hits>=2);
            SpeechTranscriptionIntegrationTest.requireQuality("GigaAM Russian",SpeechTranscriptionIntegrationTest.RUSSIAN_REFERENCE,result);
        }finally{file.delete();}
    }
}
