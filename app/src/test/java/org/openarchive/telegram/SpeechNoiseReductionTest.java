package org.openarchive.telegram;

import org.junit.Test;
import java.io.InterruptedIOException;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

public final class SpeechNoiseReductionTest {
    @Test public void silenceAndShortAudioRemainUnchanged() throws Exception {
        float[] silence = new float[16000], shortAudio = new float[100];
        assertSame(silence, SpeechNoiseReduction.apply(silence,16000,new AtomicBoolean()));
        assertSame(shortAudio, SpeechNoiseReduction.apply(shortAudio,16000,new AtomicBoolean()));
    }
    @Test public void preservesInputLengthAndFiniteRange() throws Exception {
        Random random = new Random(260);
        float[] source = new float[16003];
        for(int i=0;i<source.length;i++)source[i]=(float)(0.05*random.nextGaussian()+
            (i>4000?0.25*Math.sin(2*Math.PI*440*i/16000):0));
        float[] before=source.clone();
        float[] reduced=SpeechNoiseReduction.apply(source,16000,new AtomicBoolean());
        assertEquals(source.length,reduced.length);
        assertArrayEquals(before,source,0f);
        assertNotSame(source,reduced);
        for(float value:reduced)assertTrue(Float.isFinite(value)&&Math.abs(value)<=1f);
        assertArrayEquals(reduced,SpeechNoiseReduction.apply(source,16000,new AtomicBoolean()),0f);
        double noiseBefore=0,noiseAfter=0,speechBefore=0,speechAfter=0;
        for(int i=256;i<3500;i++){noiseBefore+=source[i]*source[i];noiseAfter+=reduced[i]*reduced[i];}
        for(int i=5000;i<15000;i++){
            double tone=Math.sin(2*Math.PI*440*i/16000);
            speechBefore+=source[i]*tone;speechAfter+=reduced[i]*tone;
        }
        assertTrue("Noise-only interval must lose energy",noiseAfter<noiseBefore);
        assertTrue("Dominant tone must survive",speechAfter>speechBefore*0.75);
    }
    @Test(expected=InterruptedIOException.class) public void cancellationWinsEvenForShortInput()throws Exception{
        SpeechNoiseReduction.apply(new float[1],16000,new AtomicBoolean(true));
    }
    @Test public void supportsOpusDecoderRate()throws Exception{
        float[] source=new float[48001];
        Random random=new Random(8);
        for(int i=0;i<source.length;i++)source[i]=(float)(0.1*random.nextGaussian());
        float[] result=SpeechNoiseReduction.apply(source,48000,new AtomicBoolean());
        assertEquals(source.length,result.length);
        for(float value:result)assertTrue(Float.isFinite(value));
    }
}
