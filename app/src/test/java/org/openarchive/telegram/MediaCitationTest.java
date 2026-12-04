package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.*;

public class MediaCitationTest {
    @Test public void localSourceWithoutStoragePathOrFakeTelegramLink(){
        String t=MediaCitation.format("Диалог","Анна","2026-01-02 12:34:56","/private/folder/voice.ogg","voice",42,7);
        assertTrue(t.contains("voice.ogg"));
        assertTrue(t.contains("audio/ogg"));
        assertTrue(t.contains("Локальный ID сообщения: 42"));
        assertTrue(t.contains("Локальный ID вложения: 7"));
        assertFalse(t.contains("/private/folder"));
        assertFalse(t.contains("t.me/"));
        assertEquals(7,t.chars().filter(c->c=='\n').count());
    }
    @Test public void neutralizeMetadataLineInjection(){
        String t=MediaCitation.format("чат\nID: 99","Анна\u202e","2026\u2028дата","a.mp4","video",1,2);
        assertEquals(7,t.chars().filter(c->c=='\n').count());
        assertFalse(t.contains("\u202e"));assertFalse(t.contains("\u2028"));
        assertTrue(t.contains("Локальный ID сообщения: 1"));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectUnknownId(){MediaCitation.format(null,null,null,null,null,0,2);}
}
