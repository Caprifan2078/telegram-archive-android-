package org.openarchive.telegram;
public final class ChatControlSizingHostCheck {
    public static void main(String[] args){
        int n=0;
        for(int screen:new int[]{280,320,360,393,411,480,600,840}){
            int host=screen-20;
            for(int inset:new int[]{4,6,10})for(int gutter:new int[]{3,ChatControlSizing.GUTTER}){
                int size=ChatControlSizing.inlineRound(host,gutter,inset);
                if(size<=0||size>280||size+gutter+45+2*inset>host)throw new AssertionError("Round overlaps rail: "+screen);
                if(ChatControlSizing.RAIL<48||ChatControlSizing.GUTTER<ChatControlSizing.RAIL)throw new AssertionError("Too small touch target");
                n++;
            }
            int dock=ChatControlSizing.floatingRound(screen,true);
            if(dock<148||dock>ChatControlSizing.DOCK_RESERVE-16)throw new AssertionError("Dock size");
            n++;
        }
        for(int r:new int[]{31,44,55,72,100,130}){
            int tolerance=ChatControlSizing.ringTolerance(r);
            if(tolerance<0||tolerance>24||r-tolerance<24)throw new AssertionError("Center play target lost");
            n++;
        }
        System.out.println("Touch sizing checks passed: "+n+"/62");
    }
}
