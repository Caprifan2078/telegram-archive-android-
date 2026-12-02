package org.openarchive.telegram;

import java.text.Normalizer;
import java.util.Locale;

/** Literal archive matching, with Unicode/whitespace folding, never semantic guessing. */
final class AnalystLiteralSearch {
    private AnalystLiteralSearch() {}
    static String fold(String value) {
        if (value == null || value.isEmpty()) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replace('ё', 'е');
        StringBuilder out = new StringBuilder(normalized.length());
        boolean pendingSpace = false;
        for (int i = 0; i < normalized.length(); ) {
            int cp = normalized.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                pendingSpace = out.length() > 0;
            } else {
                if (pendingSpace) out.append(' ');
                pendingSpace = false;
                out.appendCodePoint(cp);
            }
        }
        return out.toString();
    }
    /** Count non-overlapping literal occurrences, not the number of messages. */
    static long count(String body, String foldedPhrase) {
        if (foldedPhrase == null || foldedPhrase.isEmpty()) return 0;
        String haystack = fold(body);
        long n = 0;
        for (int at = haystack.indexOf(foldedPhrase); at >= 0;
             at = haystack.indexOf(foldedPhrase, at + foldedPhrase.length())) n++;
        return n;
    }
    /** Map the first normalized match back to the original UTF-16 string for excerpts. */
    static int rawOffset(String body, String foldedPhrase) {
        if (body == null || foldedPhrase == null || foldedPhrase.isEmpty()) return -1;
        String normalized = fold(body);
        int target = normalized.indexOf(foldedPhrase);
        if (target < 0) return -1;
        if (normalized.length() == body.length()) {
            String simple = body.toLowerCase(Locale.ROOT).replace('ё', 'е');
            if (simple.equals(normalized)) return target;
        }
        // Binary search the prefix length. Used only for a few displayed excerpts.
        int low = 0, high = body.length();
        while (low < high) {
            int mid = low + (high - low) / 2;
            if (fold(body.substring(0, mid)).length() > target) high = mid;
            else low = mid + 1;
        }
        int offset = Math.max(0, low - 1);
        if (offset > 0 && Character.isLowSurrogate(body.charAt(offset))) offset--;
        return offset;
    }
}
