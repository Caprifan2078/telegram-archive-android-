package org.openarchive.telegram;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;

/** Streaming rhythm of the imported sequence, not read receipts or confirmed replies.
 * Fixed one-minute bins, independent of message count. Directional data only for two senders.
 */
final class ConversationRhythm {
    static final long SESSION_GAP=21600, MAX_SWITCH=86400;
    static final class Intervals {
        final long count,within5,within30,within60,medianMinute,p90Minute;
        Intervals(Histogram h){
            count=h.count;within5=h.within5;within30=h.within30;within60=h.within60;
            medianMinute=h.quantile(50);p90Minute=h.quantile(90);
        }
    }
    private static final class Histogram {
        final long[] bins=new long[1441];
        long count,within5,within30,within60;
        void add(long seconds){
            bins[(int)(seconds/60)]++;count++;
            if(seconds<=300)within5++;
            if(seconds<=1800)within30++;
            if(seconds<=3600)within60++;
        }
        long quantile(int pct){
            if(count==0)return -1;
            long target=(count/100)*pct+((count%100)*pct+99)/100;
            long seen=0;
            for(int i=0;i<bins.length;i++){seen+=bins[i];if(seen>=target)return i;}
            throw new IllegalStateException("Histogram count mismatch");
        }
    }
    static final class Snapshot {
        final Intervals all;
        final Map<String,Intervals> bySender;
        final long sessions,pairedSessions,sessionSpanSeconds,invalidClock,backwards,longestGapSeconds,unknownSender;
        final Map<String,Long> starts;
        Snapshot(Builder b){
            all=new Intervals(b.all);
            Map<String,Intervals> directional=new LinkedHashMap<>();
            Map<String,Long> initiations=new LinkedHashMap<>();
            if(!b.many&&b.people.size()==2)for(Map.Entry<String,Person> entry:b.people.entrySet()){
                directional.put(entry.getKey(),new Intervals(entry.getValue().intervals));
                initiations.put(entry.getKey(),entry.getValue().starts);
            }
            bySender=Collections.unmodifiableMap(directional);starts=Collections.unmodifiableMap(initiations);
            sessions=b.sessions;pairedSessions=b.pairedSessions+(b.sessionPaired?1:0);
            sessionSpanSeconds=b.sessionSpanSeconds;
            invalidClock=b.invalidClock;backwards=b.backwards;longestGapSeconds=b.longestGapSeconds;unknownSender=b.unknownSender;
        }
    }
    private static final class Person {
        final Histogram intervals=new Histogram();
        long starts;
    }
    static final class Builder {
        private final Histogram all=new Histogram();
        private final Map<String,Person> people=new LinkedHashMap<>();
        private boolean many,sessionPaired;
        private String previousSender,sessionStarter;
        private LocalDateTime previous;
        private long sessions,pairedSessions,sessionSpanSeconds,invalidClock,backwards,longestGapSeconds,unknownSender;
        void message(String sender,LocalDateTime clock){
            if("системное сообщение".equals(sender))return;
            if(sender==null||"неизвестный отправитель".equals(sender)){unknownSender++;boundary();return;}
            if(!many&&!people.containsKey(sender)){
                if(people.size()==2){many=true;people.clear();}
                else people.put(sender,new Person());
            }
            if(clock==null){invalidClock++;boundary();return;}
            long gap=previous==null?-1:Duration.between(previous,clock).getSeconds();
            if(previous!=null&&gap<0){backwards++;boundary();gap=-1;}
            if(previous!=null){
                longestGapSeconds=Math.max(longestGapSeconds,gap);
                if(gap<=MAX_SWITCH&&!sender.equals(previousSender)){
                    all.add(gap);
                    if(!many)people.get(sender).intervals.add(gap);
                }
            }
            if(previous==null||gap>=SESSION_GAP){
                boundary();sessions++;sessionStarter=sender;
                if(!many)people.get(sender).starts++;
            }else{
                sessionSpanSeconds+=gap;
                if(!sender.equals(sessionStarter))sessionPaired=true;
            }
            previous=clock;previousSender=sender;
        }
        private void boundary(){
            if(sessionPaired)pairedSessions++;
            sessionPaired=false;sessionStarter=null;previous=null;previousSender=null;
        }
        Snapshot snapshot(){return new Snapshot(this);}
    }
    private ConversationRhythm(){}
}
