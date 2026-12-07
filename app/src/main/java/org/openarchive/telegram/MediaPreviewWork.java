package org.openarchive.telegram;

import java.util.concurrent.BlockingQueue;

/** Only previews may be discarded here. Playback, export and other media work
 * remain in the shared queue. Running decodes still obey their generation guard. */
final class MediaPreviewWork implements Runnable {
    final int generation;
    private final Runnable action;
    MediaPreviewWork(int generation,Runnable action){this.generation=generation;this.action=action;}
    @Override public void run(){action.run();}
    static int discardObsolete(BlockingQueue<Runnable> queue,int generation){
        int removed=0;
        for(Runnable item:queue)
            if(item instanceof MediaPreviewWork&&((MediaPreviewWork)item).generation!=generation&&queue.remove(item))removed++;
        return removed;
    }
    /** UI-owned binding lifetime, safely observed by a queued worker. */
    static final class Lease {
        private volatile boolean active=true;
        boolean active(){return active;}
        void cancel(){active=false;}
    }
    /** Length-prefixed identity prevents collisions between paths, sources and decoder variants. */
    static String cacheKey(String archive,String source,String path,String kind,int maxEdge){
        return keyPart(archive)+keyPart(source)+keyPart(path)+keyPart(kind)+maxEdge;
    }
    private static String keyPart(String value){
        return value==null?"-1:":value.length()+":"+value;
    }
    /** BitmapFactory rounds non-power-of-two samples down. Make that explicit
     * and reject corrupt dimensions instead of attempting an unrestricted decode. */
    static int sampleSize(int width,int height,int maxEdge){
        if(width<=0||height<=0||maxEdge<=0)return 0;
        int ratio=Math.max(width,height)/maxEdge;
        return Integer.highestOneBit(Math.max(1,ratio));
    }
}
