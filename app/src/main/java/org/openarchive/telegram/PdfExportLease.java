package org.openarchive.telegram;

import java.util.concurrent.atomic.AtomicReference;

/** One export per application process, independent of Activity recreation.
 * Holds only the cancellation/commit state, never an Activity or destination.
 */
final class PdfExportLease {
    private static final AtomicReference<PdfExportControl> ACTIVE=new AtomicReference<>();
    private PdfExportLease(){}
    static PdfExportControl current(){return ACTIVE.get();}
    static boolean acquire(PdfExportControl control){
        if(control==null)throw new IllegalArgumentException("Missing PDF export control");
        return ACTIVE.compareAndSet(null,control);
    }
    static boolean release(PdfExportControl control){
        return control!=null&&ACTIVE.compareAndSet(control,null);
    }
}
