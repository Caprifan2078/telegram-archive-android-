package org.openarchive.telegram;

/** The same MP4 can be referenced by distinct exported Telegram messages. */
final class RoundPlaybackTarget {
    private RoundPlaybackTarget(){}
    /** Release the inline decoder only when its whole tile has left the chat viewport. */
    static boolean isOutside(int tileTop,int tileBottom,int viewportTop,int viewportBottom){
        return tileBottom<=viewportTop||tileTop>=viewportBottom;
    }

    /**
     * Chat pagination can remove a playing tile without a final scroll event.
     * A detached playing source should float, not continue invisibly.
     */
    static boolean shouldAutoFloat(boolean attached,int top,int bottom,int viewportTop,int viewportBottom){
        return !attached||isOutside(top,bottom,viewportTop,viewportBottom);
    }

    /** Require two-thirds visibility to return from the bubble, avoiding edge flicker. */
    static boolean isMostlyVisible(int tileTop,int tileBottom,int viewportTop,int viewportBottom){
        long height=(long)tileBottom-tileTop, viewport=(long)viewportBottom-viewportTop;
        if(height<=0||viewport<=0)return false;
        long overlap=Math.max(0L,(long)Math.min(tileBottom,viewportBottom)-Math.max(tileTop,viewportTop));
        // Landscape, split screen and an expanded header can make the viewport
        // smaller than the tile. Use the maximum physically visible height.
        return overlap*3 >= Math.min(height,viewport)*2;
    }
    static boolean isSameTarget(String playingPath,String requestedPath,
                                Object activeTile,Object touchedTile){
        return playingPath!=null && playingPath.equals(requestedPath)
            && activeTile!=null && activeTile==touchedTile;
    }
}
