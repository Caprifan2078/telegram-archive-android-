package org.openarchive.telegram;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public final class TranscriptDisplayTest {
    @Test public void hidesOnlySingleZeroStamp() {
        assertEquals("Привет!", TranscriptDisplay.inline("[00:00] Привет!", false));
    }
    @Test public void keepsMultiSegment() {
        String s = "[00:00] Начало\n\n[00:21] Продолжение";
        assertEquals(s, TranscriptDisplay.inline(s, false));
    }
    @Test public void keepsNonzeroFirstStamp() {
        String s = "[00:08] Позже";
        assertEquals(s, TranscriptDisplay.inline(s, false));
    }
    @Test public void keepsCorrectedText() {
        String s = "[00:00] Исправлено";
        assertEquals(s, TranscriptDisplay.inline(s, true));
    }
    @Test public void keepsBlankBody() {
        assertEquals("[00:00]  ", TranscriptDisplay.inline("[00:00]  ", false));
    }
    @Test public void keepsPlainText() {
        assertEquals("Без метки", TranscriptDisplay.inline("Без метки", false));
        assertEquals("", TranscriptDisplay.inline(null, false));
    }
    @Test public void keepsLaterLongTimestamp() {
        String s = "[00:00] A [123:45] B";
        assertEquals(s, TranscriptDisplay.inline(s, false));
    }
    @Test public void preservesExactBodyWhitespace() {
        assertEquals(" текст\n  строка ", TranscriptDisplay.inline("[00:00]  текст\n  строка ", false));
    }
}
