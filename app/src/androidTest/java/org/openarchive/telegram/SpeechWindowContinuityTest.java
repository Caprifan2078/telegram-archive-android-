package org.openarchive.telegram;
import android.media.AudioFormat;
import org.junit.Test;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

public final class SpeechWindowContinuityTest {
    @Test public void quietCutRetainsEverySampleAcrossMultipleWindows()throws Exception{
        int rate=16000,length=rate*61+137;
        short[] original=new short[length];
        for(int i=0;i<length;i++)original[i]=(short)(3000+i%997);
        for(int start:new int[]{rate*18+rate/2,rate*37,rate*56})Arrays.fill(original,start,start+rate/2,(short)0);
        int[] consumed={0};List<Integer> counts=new ArrayList<>();
        AudioTranscriptDecoder.PcmWindows windows=new AudioTranscriptDecoder.PcmWindows(rate,1,AudioFormat.ENCODING_PCM_16BIT,(samples,hz,time)->{
            assertEquals(rate,hz);
            assertEquals(consumed[0]*1000L/rate,time);
            assertTrue(samples.length<=rate*20);
            for(float value:samples)assertEquals(original[consumed[0]++]/32768f,value,0f);
            counts.add(samples.length);
        },new AtomicBoolean());
        for(int offset=0;offset<length;){
            int count=Math.min(4093,length-offset);
            ByteBuffer bytes=ByteBuffer.allocate(count*2).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<count;i++)bytes.putShort(original[offset+i]);
            bytes.flip();windows.append(bytes);offset+=count;
        }
        windows.flush();
        assertEquals(length,consumed[0]);assertEquals(4,counts.size());
        assertTrue(counts.get(0)<rate*20);
        assertEquals(0,windows.used);
    }
    @Test public void silentWindowDoesNotShiftNextAudibleTimestamp()throws Exception{
        int rate=8000;List<Long> stamps=new ArrayList<>();
        AudioTranscriptDecoder.PcmWindows windows=new AudioTranscriptDecoder.PcmWindows(rate,1,AudioFormat.ENCODING_PCM_16BIT,(samples,hz,time)->stamps.add(time),new AtomicBoolean());
        // More than two full windows of exact digital silence.
        ByteBuffer silence=ByteBuffer.allocate(rate*42*2);
        windows.append(silence);
        ByteBuffer voice=ByteBuffer.allocate(rate*2).order(ByteOrder.LITTLE_ENDIAN);
        while(voice.hasRemaining())voice.putShort((short)3000);
        voice.flip();windows.append(voice);windows.flush();
        assertEquals(1,stamps.size());
        assertTrue(stamps.get(0)>=36000L&&stamps.get(0)<=42000L);
    }
}
