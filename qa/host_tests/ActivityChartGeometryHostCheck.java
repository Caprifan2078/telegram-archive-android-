package org.openarchive.telegram;
import java.math.BigInteger;
import java.util.Random;

/** Exercise the exact production geometry, including pathological long counts and narrow widths. */
public final class ActivityChartGeometryHostCheck {
    private static long checks;
    private static void require(boolean good,String label){if(!good)throw new AssertionError(label);checks++;}
    private static int exactHeight(long value,long max,int available,int minimum){
        if(value<=0||max<=0||available<=0)return 0;
        if(value>=max)return available;
        BigInteger divisor=BigInteger.valueOf(max);
        BigInteger numerator=BigInteger.valueOf(value).multiply(BigInteger.valueOf(available));
        int rounded=numerator.shiftLeft(1).add(divisor).divide(divisor.shiftLeft(1)).intValueExact();
        return Math.min(available,Math.max(Math.min(available,Math.max(1,minimum)),rounded));
    }
    public static void main(String[] args){
        Random random=new Random(340);
        for(int width:new int[]{0,1,7,23,24,25,239,240,359,360,719,720,Integer.MAX_VALUE}){
            int last=0;
            for(int i=0;i<24;i++){
                int left=ActivityChartGeometry.boundary(width,i),right=ActivityChartGeometry.boundary(width,i+1);
                require(left==last&&right>=left&&right<=width,"partition");
                int margin=ActivityChartGeometry.inset(right-left,3);
                require(margin>=0&&(right==left||right-left-2L*margin>=1),"safe inset");last=right;
            }
            require(last==width,"last column ends at full width");
        }
        for(int k=0;k<10000;k++){
            long max=random.nextLong()&Long.MAX_VALUE;
            if(k%11==0)max=Long.MAX_VALUE;
            if(max==0)max=1;
            long value=(random.nextLong()&Long.MAX_VALUE)%max;
            int available=random.nextInt(2000),minimum=random.nextInt(12);
            int h=ActivityChartGeometry.height(value,max,available,minimum);
            require(Math.abs(h-exactHeight(value,max,available,minimum))<=1,"independent BigInteger height");
            require(h>=0&&h<=available,"bounded height");
            require(ActivityChartGeometry.height(0,max,available,minimum)==0,"zero is not a bar");
            require(ActivityChartGeometry.height(max,max,available,minimum)==available,"full maximum");
            require(ActivityChartGeometry.height(value+1,max,available,minimum)>=h,"monotonic height");
            int width=random.nextInt(10001),index=random.nextInt(24);
            int a=ActivityChartGeometry.boundary(width,index),b=ActivityChartGeometry.boundary(width,index+1);
            require(a>=0&&a<=b&&b<=width,"random boundary");
            int m=ActivityChartGeometry.inset(b-a,random.nextInt(12));
            require(m>=0&&(b==a||b-a-2*m>=1),"random inset");
        }
        require(ActivityChartGeometry.maximum(new long[]{0,-1,7,Long.MAX_VALUE})==Long.MAX_VALUE,"maximum");
        require(ActivityChartGeometry.maximum(new long[24])==0,"empty maximum");
        require(ActivityChartGeometry.height(-1,4,50,2)==0,"negative count");
        require(ActivityChartGeometry.height(4,0,50,2)==0,"invalid maximum");
        long[] peaks=new long[24];
        require(ActivityChartGeometry.peakLabel(peaks).isEmpty(),"empty peak");
        peaks[23]=1;
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: 23:00–23:59 · 1 сообщение"),"last unique peak");
        peaks[22]=1;
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: 22:00–23:59 · по 1 сообщение в час"),"contiguous tie");
        peaks[0]=1;
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: 00:00–00:59 и ещё 2 ч · по 1 сообщение в час"),"non-contiguous tie");
        java.util.Arrays.fill(peaks,3);
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: все 24 часа · по 3 сообщения в час"),"all hours tied");
        java.util.Arrays.fill(peaks,0);peaks[10]=11;
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: 10:00–10:59 · 11 сообщений"),"Russian plural teens");
        peaks[10]=24;
        require(ActivityChartGeometry.peakLabel(peaks).equals("Пик: 10:00–10:59 · 24 сообщения"),"Russian plural 24");
        System.out.println("PASS "+checks+" chart geometry checks; 10000 independent BigInteger comparisons; all 24 positions");
    }
}
