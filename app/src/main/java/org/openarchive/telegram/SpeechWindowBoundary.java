package org.openarchive.telegram;

/** Find a quiet boundary in the last two seconds of a full PCM window.
 * Never remove samples; fall back to the original boundary if no pause qualifies. */
final class SpeechWindowBoundary {
    static int choose(float[] pcm,int rate){
        if(rate<8000||rate>96000||pcm.length!=rate*20)
            throw new IllegalArgumentException("Expected full twenty-second PCM window");
        int block=rate/100; // 10 ms
        int span=20*block; // 200 ms
        int earliest=pcm.length-2*rate;
        double best=Double.POSITIVE_INFINITY;
        int cut=pcm.length;
        // Every candidate must contain 200 ms of low-level audio.
        for(int start=earliest;start+span<=pcm.length;start+=block){
            double square=0;float peak=0;
            for(int i=start;i<start+span;i++){
                float value=pcm[i];
                square+=(double)value*value;
                peak=Math.max(peak,Math.abs(value));
            }
            double mean=square/span;
            if(peak<=.02f&&mean<=.000025&&mean<=best){
                best=mean;
                cut=start+span/2;
            }
        }
        return cut;
    }
    private SpeechWindowBoundary(){}
}
