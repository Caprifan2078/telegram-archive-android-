package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public final class SpeechPreflightTest {
    @Test public void allModelsRespectExactMemoryBoundary(){
        for(SpeechModelFiles.Spec spec:new SpeechModelFiles.Spec[]{SpeechModelFiles.TINY,SpeechModelFiles.BASE,SpeechModelFiles.GIGA,SpeechModelFiles.GIGA4}){
            long threshold=SpeechModelFiles.minimumMemoryBytes(spec);
            assertNull(SpeechPreflight.rejection(spec,threshold,false,false));
            String low=SpeechPreflight.rejection(spec,threshold-1,false,false);
            assertNotNull(low);
            assertTrue(low.contains(Long.toString(threshold/SpeechModelFiles.MIB)));
            assertTrue(low.contains(spec.label));
            assertNotNull(SpeechPreflight.rejection(spec,Long.MAX_VALUE,true,false));
        }
    }

    @Test public void severeThermalStateAlwaysBlocksInference(){
        String heat=SpeechPreflight.rejection(SpeechModelFiles.TINY,Long.MAX_VALUE,false,true);
        assertNotNull(heat);
        assertTrue(heat.contains("перегрет"));
        assertEquals(heat,SpeechPreflight.rejection(SpeechModelFiles.GIGA4,0,true,true));
    }

    @Test public void lowMemoryRejectsOnlyRecognitionNotModelSelection(){
        long available=800L*SpeechModelFiles.MIB;
        assertNotNull(SpeechPreflight.rejection(SpeechModelFiles.GIGA4,available,false,false));
        assertNull(SpeechPreflight.rejection(SpeechModelFiles.BASE,available,false,false));
        assertSame(SpeechModelFiles.GIGA4,SpeechModelFiles.initialSelection("gigaam_v4","ru",true,true,true,available));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",true,true,true,available));
    }
}
