package org.openarchive.telegram;

import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntUnaryOperator;

/** UI-thread-owned floating date lifecycle. No dependency on MainActivity or its database. */
final class FloatingChatDateController {
    private static final long HOLD_MS=1350;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMMM yyyy",Locale.forLanguageTag("ru-RU"));
    private static final DateTimeFormatter DATE_WEEKDAY=DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE",Locale.forLanguageTag("ru-RU"));
    private final ScrollView scroll;
    private final ViewGroup rows;
    private final TextView badge;
    private final Handler handler;
    private final BooleanSupplier currentChat;
    private final IntUnaryOperator motionDuration;
    // Keep row identity, not positions: prepend/eviction must not reassign dates.
    private final Map<View,String> days=new WeakHashMap<>();
    private boolean ready,framePending,shown;
    private String displayedDay;
    private final Runnable frame=this::update;
    private final Runnable hide=this::fade;

    FloatingChatDateController(ScrollView scroll,ViewGroup rows,TextView badge,Handler handler,
            BooleanSupplier currentChat,IntUnaryOperator motionDuration){
        this.scroll=scroll;this.rows=rows;this.badge=badge;this.handler=handler;
        this.currentChat=currentChat;this.motionDuration=motionDuration;
    }

    static String label(String date,boolean weekday){
        if(date==null||date.isEmpty())return "Дата неизвестна";
        try{
            ChatTrends.Moment moment=ChatTrends.parse(date);
            if(moment!=null)return moment.day.format(weekday?DATE_WEEKDAY:DATE);
        }catch(RuntimeException ignored){}
        return date;
    }

    void record(View row,String day){days.put(row,day);}
    void markReady(){ready=true;}
    private boolean allowed(){return ready&&currentChat.getAsBoolean()&&scroll.isShown();}
    void reset(){
        ready=false;shown=false;displayedDay=null;
        scroll.removeCallbacks(frame);framePending=false;handler.removeCallbacks(hide);
        badge.animate().cancel();badge.setAlpha(1f);badge.setVisibility(View.GONE);
    }
    void schedule(){
        if(!allowed()||framePending)return;
        framePending=true;scroll.postOnAnimation(frame);
    }
    /** Locate first visible message in O(log rows + intervening separators).
     * Coordinates are in the same scroll-content space as the laid-out children.
     */
    String visibleDay(int top,int height){
        if(height<=0)return null;
        long bottom=(long)top+height;
        int lo=0,hi=rows.getChildCount();
        while(lo<hi){
            int mid=lo+(hi-lo)/2;
            if(rows.getChildAt(mid).getBottom()<=top)lo=mid+1;else hi=mid;
        }
        for(int i=lo;i<rows.getChildCount();i++){
            View child=rows.getChildAt(i);
            if(child.getTop()>=bottom)break;
            if(child.getHeight()>0&&child.getBottom()>top&&child.getTag() instanceof Long){
                String day=days.get(child);
                if(day!=null)return day;
            }
        }
        return null;
    }
    private void update(){
        framePending=false;
        if(!allowed()){fade();return;}
        String day=visibleDay(scroll.getScrollY(),scroll.getHeight());
        if(day==null){fade();return;}
        if(!day.equals(displayedDay)){displayedDay=day;badge.setText(label(day,true));}
        if(!shown){
            shown=true;badge.animate().cancel();
            if(badge.getVisibility()!=View.VISIBLE){badge.setAlpha(0f);badge.setVisibility(View.VISIBLE);}
            int duration=motionDuration.applyAsInt(140);
            if(duration==0)badge.setAlpha(1f);
            else badge.animate().alpha(1f).setDuration(duration).setInterpolator(new DecelerateInterpolator()).start();
        }
        handler.removeCallbacks(hide);handler.postDelayed(hide,HOLD_MS);
    }
    private void fade(){
        handler.removeCallbacks(hide);
        if(!shown)return;
        shown=false;badge.animate().cancel();
        int duration=motionDuration.applyAsInt(160);
        if(duration==0){badge.setVisibility(View.GONE);badge.setAlpha(1f);return;}
        badge.animate().alpha(0f).setDuration(duration).withEndAction(()->{
            if(!shown){badge.setVisibility(View.GONE);badge.setAlpha(1f);}
        }).start();
    }
}
