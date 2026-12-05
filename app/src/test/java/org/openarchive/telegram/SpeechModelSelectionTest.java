package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class SpeechModelSelectionTest {
    @Test public void runtimeAndAutomaticSelectionShareExactMemoryPolicy(){
        long tiny=SpeechModelFiles.minimumMemoryBytes(SpeechModelFiles.TINY);
        long base=SpeechModelFiles.minimumMemoryBytes(SpeechModelFiles.BASE);
        long giga=SpeechModelFiles.minimumMemoryBytes(SpeechModelFiles.GIGA);
        assertEquals(500L*SpeechModelFiles.MIB,tiny);
        assertEquals(750L*SpeechModelFiles.MIB,base);
        assertEquals(1100L*SpeechModelFiles.MIB,giga);
        assertTrue(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.TINY,tiny,false));
        assertFalse(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.TINY,tiny-1,false));
        assertTrue(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.BASE,base,false));
        assertFalse(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.BASE,base-1,false));
        assertTrue(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.GIGA,giga,false));
        assertFalse(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.GIGA,giga-1,false));
        assertFalse(SpeechModelFiles.hasEnoughMemory(SpeechModelFiles.TINY,2L*giga,true));
    }
    @Test public void installedModelMustFitCurrentMemoryBeforeItIsSelected(){
        long mb=1024L*1024L;
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",true,true,true,800L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",true,true,true,600L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",false,true,false,600L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"en",true,true,true,800L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"en",true,true,true,600L*mb));
    }
    @Test public void freshDefaultFitsMemoryAndLanguage(){
        long mb=1024L*1024L;
        assertSame(SpeechModelFiles.GIGA,SpeechModelFiles.initialSelection(null,"ru",false,false,false,1200L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",false,false,false,800L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",false,false,false,600L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"en",false,false,false,1200L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"en",false,false,false,600L*mb));
    }
    @Test public void memoryThresholdsAreInclusiveAndDoNotOverselect(){
        long mb=1024L*1024L;
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",true,true,true,500L*mb));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",true,true,true,749L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",true,true,true,750L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",true,true,true,1099L*mb));
        assertSame(SpeechModelFiles.GIGA,SpeechModelFiles.initialSelection(null,"ru",true,true,true,1100L*mb));
    }
    @Test public void explicitChoiceRemainsExplicitEvenWhenMemoryIsLow(){
        long mb=1024L*1024L;
        assertSame(SpeechModelFiles.GIGA,SpeechModelFiles.initialSelection("gigaam","en",true,true,true,300L*mb));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection("base","ru",true,true,true,300L*mb));
    }
    @Test public void existingChoiceAlwaysWins(){
        for(String lang:new String[]{"ru","auto"})
            for(String key:new String[]{"tiny","base","gigaam"})
                assertSame(SpeechModelFiles.byKey(key),SpeechModelFiles.initialSelection(key,lang,true,true,true,false));
    }
    @Test public void newRussianUsersPreferGigaOnlyWhenMemoryAllows(){
        assertSame(SpeechModelFiles.GIGA,SpeechModelFiles.initialSelection(null,"ru",false,false,false,true));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",false,false,false,false));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"auto",false,false,false,true));
    }
    @Test public void existingDownloadsAvoidUnnecessaryNetwork(){
        assertSame(SpeechModelFiles.GIGA,SpeechModelFiles.initialSelection(null,"ru",true,true,true,true));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"ru",false,true,true,true));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"ru",false,false,true,true));
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"auto",true,true,false,true));
    }
}
