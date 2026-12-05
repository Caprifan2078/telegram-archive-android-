package org.openarchive.telegram;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real Android view geometry, independent of the MainActivity reader. */
@RunWith(AndroidJUnit4.class)
public final class FloatingChatDateControllerTest {
    private static View row(Context ctx,LinearLayout list,Object tag,int index,int height){
        View row=new View(ctx);row.setTag(tag);
        list.addView(row,index,new LinearLayout.LayoutParams(300,height));
        return row;
    }
    private static void layout(LinearLayout list){
        list.measure(View.MeasureSpec.makeMeasureSpec(300,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        list.layout(0,0,300,list.getMeasuredHeight());
    }
    @Test public void visibleDateSkipsSeparatorsAndSurvivesPrependAndEviction(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
            ScrollView scroll=new ScrollView(ctx);LinearLayout rows=new LinearLayout(ctx);
            rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);
            TextView badge=new TextView(ctx);
            FloatingChatDateController controller=new FloatingChatDateController(scroll,rows,badge,
                new Handler(Looper.getMainLooper()),()->true,normal->0);
            row(ctx,rows,"separator",0,20);
            View first=row(ctx,rows,1L,1,80);controller.record(first,"2026-01-01");
            row(ctx,rows,"separator",2,30);
            View zero=row(ctx,rows,2L,3,0);controller.record(zero,"wrong");
            View second=row(ctx,rows,3L,4,100);controller.record(second,"2026-01-02");
            layout(rows);
            assertNull(controller.visibleDay(0,20));
            assertEquals("2026-01-01",controller.visibleDay(0,21));
            assertEquals("2026-01-01",controller.visibleDay(99,100));
            assertNull(controller.visibleDay(100,30));
            assertEquals("2026-01-02",controller.visibleDay(100,31));
            assertEquals("2026-01-02",controller.visibleDay(130,100));
            assertNull(controller.visibleDay(230,1));
            assertNull(controller.visibleDay(0,0));
            View older=row(ctx,rows,99L,0,40);controller.record(older,"2025-12-31");
            layout(rows);
            assertEquals("2025-12-31",controller.visibleDay(0,40));
            assertEquals("2026-01-01",controller.visibleDay(60,1));
            rows.removeView(older);rows.removeView(first);layout(rows);
            assertEquals("2026-01-02",controller.visibleDay(0,51));
            controller.reset();assertEquals(View.GONE,badge.getVisibility());
            assertEquals(1f,badge.getAlpha(),0f);
        });
    }
    @Test public void dateLabelsKeepUnknownAndLegacyExportDates(){
        assertEquals("Дата неизвестна",FloatingChatDateController.label(null,true));
        assertEquals("Дата неизвестна",FloatingChatDateController.label("",false));
        assertEquals("invalid export date",FloatingChatDateController.label("invalid export date",true));
        assertEquals("1 января 2026",FloatingChatDateController.label("2026-01-01",false));
        assertEquals("1 января 2026, четверг",FloatingChatDateController.label("01.01.2026",true));
    }
}
