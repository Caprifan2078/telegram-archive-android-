package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual Android Canvas pixels, not merely an expected geometry counter. */
@RunWith(AndroidJUnit4.class)
public final class HourlyActivityChartTest {
    private static final int FILL=0xffd02030,AXIS=0xff585858;
    private static boolean filled(int pixel){
        return Color.red(pixel)>155&&Color.green(pixel)<100&&Color.blue(pixel)<100;
    }
    private static Bitmap draw(HourlyActivityChart chart,int width,int height){
        chart.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        chart.layout(0,0,width,height);
        Bitmap pixels=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        pixels.eraseColor(Color.WHITE);
        chart.draw(new Canvas(pixels));
        return pixels;
    }
    private static int coloredRows(Bitmap pixels,int left,int right){
        int count=0;
        for(int y=0;y<pixels.getHeight();y++){
            for(int x=left;x<right;x++){
                if(filled(pixels.getPixel(x,y))){count++;break;}
            }
        }
        return count;
    }
    @Test public void actualPixelsShowAll24HoursWithNoFalseZeroBars(){
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            long[] counts=new long[24];
            counts[0]=1;counts[7]=5;counts[12]=4;counts[23]=10;
            HourlyActivityChart chart=new HourlyActivityChart(context,counts,FILL,AXIS);
            chart.setPadding(3,5,5,7);
            assertEquals("Активность за 24 часа · максимум 10 сообщений в час",chart.getContentDescription().toString());
            // Constructor must snapshot data: later changes cannot repaint a different archive.
            counts[0]=0;counts[1]=100;
            for(int width:new int[]{240,360,720}){
                Bitmap pixels=draw(chart,width,120);
                try{
                    int plotWidth=width-8;
                    int axis=Math.max(1,Math.round(context.getResources().getDisplayMetrics().density));
                    int available=120-12-axis;
                    for(int i=0;i<24;i++){
                        int left=3+plotWidth*i/24,right=3+plotWidth*(i+1)/24;
                        int rows=coloredRows(pixels,left,right);
                        long count=i==0?1:i==7?5:i==12?4:i==23?10:0;
                        if(count==0)assertEquals("No false fill at hour "+i,0,rows);
                        else{
                            int expected=(int)Math.round(available*count/10.0);
                            assertTrue("Visible, proportional bar at hour "+i+" rows "+rows,
                                rows>0&&Math.abs(rows-expected)<=2);
                        }
                    }
                    assertEquals(0,coloredRows(pixels,0,3));
                    assertEquals(0,coloredRows(pixels,width-5,width));
                }finally{pixels.recycle();}
            }
        });
    }
    @Test public void allZeroCanvasDoesNotPaintAnyFilledColumn(){
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            HourlyActivityChart chart=new HourlyActivityChart(context,new long[24],FILL,AXIS);
            Bitmap pixels=draw(chart,320,104);
            try{
                assertEquals(0,coloredRows(pixels,0,320));
                assertEquals(AXIS,pixels.getPixel(160,103));
            }finally{pixels.recycle();}
        });
    }
}
