package org.openarchive.telegram;
import java.util.Random;
public final class VisualMediaSizingHostCheck {
    public static void main(String[] args) {
        int count=0;
        for(int width:new int[]{280,320,360,393,411,480,600,840}){
            for(int rail:new int[]{3,52})for(int avatar:new int[]{0,36,37}){
                int max=ChatControlSizing.visualMediaWidth(width,3,rail,avatar,4,6,480);
                if(max+3+rail+avatar+4+6>width||max<1||max>480)throw new AssertionError("row bounds");
                int old=Math.min(260,Math.max(190,width-116));
                if(width>=360&&max<=old)throw new AssertionError("not wider: "+width+"/"+rail+"/"+avatar);
                count++;
            }
        }
        Random r=new Random(217);
        for(int i=0;i<100000;i++){
            int sw=1+r.nextInt(16000),sh=1+r.nextInt(16000),mw=1+r.nextInt(1440),mh=1+r.nextInt(1440);
            int[] fit=ChatControlSizing.fitVisualMedia(sw,sh,mw,mh);
            double scale=Math.min((double)mw/sw,(double)mh/sh);
            if(fit[0]<1||fit[1]<1||fit[0]>mw||fit[1]>mh||
                Math.abs(fit[0]-sw*scale)>1||Math.abs(fit[1]-sh*scale)>1)throw new AssertionError("aspect fit");
            count++;
        }
        System.out.println("Visual media sizing: "+count+" cases passed");
    }
}
