package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class SpeechModelSelectionTest {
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
