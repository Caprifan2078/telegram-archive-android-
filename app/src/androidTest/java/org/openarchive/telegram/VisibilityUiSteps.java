package org.openarchive.telegram;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.uiautomator.*;
import static org.junit.Assert.*;

/** Device tests only: never set, enter, remove or log a credential. */
final class VisibilityUiSteps {
    @SuppressWarnings("deprecation")
    static boolean clickHide(Context c, UiDevice device, SharedPreferences prefs, String key) {
        String flag="hidden_chat_"+key;
        assertFalse(prefs.getBoolean(flag,false));
        int notice=R.string.vis_unavailable;
        boolean ready=false;
        try {
            KeyguardManager km=c.getSystemService(KeyguardManager.class);
            if(km!=null){
                if(!km.isDeviceSecure())notice=R.string.vis_lock_required;
                else ready=km.createConfirmDeviceCredentialIntent(
                    c.getString(R.string.vis_title),c.getString(R.string.vis_verify))!=null;
            }
        } catch(RuntimeException unavailable){ready=false;}
        UiObject2 menu=device.wait(Until.findObject(By.text(c.getString(R.string.vis_hide_action))),5000);
        assertNotNull("Missing actual hide action",menu);
        assertTrue(menu.isClickable());
        menu.click();
        BySelector expected=By.text(c.getString(ready?R.string.vis_hide_title:notice));
        assertNotNull("Expected confirmation or setup notice",device.wait(Until.findObject(expected),5000));
        assertFalse("No write before confirmation",prefs.getBoolean(flag,false));
        UiObject2 ok=device.wait(Until.findObject(By.res("android","button1")),5000);
        assertNotNull("Missing positive button",ok);
        ok.click();
        assertTrue("Dialog should close",device.wait(Until.gone(expected),5000));
        device.waitForIdle();
        assertEquals("Actual click result must match lock availability",ready,prefs.getBoolean(flag,false));
        return ready;
    }
}
