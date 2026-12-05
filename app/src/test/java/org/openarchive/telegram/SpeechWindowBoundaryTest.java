package org.openarchive.telegram;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;
public final class SpeechWindowBoundaryTest {
    @Test public void cutInQuietPauseAndNotInSpeech(){
        for(int rate:new int[]{8000,16000,22050,44100,48000,96000}){
            float[] pcm=new float[rate*20];Arrays.fill(pcm,.15f);
            int start=rate*18+rate/2,end=start+rate/2;
            Arrays.fill(pcm,start,end,0f);
            int cut=SpeechWindowBoundary.choose(pcm,rate);
            assertTrue(cut>=start+rate/20&&cut<=end-rate/20);
        }
    }
    @Test public void continuousSpeechAndShortPauseKeepFixedBoundary(){
        float[] pcm=new float[320000];Arrays.fill(pcm,.12f);
        assertEquals(pcm.length,SpeechWindowBoundary.choose(pcm,16000));
        Arrays.fill(pcm,310000,311000,0f);
        assertEquals(pcm.length,SpeechWindowBoundary.choose(pcm,16000));
    }
    @Test public void silenceAndLowNoiseRemainBounded(){
        float[] pcm=new float[320000];
        assertTrue(SpeechWindowBoundary.choose(pcm,16000)>=288000);
        Arrays.fill(pcm,.003f);
        assertTrue(SpeechWindowBoundary.choose(pcm,16000)<pcm.length);
    }
}
