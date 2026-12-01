package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class SpeechQualityPolicyTest {
    @Test public void actualTinyFailureIsRejected(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("и не это, это, это, это, это, это, это, это, это, это, это, это, это, это, это, это"));
    }
    @Test public void repeatedPhraseAndNormalSpeech(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("да нет ".repeat(6)));
        assertFalse(SpeechQualityPolicy.repeatedLoop("да, да, я согласен, завтра встретимся"));
        assertFalse(SpeechQualityPolicy.repeatedLoop("Привет! Это проверка голосового сообщения. Один, два, три."));
        assertFalse(SpeechQualityPolicy.repeatedLoop(""));
    }
    @Test public void boundedAndCaseInsensitive(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("ДА да Да да ДА да Да да"));
        assertTrue(SpeechQualityPolicy.repeatedLoop("а".repeat(32001)));
        assertFalse(SpeechQualityPolicy.repeatedLoop("раз два три четыре пять шесть семь восемь"));
    }
}
