package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class SpeechLanguagePolicyTest {
    @Test public void stablePreferenceAndNativeLanguage(){
        for(String lang:new String[]{"ru","en","auto"}){
            assertEquals(lang,SpeechLanguagePolicy.fromChoice(SpeechLanguagePolicy.choice(lang)));
            assertEquals(lang,SpeechLanguagePolicy.effective("base",lang));
            assertEquals(lang,SpeechLanguagePolicy.effective("tiny",lang));
            assertEquals("ru",SpeechLanguagePolicy.effective("gigaam",lang));
            assertEquals("RU",SpeechLanguagePolicy.shortLabel("gigaam",lang));
            assertEquals("ru",SpeechLanguagePolicy.effective("gigaam_v4",lang));
            assertEquals("RU",SpeechLanguagePolicy.shortLabel("gigaam_v4",lang));
            assertTrue(SpeechLanguagePolicy.russianOnly("gigaam_v4"));
            assertFalse(SpeechLanguagePolicy.russianOnly("base"));
        }
        assertEquals("en",SpeechLanguagePolicy.whisperLanguage("en"));
        assertEquals("ru",SpeechLanguagePolicy.whisperLanguage("ru"));
        assertEquals("",SpeechLanguagePolicy.whisperLanguage("auto"));
        assertEquals("EN",SpeechLanguagePolicy.shortLabel("base","en"));
        assertEquals("Язык: английский",SpeechLanguagePolicy.label("base","en"));
        assertEquals("ru",SpeechLanguagePolicy.normalize(null));
        assertEquals("ru",SpeechLanguagePolicy.normalize("unknown"));
    }
    @Test public void englishFreshSelectionNeverDefaultsToRussianOnlyModel(){
        assertSame(SpeechModelFiles.BASE,SpeechModelFiles.initialSelection(null,"en",true,false,false,true));
        assertSame(SpeechModelFiles.TINY,SpeechModelFiles.initialSelection(null,"en",true,false,true,true));
    }
}
