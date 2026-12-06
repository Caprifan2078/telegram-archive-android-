package org.openarchive.telegram;

import java.util.regex.Pattern;

/** Presentation only: preserve original transcripts and all manual corrections. */
final class TranscriptDisplay {
    private static final String ZERO = "[00:00] ";
    private static final Pattern STAMP = Pattern.compile("\\[\\d{2,}:\\d{2}\\]");

    static String inline(String original, boolean corrected) {
        if (original == null) return "";
        if (corrected || !original.startsWith(ZERO)) return original;
        String body = original.substring(ZERO.length());
        if (body.trim().isEmpty() || STAMP.matcher(body).find()) return original;
        return body;
    }

    private TranscriptDisplay() {}
}
