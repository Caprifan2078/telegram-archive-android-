package org.openarchive.telegram;

import java.util.Locale;
import java.util.regex.Pattern;

/** Dates are metadata, not content evidence. Include them only for time-related questions. */
final class AnalystPromptDates {
    private static final Pattern TIME=Pattern.compile("(?iu)(?:^|[^\\p{L}\\p{N}])(?:когда|дат[ауые]|день|дня|дней|числ[оае]|месяц\\p{L}*|год\\p{L}*|врем\\p{L}*|сначала|раньше|позже|хронолог\\p{L}*|when|date|year|month|day|time|before|after)(?:$|[^\\p{L}\\p{N}])");
    private static final Pattern DATE=Pattern.compile("^\\d{4}-\\d{2}-\\d{2}(?:[ T]\\d{2}:\\d{2}(?::\\d{2})?)?");
    static boolean requested(String question){
        return question!=null&&TIME.matcher(question.toLowerCase(Locale.ROOT)).find();
    }
    static String header(String date){
        if(date==null)return "";
        java.util.regex.Matcher m=DATE.matcher(date);
        if(!m.find())return "";
        String value=m.group();
        // Reject misleading partial parses such as 2026-01-011.
        if(m.end()<date.length()&&Character.isDigit(date.charAt(m.end())))return "";
        return value.replace('T',' ')+" | ";
    }
    private AnalystPromptDates(){}
}
