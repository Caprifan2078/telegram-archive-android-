package org.openarchive.telegram;

/** Conservative per-drawing pixel budget, independent of bitmap cache residency. */
final class PdfPreviewBudget {
    static final int MIN_EDGE=128;
    private PdfPreviewBudget(){}
    static int edge(long totalBytes,long visualCount,int preferred){
        if(totalBytes<=0||visualCount<=0||preferred<=0)return preferred;
        long perImagePixels=totalBytes/4/visualCount;
        int fair=(int)Math.sqrt(perImagePixels);
        return Math.min(preferred,Math.max(MIN_EDGE,fair));
    }
}
