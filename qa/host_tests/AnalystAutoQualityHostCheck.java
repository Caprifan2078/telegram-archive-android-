package org.openarchive.telegram;
import java.io.File;
public final class AnalystAutoQualityHostCheck {
    public static void main(String[] args){
        File dir=new File(".");
        AnalystDeviceFit plenty=new AnalystDeviceFit(12_000_000_000L,16_000_000_000L,false);
        int passed=0,total=0;
        for(long chars:new long[]{-1,0,10000,10001,100000,100001,Long.MAX_VALUE}){
            for(boolean deep:new boolean[]{false,true}){
                total++;if(AnalystAutoModel.choose(chars,false,deep,plenty,dir)==AnalystAutoModel.NONE)passed++;
            }
            total++;if(AnalystAutoModel.chooseForFull(chars,false,plenty,dir)==AnalystAutoModel.NONE)passed++;
        }
        total++;if(AnalystAutoModel.choose(10000,true,false,plenty,dir)==8)passed++;
        total++;if(AnalystAutoModel.choose(10001,true,false,plenty,dir)==1)passed++;
        total++;if(AnalystAutoModel.choose(100001,true,false,plenty,dir)==10)passed++;
        total++;if(AnalystAutoModel.choose(10000,true,true,plenty,dir)==10)passed++;
        total++;if(AnalystAutoModel.choose(10000,true,false,new AnalystDeviceFit(1,1,true),dir)==-1)passed++;
        System.out.println("Automatic quality routing: "+passed+"/"+total);
        if(passed!=total)System.exit(1);
    }
}
