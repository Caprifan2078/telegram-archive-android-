package org.openarchive.telegram;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/** One token per operation, never shared across archive jobs. */
final class ImportCancellation {
    private final AtomicBoolean cancelled=new AtomicBoolean();
    void cancel(){cancelled.set(true);}
    boolean cancelled(){return cancelled.get();}
    void check(){if(cancelled())throw new CancellationException("Импорт отменён");}
    static void rethrowIfCancelled(Throwable error){
        // A decoder may wrap an unchecked cancellation in an IOException.
        Throwable next=error;
        for(int i=0;next!=null&&i<32;i++,next=next.getCause())
            if(next instanceof CancellationException)throw (CancellationException)next;
    }
}
