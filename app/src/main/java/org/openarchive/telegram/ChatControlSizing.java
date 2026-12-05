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
    static int floatingRound(int width,boolean docked){
        return Math.max(1,Math.min(docked?DOCK:240,width-(docked?24:92)));
    }
    static int ringTolerance(int radiusDp){return Math.max(0,Math.min(24,radiusDp-24));}
}
