package org.openarchive.telegram;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/** Read the first audio track, not microphone audio. PCM is bounded to one window. */
final class AudioTranscriptDecoder {
    static final int WINDOW_SECONDS=20, MAX_SECONDS=15*60;
    interface Window {void accept(float[] mono,int rate,long startMs)throws Exception;}
    static final class PcmWindows {
        final int rate,channels,encoding,frameBytes;
        final Window consumer;
        final AtomicBoolean cancel;
        final boolean adaptive;
        final float[] samples;
        int used;
        long total;
        PcmWindows(int rate,int channels,int encoding,Window consumer,AtomicBoolean cancel){
            this(rate,channels,encoding,consumer,cancel,true);
        }
        PcmWindows(int rate,int channels,int encoding,Window consumer,AtomicBoolean cancel,boolean adaptive){
            if(rate<8000||rate>96000||channels<1||channels>8||
                (encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT))
                throw new IllegalArgumentException("Неподдерживаемый формат PCM");
            this.rate=rate;this.channels=channels;this.encoding=encoding;this.consumer=consumer;this.cancel=cancel;this.adaptive=adaptive;
            frameBytes=channels*(encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2);
            samples=new float[rate*WINDOW_SECONDS];
        }
        void append(ByteBuffer pcm)throws Exception{
            pcm.order(ByteOrder.LITTLE_ENDIAN);
            if(pcm.remaining()%frameBytes!=0)throw new IOException("Неполный PCM-кадр");
            while(pcm.hasRemaining()){
                if((total&4095)==0)SpeechModelFiles.cancelled(cancel);
                if(total>=rate*(long)MAX_SECONDS)throw new IOException("Запись длиннее 15 минут; раздели её на части");
                float sum=0;
                for(int c=0;c<channels;c++){
                    float v=encoding==AudioFormat.ENCODING_PCM_FLOAT?pcm.getFloat():pcm.getShort()/32768f;
                    if(!Float.isFinite(v))v=0;
                    sum+=Math.max(-1f,Math.min(1f,v));
                }
                samples[used++]=sum/channels;total++;
                if(used==samples.length)emit(adaptive?SpeechWindowBoundary.choose(samples,rate):samples.length);
            }
        }
        void flush()throws Exception{emit(used);}
        private void emit(int count)throws Exception{
            if(count==0)return;
            SpeechModelFiles.cancelled(cancel);
            // Do not feed digital silence to Whisper, which may invent words.
            boolean sound=false;for(int i=0;i<count;i++)if(Math.abs(samples[i])>0.0001f){sound=true;break;}
            if(sound)consumer.accept(count==samples.length?samples:Arrays.copyOf(samples,count),rate,(total-used)*1000/rate);
            int remaining=used-count;
            if(remaining>0)System.arraycopy(samples,count,samples,0,remaining);
            used=remaining;
        }
    }
    static void decode(Context context,Uri uri,AtomicBoolean cancel,Window consumer)throws Exception{
        decode(context,uri,cancel,consumer,true);
    }
    static void decode(Context context,Uri uri,AtomicBoolean cancel,Window consumer,boolean adaptive)throws Exception{
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec codec=null;
        try{
            extractor.setDataSource(context,uri,null);
            int track=-1;MediaFormat input=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null&&mime.startsWith("audio/")){track=i;input=f;break;}
            }
            if(track<0||input==null)throw new IOException("В файле нет звуковой дорожки");
            if(input.containsKey(MediaFormat.KEY_DURATION)&&input.getLong(MediaFormat.KEY_DURATION)>MAX_SECONDS*1000000L)
                throw new IOException("Запись длиннее 15 минут; раздели её на части");
            extractor.selectTrack(track);
            codec=MediaCodec.createDecoderByType(input.getString(MediaFormat.KEY_MIME));
            codec.configure(input,null,null,0);codec.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            PcmWindows windows=null;
            boolean inEnd=false,outEnd=false;long last=android.os.SystemClock.elapsedRealtime();
            while(!outEnd){
                SpeechModelFiles.cancelled(cancel);
                boolean moved=false;
                if(!inEnd){
                    int index=codec.dequeueInputBuffer(10000);
                    if(index>=0){
                        ByteBuffer b=codec.getInputBuffer(index);if(b==null)throw new IOException("Нет входного буфера");
                        b.clear();int n=extractor.readSampleData(b,0);
                        if(n<0){codec.queueInputBuffer(index,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inEnd=true;}
                        else{codec.queueInputBuffer(index,0,n,Math.max(0,extractor.getSampleTime()),0);extractor.advance();}
                        moved=true;
                    }
                }
                int index=codec.dequeueOutputBuffer(info,10000);
                if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat output=codec.getOutputFormat();
                    int rate=output.getInteger(MediaFormat.KEY_SAMPLE_RATE), channels=output.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    int encoding=output.containsKey(MediaFormat.KEY_PCM_ENCODING)?output.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                    if(windows!=null&&(windows.rate!=rate||windows.channels!=channels||windows.encoding!=encoding))
                        throw new IOException("Формат звука изменился в процессе декодирования");
                    if(windows==null)windows=new PcmWindows(rate,channels,encoding,consumer,cancel,adaptive);
                    moved=true;
                }else if(index>=0){
                    try{
                        if(info.size>0){
                            if(windows==null)throw new IOException("Не получен формат PCM");
                            ByteBuffer b=codec.getOutputBuffer(index);
                            if(b==null||info.offset<0||info.size<0||(long)info.offset+info.size>b.capacity())throw new IOException("Повреждённый буфер");
                            ByteBuffer view=b.duplicate();view.clear();view.position(info.offset);view.limit(info.offset+info.size);
                            windows.append(view.slice());
                        }
                        outEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                    }finally{codec.releaseOutputBuffer(index,false);}
                    moved=true;
                }
                if(moved)last=android.os.SystemClock.elapsedRealtime();
                else if(android.os.SystemClock.elapsedRealtime()-last>20000)throw new IOException("Декодер звука перестал отвечать");
            }
            if(windows==null||windows.total==0)throw new IOException("Не удалось прочитать звуковые сэмплы");
            windows.flush();
        }finally{
            if(codec!=null){try{codec.stop();}catch(RuntimeException ignored){}try{codec.release();}catch(RuntimeException ignored){}}
            extractor.release();
        }
    }
    private AudioTranscriptDecoder(){}
}
