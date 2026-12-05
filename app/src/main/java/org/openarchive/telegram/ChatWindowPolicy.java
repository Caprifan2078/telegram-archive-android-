package org.openarchive.telegram;

/** Pure arithmetic policy for the optional bounded on-screen chat window. No database writes. */
final class ChatWindowPolicy {
    static int cap(int mode){return mode==2?120:mode==1?200:Integer.MAX_VALUE;}
    static int trim(int mode,int visible,int pageSize){
        if(visible<0||pageSize<=0)throw new IllegalArgumentException("invalid window");
        long overflow=(long)visible-cap(mode);
        return overflow<=0?0:(int)Math.min(pageSize,overflow);
    }
    /** Start loading before the viewport reaches the final visible page. */
    static boolean shouldAppend(int offset,int loaded,int total,int scrollY,int viewport,int contentHeight,int direction){
        if(offset<0||loaded<=0||total<=0||viewport<=0||contentHeight<=0||direction<=0)return false;
        if((long)offset+loaded>=total)return false;
        long remaining=(long)contentHeight-scrollY-viewport;
        return remaining<=Math.max(1L,viewport*3L/2);
    }
    /** A distant seek or a trimmed window may have earlier rows. */
    static boolean shouldPrepend(int offset,int scrollY,int viewport,int direction){
        return offset>0&&viewport>0&&direction<0&&scrollY<=viewport/2;
    }
    static int prependCount(int offset,int pageSize){
        if(offset<0||pageSize<=0)throw new IllegalArgumentException("invalid window");
        return Math.min(offset,pageSize);
    }
    /** Never evict a row that is still on screen, even if the cap is exceeded. */
    static int safeTrim(int desired,int completelyAboveViewport){
        return Math.max(0,Math.min(desired,completelyAboveViewport));
    }
    static int scrubPosition(float fraction,int count){
        if(count<=1||Float.isNaN(fraction))return 0;
        return Math.round(Math.max(0f,Math.min(1f,fraction))*(count-1));
    }
    static int afterEvictionOffset(int previousOffset,int trimmed){
        if(previousOffset<0||trimmed<0||previousOffset>Integer.MAX_VALUE-trimmed)
            throw new IllegalArgumentException("invalid offset");
        return previousOffset+trimmed;
    }
}
