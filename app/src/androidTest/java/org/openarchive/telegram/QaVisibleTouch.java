package org.openarchive.telegram;

import android.graphics.Rect;
import android.os.SystemClock;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.StaleObjectException;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import static org.junit.Assert.*;

/** A fresh, visible target before one actual input event. Never retry an action. */
final class QaVisibleTouch {
    private QaVisibleTouch(){}
    static Rect requireBounds(UiDevice device,BySelector selector,String label,long timeoutMs){
        long deadline=SystemClock.uptimeMillis()+timeoutMs;
        int staleCount=0;
        do{
            try{
                UiObject2 node=device.findObject(selector);
                if(node!=null){
                    Rect bounds=node.getVisibleBounds();
                    if(!bounds.isEmpty())return new Rect(bounds);
                }
            }catch(StaleObjectException stale){
                // Accessibility may replace a node on asynchronous layout or preview update.
                // Nothing has been clicked yet. Only reacquire the target.
                staleCount++;
            }
            SystemClock.sleep(60);
        }while(SystemClock.uptimeMillis()<deadline);
        throw new AssertionError("Visible control missing: "+label+"; stale observations="+staleCount);
    }
    static void click(UiDevice device,BySelector selector,String label,long timeoutMs){
        Rect bounds=requireBounds(device,selector,label,timeoutMs);
        assertTrue("Touch rejected: "+label,device.click(bounds.centerX(),bounds.centerY()));
    }
}
