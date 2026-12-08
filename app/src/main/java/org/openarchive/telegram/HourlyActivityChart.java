package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Read-only full-day overview. Detailed values remain accessible via the adjacent disclosure. */
final class HourlyActivityChart extends View {
    private final long[] values;
    private final long maximum;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fillColor,axisColor;
    private final int inset,minimum,axisThickness;
    private final float radius;

    HourlyActivityChart(Context context,long[] hours,int fillColor,int axisColor){
        super(context);
        if(hours.length!=ActivityChartGeometry.HOURS)throw new IllegalArgumentException("Expected 24 hours");
        values=hours.clone();
        maximum=ActivityChartGeometry.maximum(values);
        this.fillColor=fillColor;this.axisColor=axisColor;
        float density=getResources().getDisplayMetrics().density;
        inset=Math.max(1,Math.round(density));
        minimum=Math.max(1,Math.round(2*density));
        axisThickness=Math.max(1,Math.round(density));
        radius=2*density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription("Активность за 24 часа · максимум "+maximum+" сообщений в час");
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        int width=getWidth()-getPaddingLeft()-getPaddingRight();
        int height=getHeight()-getPaddingTop()-getPaddingBottom();
        if(width<=0||height<=axisThickness)return;
        int available=height-axisThickness;
        int baseline=getPaddingTop()+available;
        int origin=getPaddingLeft();
        paint.setColor(fillColor);
        for(int i=0;i<values.length;i++){
            int left=ActivityChartGeometry.boundary(width,i);
            int right=ActivityChartGeometry.boundary(width,i+1);
            int h=ActivityChartGeometry.height(values[i],maximum,available,minimum);
            if(h==0||right<=left)continue;
            int margin=ActivityChartGeometry.inset(right-left,inset);
            float x0=origin+left+margin,x1=origin+right-margin;
            float corner=Math.min(radius,Math.min(x1-x0,h)/2f);
            canvas.drawRoundRect(x0,baseline-h,x1,baseline,corner,corner,paint);
        }
        paint.setColor(axisColor);
        canvas.drawRect(origin,baseline,origin+width,baseline+axisThickness,paint);
    }
}
