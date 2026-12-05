package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class SpeechQualityPolicyTest {
    @Test public void punctuationOnlyIsNotSpeech(){
        for(String text:new String[]{null,"","  ","…?! — ♪","\n[ ]"})assertFalse(SpeechQualityPolicy.hasLexicalContent(text));
        for(String text:new String[]{"Да.","OK!","123","Ёж"})assertTrue(SpeechQualityPolicy.hasLexicalContent(text));
    }
    @Test public void actualTinyFailureIsRejected(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("и не это, это, это, это, это, это, это, это, это, это, это, это, это, это, это, это"));
    }
    @Test public void repeatedPhraseAndNormalSpeech(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("да нет ".repeat(6)));
        assertFalse(SpeechQualityPolicy.repeatedLoop("да, да, я согласен, завтра встретимся"));
        assertFalse(SpeechQualityPolicy.repeatedLoop("Привет! Это проверка голосового сообщения. Один, два, три."));
        assertFalse(SpeechQualityPolicy.repeatedLoop(""));
    }
    @Test public void longerRepeatedPhrasesAndNonRepeatingSpeech(){
        for(int period=5;period<=8;period++){
            StringBuilder phrase=new StringBuilder();
            for(int i=0;i<period;i++)phrase.append("слово").append(i).append(' ');
            for(int repeat=1;repeat<=10;repeat++)
                assertEquals("Period "+period+", repeats "+repeat,repeat>=6,SpeechQualityPolicy.repeatedLoop(phrase.toString().repeat(repeat)));
        }
        for(int i=0;i<1000;i++){
            StringBuilder text=new StringBuilder();
            for(int j=0;j<90;j++)text.append("слово").append(i).append('x').append(j).append(' ');
            assertFalse(SpeechQualityPolicy.repeatedLoop(text.toString()));
        }
    }
    @Test public void boundedAndCaseInsensitive(){
        assertTrue(SpeechQualityPolicy.repeatedLoop("ДА да Да да ДА да Да да"));
        assertTrue(SpeechQualityPolicy.repeatedLoop("а".repeat(32001)));
        assertFalse(SpeechQualityPolicy.repeatedLoop("раз два три четыре пять шесть семь восемь"));
    }
}
