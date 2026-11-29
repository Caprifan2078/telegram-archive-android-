package org.openarchive.telegram;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small vector constellation. A finite pulse only on actual phase changes.
 * No loop, textures, blur, shaders or background threads. */
final class AnalystStageIndicator extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ViewerPalette palette;
    private final float[] xs=new float[6],ys=new float[6];
    private AnalystWorkPhase phase;
    private ValueAnimator pulse;
    private float fraction=1f;
    AnalystStageIndicator(Context context,ViewerPalette palette){
        super(context);this.palette=palette;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void showPhase(AnalystWorkPhase value){
        if(phase==value)return;
        phase=value;stopPulse();
        int duration=ViewerUi.motionDuration(getContext(),360);
        if(value!=null&&duration>0&&isShown()&&isAttachedToWindow()&&getWindowVisibility()==VISIBLE){
            fraction=0;
            pulse=ValueAnimator.ofFloat(0f,1f);pulse.setDuration(duration);
            pulse.addUpdateListener(a->{fraction=(float)a.getAnimatedValue();invalidate();});
            pulse.start();
        }
        invalidate();
    }
    private void stopPulse(){if(pulse!=null){pulse.cancel();pulse=null;}fraction=1f;}
    @Override protected void onDetachedFromWindow(){stopPulse();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);if(visibility!=VISIBLE){stopPulse();invalidate();}
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float cx=getWidth()/2f,cy=getHeight()/2f,span=Math.min(cx,cy)*.68f;
        for(int i=0;i<6;i++){
            double angle=Math.PI/3*i-Math.PI/2;
            xs[i]=cx+(float)Math.cos(angle)*span;ys[i]=cy+(float)Math.sin(angle)*span;
        }
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1f,getResources().getDisplayMetrics().density));
        paint.setColor(ViewerUi.mix(palette.muted,palette.surface,45));
        for(int i=0;i<6;i++){int next=(i+1)%6;c.drawLine(xs[i],ys[i],xs[next],ys[next],paint);c.drawLine(cx,cy,xs[i],ys[i],paint);}
        paint.setStyle(Paint.Style.FILL);paint.setColor(palette.muted);
        for(int i=0;i<6;i++)c.drawCircle(xs[i],ys[i],span*.09f,paint);
        int node=phase==null?0:phase.ordinal()%6;
        paint.setColor(phase==AnalystWorkPhase.STOPPED?palette.muted:palette.accent);
        c.drawCircle(xs[node],ys[node],span*.16f,paint);
        c.drawCircle(cx,cy,span*.20f,paint);
        if(fraction<1f){paint.setAlpha(Math.round(110*(1-fraction)));c.drawCircle(cx,cy,span*(.25f+.55f*fraction),paint);paint.setAlpha(255);}
    }
}
