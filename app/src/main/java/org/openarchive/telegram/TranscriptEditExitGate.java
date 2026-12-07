package org.openarchive.telegram;

/** A back request during a manual transcript write must wait for the outcome.
 * Main thread only. Failed writes never silently discard the user's draft.
 */
final class TranscriptEditExitGate {
    enum Exit { ALLOW, WAIT, CONFIRM_DISCARD }
    private boolean writing, unsaved, exitRequested;
    void beginWrite(){
        if(writing)throw new IllegalStateException("Write already pending");
        writing=true;unsaved=true;exitRequested=false;
    }
    Exit requestExit(){
        if(writing){exitRequested=true;return Exit.WAIT;}
        return unsaved?Exit.CONFIRM_DISCARD:Exit.ALLOW;
    }
    boolean completed(boolean success){
        if(!writing)return false;
        writing=false;unsaved=!success;
        boolean close=success&&exitRequested;
        exitRequested=false;
        return close;
    }
    boolean unsaved(){return unsaved;}
}
