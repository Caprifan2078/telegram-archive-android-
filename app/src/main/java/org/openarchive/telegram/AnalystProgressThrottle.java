package org.openarchive.telegram;

/** A per-operation monotonic progress budget, not a limit on data processing. */
final class AnalystProgressThrottle {
    static final long INTERVAL_MS=250;
    private long last;
    private boolean emitted;
    boolean allow(long now){
        if(!emitted||now<last||now-last>=INTERVAL_MS){
            last=now;emitted=true;return true;
        }
        return false;
    }
}
