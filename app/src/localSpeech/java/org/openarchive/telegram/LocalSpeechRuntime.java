package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Optional native runtime, invoked only in the private :speech process. */
public final class LocalSpeechRuntime {
    public static String recognize(Context context,Uri uri,String modelKey,String language,AtomicBoolean cancel,Consumer<String> progress)throws Exception{
        SpeechModelFiles.Spec spec=SpeechModelFiles.byKey(modelKey);
        File dir=SpeechModelFiles.verify(context.getNoBackupFilesDir(),spec,cancel);
        SpeechModelFiles.cancelled(cancel);
        OfflineModelConfig model=new OfflineModelConfig();
        if(spec==SpeechModelFiles.GIGA){
            com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig transducer=new com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig();
            transducer.setEncoder(new File(dir,spec.names[0]).getAbsolutePath());
            transducer.setDecoder(new File(dir,spec.names[1]).getAbsolutePath());
            transducer.setJoiner(new File(dir,spec.names[2]).getAbsolutePath());
            model.setTransducer(transducer);model.setTokens(new File(dir,spec.names[3]).getAbsolutePath());
            model.setModelType("nemo_transducer");
        }else{
            OfflineWhisperModelConfig whisper=new OfflineWhisperModelConfig();
            whisper.setEncoder(new File(dir,spec.names[0]).getAbsolutePath());
            whisper.setDecoder(new File(dir,spec.names[1]).getAbsolutePath());
            whisper.setLanguage("ru".equals(language)?"ru":"");whisper.setTask("transcribe");
            whisper.setTailPaddings(SpeechQualityPolicy.TAIL_FRAMES);
            model.setWhisper(whisper);model.setTokens(new File(dir,spec.names[2]).getAbsolutePath());
            model.setModelType("whisper");
        }
        model.setProvider("cpu");model.setDebug(false);
        model.setNumThreads(Math.max(1,Math.min(3,Runtime.getRuntime().availableProcessors()/2)));
        OfflineRecognizerConfig config=new OfflineRecognizerConfig();
        // GigaAM v3 was trained with 64 mel bins; Whisper uses 80.
        // Set the feature geometry explicitly instead of inheriting Sherpa defaults.
        com.k2fsa.sherpa.onnx.FeatureConfig features=new com.k2fsa.sherpa.onnx.FeatureConfig();
        features.setSampleRate(16000);
        features.setFeatureDim(spec==SpeechModelFiles.GIGA?64:80);
        features.setDither(0f);
        config.setFeatConfig(features);
        config.setModelConfig(model);config.setDecodingMethod("greedy_search");
        StringBuilder text=new StringBuilder();
        OfflineRecognizer recognizer=new OfflineRecognizer(null,config);
        try{
            AudioTranscriptDecoder.decode(context,uri,cancel,(samples,rate,start)->{
                SpeechModelFiles.cancelled(cancel);
                long seconds=start/1000;
                String stamp=String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
                progress.accept("Распознаю звук с "+stamp+"…");
                OfflineStream stream=recognizer.createStream();
                try{
                    stream.acceptWaveform(samples,rate);
                    recognizer.decode(stream);
                    SpeechModelFiles.cancelled(cancel);
                    String result=recognizer.getResult(stream).getText().trim();
                    if(SpeechQualityPolicy.repeatedLoop(result))
                        throw new IOException("Распознавание зациклилось на "+stamp+". Попробуй другую модель или язык; ненадёжный текст не сохранён.");
                    if(!result.isEmpty()){
                        if(text.length()+result.length()+20>32000)throw new IOException("Слишком длинная расшифровка; раздели запись");
                        if(text.length()>0)text.append("\n\n");
                        text.append("[").append(stamp).append("] ").append(result);
                    }
                }finally{stream.release();}
            });
            SpeechModelFiles.cancelled(cancel);
            return text.toString();
        }finally{recognizer.release();}
    }
    private LocalSpeechRuntime(){}
}
