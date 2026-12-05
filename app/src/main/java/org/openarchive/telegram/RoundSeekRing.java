package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

/** A native, accessible circular timeline. Center taps pass through to video. */
// This screen uses the native Material Activity theme, not Theme.AppCompat.
// Drawing and touch handling are entirely native and do not use AppCompat tinting.
@android.annotation.SuppressLint("AppCompatCustomView")
final class RoundSeekRing extends SeekBar {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc=new RectF();
    private final float density;
    private final int accent;
    private OnSeekBarChangeListener listener;
    private boolean dragging;
    private int before;
    RoundSeekRing(Context context,int accent){
        super(context);this.accent=accent;density=getResources().getDisplayMetrics().density;
        setBackground(null);setPadding(0,0,0,0);setMax(1000);
        setContentDescription("Перемотка видеосообщения по окружности");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    @Override public void setOnSeekBarChangeListener(OnSeekBarChangeListener value){
        listener=value;
        super.setOnSeekBarChangeListener(value);
    }
    static int progressAt(float x,float y,float cx,float cy){
        double angle=Math.atan2(x-cx,cy-y);
        if(angle<0)angle+=Math.PI*2;
        return Math.min(1000,Math.max(0,(int)Math.round(angle*1000/(Math.PI*2))));
    }
    static boolean edge(float x,float y,float cx,float cy,float radius,float tolerance){
        return Math.abs(Math.hypot(x-cx,y-cy)-radius)<=tolerance;
    }
    private float radius(){return Math.max(0,Math.min(getWidth(),getHeight())/2f-7*density);}
    @Override protected synchronized void onDraw(Canvas c){
        float cx=getWidth()/2f,cy=getHeight()/2f,r=radius();
        if(r<=0)return;
        arc.set(cx-r,cy-r,cx+r,cy+r);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(10*density);paint.setColor(0x99000000);c.drawCircle(cx,cy,r,paint);
        paint.setStrokeWidth(5*density);paint.setColor(0x99ffffff);c.drawCircle(cx,cy,r,paint);
        float sweep=getProgress()*360f/1000;
        paint.setColor(accent);c.drawArc(arc,-90,sweep,false,paint);
        double theta=Math.toRadians(sweep-90);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xffffffff);
        c.drawCircle(cx+(float)Math.cos(theta)*r,cy+(float)Math.sin(theta)*r,6*density,paint);
    }
    private void move(MotionEvent e){
        int next=progressAt(e.getX(),e.getY(),getWidth()/2f,getHeight()/2f);
        setProgress(next);invalidate();
        if(listener!=null)listener.onProgressChanged(this,next,true);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!isEnabled())return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(!edge(e.getX(),e.getY(),getWidth()/2f,getHeight()/2f,radius(),ChatControlSizing.ringTolerance(Math.round(radius()/density))*density))return false;
                dragging=true;before=getProgress();getParent().requestDisallowInterceptTouchEvent(true);
                if(listener!=null)listener.onStartTrackingTouch(this);move(e);return true;
            case MotionEvent.ACTION_MOVE:if(dragging){move(e);return true;}return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if(!dragging)return false;
                if(e.getActionMasked()==MotionEvent.ACTION_UP)move(e);else setProgress(before);
                dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
                if(listener!=null)listener.onStopTrackingTouch(this);return true;
            default:return dragging;
        }
    }
    @Override public synchronized void setProgress(int value){super.setProgress(value);invalidate();}
    @Override public boolean performAccessibilityAction(int action,Bundle args){
        if(!isEnabled())return super.performAccessibilityAction(action,args);
        int target=getProgress();
        if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)target+=50;
        else if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)target-=50;
        else if(action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId()&&args!=null)
            target=Math.round(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE));
        else return super.performAccessibilityAction(action,args);
        target=Math.max(0,Math.min(getMax(),target));
        if(listener!=null)listener.onStartTrackingTouch(this);
        setProgress(target);if(listener!=null){listener.onProgressChanged(this,target,true);listener.onStopTrackingTouch(this);}
        return true;
    }
}
