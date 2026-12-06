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
        return recognizeWithBoundaryMode(context,uri,modelKey,language,cancel,progress,true);
    }
    // Internal comparison hook; normal application calls always use adaptive boundaries.
    static String recognizeWithBoundaryMode(Context context,Uri uri,String modelKey,String language,AtomicBoolean cancel,Consumer<String> progress,boolean adaptive)throws Exception{
        return recognizeWithEnhancement(context,uri,modelKey,language,cancel,progress,adaptive,false);
    }
    // Diagnostic hook only. Production recognition remains bit-for-bit on the prior input path.
    static String recognizeWithEnhancement(Context context,Uri uri,String modelKey,String language,AtomicBoolean cancel,Consumer<String> progress,boolean adaptive,boolean enhance)throws Exception{
        SpeechModelFiles.Spec spec=SpeechModelFiles.byKey(modelKey);
        File dir=SpeechModelFiles.verifyForRecognition(context.getNoBackupFilesDir(),spec,cancel);
        SpeechModelFiles.cancelled(cancel);
        try{
            return recognizeAttempt(context,uri,spec,dir,language,cancel,progress,SpeechQualityPolicy.TAIL_FRAMES,adaptive,enhance);
        }catch(DecoderLoop first){
            // Retry the same selected Whisper model with a different end-of-audio
            // padding, only for a detected repetition failure. Never store partial
            // output, switch models silently, or retry cancellation/IO errors.
            SpeechModelFiles.cancelled(cancel);
            if(SpeechModelFiles.isGigaAm(spec))throw first;
            progress.accept("Повторы в ответе модели. Повторяю распознавание с другим окончанием звука…");
            try{
                return recognizeAttempt(context,uri,spec,dir,language,cancel,progress,SpeechQualityPolicy.RETRY_TAIL_FRAMES,adaptive,enhance);
            }catch(DecoderLoop second){
                second.addSuppressed(first);throw second;
            }
        }
    }
    private static final class DecoderLoop extends IOException {
        DecoderLoop(String stamp){super("Распознавание зациклилось на "+stamp+
            ". Попробуй другую модель или язык; ненадёжный текст не сохранён.");}
    }
    private static String recognizeAttempt(Context context,Uri uri,SpeechModelFiles.Spec spec,File dir,
            String language,AtomicBoolean cancel,Consumer<String> progress,int tailFrames,boolean adaptive,boolean enhance)throws Exception{
        SpeechModelFiles.cancelled(cancel);
        OfflineModelConfig model=new OfflineModelConfig();
        if(SpeechModelFiles.isGigaAm(spec)){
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
            whisper.setLanguage(SpeechLanguagePolicy.whisperLanguage(language));whisper.setTask("transcribe");
            whisper.setTailPaddings(tailFrames);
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
        features.setFeatureDim(SpeechModelFiles.isGigaAm(spec)?64:80);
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
                    stream.acceptWaveform(enhance?SpeechNoiseReduction.apply(samples,rate,cancel):samples,rate);
                    recognizer.decode(stream);
                    SpeechModelFiles.cancelled(cancel);
                    String result=recognizer.getResult(stream).getText().trim();
                    if(SpeechQualityPolicy.repeatedLoop(result))
                        throw new DecoderLoop(stamp);
                    if(SpeechQualityPolicy.hasLexicalContent(result)){
                        if(text.length()+result.length()+20>32000)throw new IOException("Слишком длинная расшифровка; раздели запись");
                        if(text.length()>0)text.append("\n\n");
                        text.append("[").append(stamp).append("] ").append(result);
                    }
                }finally{stream.release();}
            },adaptive);
            SpeechModelFiles.cancelled(cancel);
            return text.toString();
        }finally{recognizer.release();}
    }
    private LocalSpeechRuntime(){}
}
