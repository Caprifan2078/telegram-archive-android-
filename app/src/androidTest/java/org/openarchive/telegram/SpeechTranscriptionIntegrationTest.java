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
    @Test public void bothPinnedModelsRecognizeSyntheticRussian()throws Exception{
        Class<?> runtime=Class.forName("org.openarchive.telegram.LocalSpeechRuntime");
        java.lang.reflect.Method recognize=runtime.getMethod("recognize",Context.class,Uri.class,String.class,String.class,AtomicBoolean.class,Consumer.class);
        for(SpeechModelFiles.Spec spec:new SpeechModelFiles.Spec[]{SpeechModelFiles.TINY,SpeechModelFiles.BASE}){
            AtomicBoolean cancel=new AtomicBoolean();
            SpeechModelFiles.install(target.getNoBackupFilesDir(),spec,cancel,ignored->{});
            File file=fixture(spec==SpeechModelFiles.TINY?"voice.ogg":"round.mp4");
            try{
                String text=(String)recognize.invoke(null,target,Uri.fromFile(file),spec.key,"ru",cancel,(Consumer<String>)ignored->{});
                assertNotNull(text);String lower=text.toLowerCase(Locale.ROOT);
                int hits=0;for(String expected:new String[]{"привет","провер","голос","сообщен","один","два","три"})if(lower.contains(expected))hits++;
                assertTrue("Real model must recognize at least two expected Russian terms; "+spec.key+" -> "+text,hits>=2);
            }finally{file.delete();}
        }
    }
}
