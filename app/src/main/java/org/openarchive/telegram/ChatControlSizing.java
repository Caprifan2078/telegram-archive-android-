package org.openarchive.telegram;

/** Physical dp sizing, independent of memory mode and pixel density. */
final class ChatControlSizing {
    static final int RAIL=48,GUTTER=52,THUMB=8,DRAG_THUMB=10;
    static final int DOCK=148,DOCK_RESERVE=164;
    private ChatControlSizing(){}
    static int inlineRound(int hostWidth,int gutter,int bubbleInset){
        // 3dp left padding, 4dp row margins, up to 36dp sender/avatar.
        // Leave an additional pixel-rounding allowance on either edge.
        return Math.max(1,Math.min(280,hostWidth-Math.max(3,gutter)-45-2*Math.max(0,bubbleInset)));
    }
    /** Bound inline visual media by the actual message row, not the display width.
     * Keep the avatar, rail and bubble padding outside the media rectangle. */
    static int visualMediaWidth(int host,int leftPadding,int rightPadding,int avatar,int rowMargins,int bubbleInsets,int cap){
        long available=(long)host-Math.max(0,leftPadding)-Math.max(0,rightPadding)
            -Math.max(0,avatar)-Math.max(0,rowMargins)-Math.max(0,bubbleInsets);
        return (int)Math.max(1,Math.min(Math.max(1,cap),available));
    }
    /** Preserve intrinsic proportions, including panorama and portrait photos. */
    static int[] fitVisualMedia(int sourceW,int sourceH,int maxW,int maxH){
        if(sourceW<=0||sourceH<=0||maxW<=0||maxH<=0)return new int[]{1,1};
        double scale=Math.min((double)maxW/sourceW,(double)maxH/sourceH);
        return new int[]{Math.max(1,Math.min(maxW,(int)Math.round(sourceW*scale))),
            Math.max(1,Math.min(maxH,(int)Math.round(sourceH*scale)))};
    }
    static int floatingRound(int width,boolean docked){
        return Math.max(1,Math.min(docked?DOCK:240,width-(docked?24:92)));
    }
    static int ringTolerance(int radiusDp){return Math.max(0,Math.min(24,radiusDp-24));}
}
