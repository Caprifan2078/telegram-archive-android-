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
}
