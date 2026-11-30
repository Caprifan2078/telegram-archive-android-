package org.openarchive.telegram;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

/** Common inclusive calendar axis for user-defined stages. No inferred dates. */
final class StageCalendarAxis {
    final LocalDate first,last;
    final long days;
    static final class Span {
        final long before,inside,after;
        Span(long before,long inside,long after){this.before=before;this.inside=inside;this.after=after;}
    }
    private StageCalendarAxis(LocalDate first,LocalDate last){
        this.first=first;this.last=last;
        days=first==null?0:ChronoUnit.DAYS.between(first,last)+1;
    }
    private static LocalDate date(String raw){
        try{return LocalDate.parse(raw);}catch(RuntimeException invalid){return null;}
    }
    static StageCalendarAxis of(Collection<ConversationPeriods.Stats> stats){
        LocalDate first=null,last=null;
        for(ConversationPeriods.Stats s:stats){
            LocalDate a=date(s.firstDate),b=date(s.lastDate);
            if(s.dated<=0||a==null||b==null||b.isBefore(a))continue;
            if(first==null||a.isBefore(first))first=a;
            if(last==null||b.isAfter(last))last=b;
        }
        return new StageCalendarAxis(first,last);
    }
    Span span(ConversationPeriods.Stats stats){
        if(days==0||stats==null||stats.dated<=0)return null;
        LocalDate a=date(stats.firstDate),b=date(stats.lastDate);
        if(a==null||b==null||b.isBefore(a)||a.isBefore(first)||b.isAfter(last))return null;
        return new Span(ChronoUnit.DAYS.between(first,a),ChronoUnit.DAYS.between(a,b)+1,ChronoUnit.DAYS.between(b,last));
    }
}
