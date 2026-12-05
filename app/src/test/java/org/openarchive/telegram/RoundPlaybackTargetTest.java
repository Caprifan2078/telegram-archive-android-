package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class RoundPlaybackTargetTest {
    @Test public void onlyThePlayingMessageCanToggleItsDecoder(){
        Object first=new Object(), second=new Object();
        assertTrue(RoundPlaybackTarget.isSameTarget("video/round.mp4","video/round.mp4",first,first));
        assertFalse(RoundPlaybackTarget.isSameTarget("video/round.mp4","video/round.mp4",first,second));
        assertFalse(RoundPlaybackTarget.isSameTarget("video/round.mp4","video/other.mp4",first,first));
        assertFalse(RoundPlaybackTarget.isSameTarget(null,"video/round.mp4",first,first));
        assertFalse(RoundPlaybackTarget.isSameTarget("video/round.mp4","video/round.mp4",null,null));
    }
    @Test public void oversizedRoundCanReturnWhenMostOfViewportIsCovered(){
        assertTrue(RoundPlaybackTarget.isMostlyVisible(0,400,100,250));
        assertFalse(RoundPlaybackTarget.isMostlyVisible(190,590,100,250));
        assertTrue(RoundPlaybackTarget.isMostlyVisible(0,90,30,200));
        assertFalse(RoundPlaybackTarget.isMostlyVisible(0,90,31,200));
        assertFalse(RoundPlaybackTarget.isMostlyVisible(0,90,100,100));
    }
    @Test public void visibilityRemainsBoundedAcrossExtremeCoordinates(){
        assertTrue(RoundPlaybackTarget.isMostlyVisible(Integer.MIN_VALUE,Integer.MAX_VALUE,-50,50));
        assertFalse(RoundPlaybackTarget.isMostlyVisible(Integer.MIN_VALUE,-50,0,Integer.MAX_VALUE));
    }
}
