package org.openarchive.telegram;

import java.io.InterruptedIOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Cancellation is allowed while preparing a private temporary PDF, never
 * after the destination has been opened for writing. Thread-safe.
 */
final class PdfExportControl {
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private boolean committing;
    synchronized boolean cancel(){
        if(committing)return false;
        cancelled.set(true);return true;
    }
    synchronized boolean beginCommit(){
        if(cancelled.get()||committing)return false;
        committing=true;return true;
    }
    synchronized boolean canCancel(){return !committing&&!cancelled.get();}
    boolean isCancelled(){return cancelled.get();}
    AtomicBoolean mediaCancellation(){return cancelled;}
    void check()throws InterruptedIOException{
        if(cancelled.get())throw new InterruptedIOException("Экспорт PDF отменён");
    }
}
