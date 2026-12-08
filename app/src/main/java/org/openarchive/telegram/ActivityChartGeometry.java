package org.openarchive.telegram;

/** Pixel geometry shared by compact and detailed activity charts. Zero is never a filled bar. */
final class ActivityChartGeometry {
    static final int HOURS=24;
    private ActivityChartGeometry(){}
    static long maximum(long[] values){
        long max=0;for(long value:values)max=Math.max(max,value);return max;
    }
    static int height(long value,long maximum,int available,int minimum){
        if(value<=0||maximum<=0||available<=0)return 0;
        if(value>=maximum)return available;
        return Math.min(available,Math.max(Math.min(available,Math.max(1,minimum)),
            (int)Math.round(available*(value/(double)maximum))));
    }
    /** Boundaries partition the actual measured width; no cumulative rounding or overflow. */
    static int boundary(int width,int index){
        if(width<0||index<0||index>HOURS)throw new IllegalArgumentException("Invalid hourly chart geometry");
        return (int)((long)width*index/HOURS);
    }
    static int inset(int cellWidth,int desired){
        return Math.min(Math.max(0,desired),Math.max(0,(cellWidth-1)/2));
    }

    /** Tied maxima are a property of the data, not a unique peak. */
    static String peakLabel(long[] values){
        if(values.length!=HOURS)throw new IllegalArgumentException("Expected 24 hours");
        long max=maximum(values);if(max==0)return "";
        int first=-1,ties=0;
        for(int i=0;i<HOURS;i++)if(values[i]==max){if(first<0)first=i;ties++;}
        int last=first;
        while(last+1<HOURS&&values[last+1]==max)last++;
        String count=max+" "+messageWord(max);
        if(ties==1)return "Пик: "+range(first,last)+" · "+count;
        if(ties==HOURS)return "Пик: все 24 часа · по "+count+" в час";
        int other=ties-(last-first+1);
        return "Пик: "+range(first,last)+(other>0?" и ещё "+other+" ч":"")+" · по "+count+" в час";
    }
    private static String range(int first,int last){
        return String.format(java.util.Locale.ROOT,"%02d:00–%02d:59",first,last);
    }
    private static String messageWord(long count){
        long tens=count%100,ones=count%10;
        if(tens>=11&&tens<=14)return "сообщений";
        return ones==1?"сообщение":ones>=2&&ones<=4?"сообщения":"сообщений";
    }
}
