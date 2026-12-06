package org.openarchive.telegram;

/** One inline request; transitions are confined to the main thread.
 * A late resolver callback cannot restart a bound or closed request.
 */
final class SpeechConnectionGate {
    enum Phase { RESOLVING, BINDING, AWAITING_START, CONNECTED, CLOSED }
    private Phase phase=Phase.RESOLVING;

    boolean beginBinding(){
        if(phase!=Phase.RESOLVING)return false;
        phase=Phase.BINDING;
        return true;
    }
    boolean connected(){
        if(phase!=Phase.BINDING)return false;
        phase=Phase.AWAITING_START;
        return true;
    }
    boolean accepted(){
        if(phase!=Phase.AWAITING_START)return false;
        phase=Phase.CONNECTED;
        return true;
    }
    boolean canReceive(){return phase==Phase.AWAITING_START||phase==Phase.CONNECTED;}
    boolean isConnected(){return phase==Phase.CONNECTED;}
    boolean expire(Phase expected){
        if(expected==Phase.CONNECTED||expected==Phase.CLOSED||phase!=expected)return false;
        close();
        return true;
    }
    void close(){phase=Phase.CLOSED;}
}
