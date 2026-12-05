package org.openarchive.telegram;

import android.app.Instrumentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Method;
import static org.junit.Assert.*;

/** Real UI taps, strictly synthetic empty-app test on a disposable emulator.
 * Never opens a real Telegram archive or confirms import, restore or sharing.
 */
@RunWith(AndroidJUnit4.class)
public class UiMenuTourRegressionTest {
    @Rule public ActivityTestRule<MainActivity> activity=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private final UiDevice device=UiDevice.getInstance(inst);

    private UiObject2 findVisible(String value) {
        UiObject2 item=device.wait(Until.findObject(By.textContains(value)),650L);
        if(item!=null){
            Rect bounds=item.getVisibleBounds();
            if(bounds!=null&&!bounds.isEmpty())return item;
        }
        // Android AlertDialog capitalizes native action buttons even when
        // setNegativeButton("Назад") passed mixed case. UI Automator's
        // textContains is case-sensitive; fall back to actual visible buttons.
        String wanted=value.toLowerCase(java.util.Locale.ROOT);
        for(UiObject2 button:device.findObjects(By.clazz("android.widget.Button"))){
            String text=button.getText();
            if(text!=null&&text.toLowerCase(java.util.Locale.ROOT).contains(wanted)){
                Rect bounds=button.getVisibleBounds();
                if(bounds!=null&&!bounds.isEmpty())return button;
            }
        }
        return null;
    }
    private UiObject2 scrollFind(String value) {
        // A preceding lookup can leave the drawer or dialog at the bottom.
        // Search both directions within the actual scrollable bounds; swiping
        // at a fixed screen coordinate can hit a narrow dialog's scrim.
        for(int direction=0;direction<2;direction++){
            for(int n=0;n<12;n++){
                UiObject2 item=findVisible(value);
                if(item!=null)return item;
                Rect area=null;
                for(UiObject2 scrollable:device.findObjects(By.scrollable(true))){
                    Rect candidate=scrollable.getVisibleBounds();
                    if(candidate.width()>40&&candidate.height()>80){area=candidate;break;}
                }
                if(area==null)break;
                int x=area.centerX();
                int high=area.top+area.height()/4;
                int low=area.bottom-area.height()/4;
                device.swipe(x,direction==0?low:high,x,direction==0?high:low,18);
                device.waitForIdle();
            }
        }
        return findVisible(value);
    }
    private void tap(String label)throws Exception {
        UiObject2 item=scrollFind(label);
        if(item==null){
            // Diagnostic screenshot and accessibility tree for real UI issues,
            // not for hiding assertions. Only disposable synthetic test data.
            StringBuilder visible=new StringBuilder();
            for(UiObject2 textView:device.findObjects(By.clazz("android.widget.TextView"))){
                String content=textView.getText();
                if(content!=null&&visible.length()<2500)
                    visible.append('[').append(content).append(']');
            }
            android.util.Log.e("UI_MENU_TOUR","Missing: "+label+"; visible: "+visible);
            screenshot("failure");
            device.executeShellCommand("uiautomator dump /sdcard/Download/ta_ui_tour_failure.xml");
        }
        assertNotNull("Not found or inaccessible: "+label,item);
        item.click();
        device.waitForIdle();
    }
    private void expect(String label) {
        assertNotNull("Missing destination: "+label,scrollFind(label));
    }
    private void screenshot(String name)throws Exception {
        device.executeShellCommand("screencap -p /sdcard/Download/ta_ui_tour_"+name+".png");
    }
    private void drawer(){
        UiObject2 menu=findVisible("☰");
        assertNotNull("Hamburger not displayed",menu);
        menu.click();
        device.waitForIdle();
        expect("Telegram Archive");
    }
    private void close(){
        device.pressBack();
        device.waitForIdle();
    }
    private void openDialog(String method) {
        inst.runOnMainSync(()->{
            try{
                Method m=MainActivity.class.getDeclaredMethod(method);
                m.setAccessible(true);
                m.invoke(activity.getActivity());
            }catch(Exception e){throw new AssertionError(method,e);}
        });
        device.waitForIdle();
    }

    @Test public void drawerGroupsExpandWithRealScreenTaps()throws Exception {
        drawer();
        screenshot("drawer-home");
        String[][] groups={
            {"Архивы и резервные копии","Создать резервную копию"},
            {"Поиск и файлы","Умный поиск по всем чатам"},
            {"Оформление и персонализация","Умная производительность"},
            {"Помощь и диагностика","Помощь и инструкция"}
        };
        for(int n=0;n<groups.length;n++){
            tap(groups[n][0]);
            expect(groups[n][1]);
            screenshot("drawer-group-"+n);
            tap(groups[n][0]);
        }
        for(String obsolete:new String[]{"Открытия · новые возможности","Инструменты переписки","Студия оформления 2.0","Медиатека PRO","Карта истории"})
            assertNull("Redundant feature destination: "+obsolete,scrollFind(obsolete));
        String version=activity.getActivity().getPackageManager().getPackageInfo(
            activity.getActivity().getPackageName(),0).versionName;
        expect("Telegram Archive · "+version+" QA");
        close();
    }

    @Test public void safeDrawerDestinationsOpenWithoutCrashing()throws Exception {
        String[][] paths={
            {"Архивы и резервные копии","Создать резервную копию","Создать резервную копию"},
            {"Архивы и резервные копии","Квитанция переноса","Квитанция переноса"},
            {"Архивы и резервные копии","Восстановить архив","Восстановить переписки"},
            {"Поиск и файлы","Умный поиск по всем чатам","Умный поиск"},
            {"Оформление и персонализация","Темы и оформление","Тема оформления"},
            {"Оформление и персонализация","Стеклянные карточки","Полупрозрачные карточки"},
            {"Оформление и персонализация","Умная производительность","Скорость и память"},
            {"Оформление и персонализация","Настройки переписки","Настройки переписки"},
            {"Оформление и персонализация","Шрифты","Шрифты · оформление всего приложения"}
        };
        for(String[] path:paths){
            drawer();
            if(!path[0].isEmpty())tap(path[0]);
            tap(path[1]);
            expect(path[2]);
            if("Создать резервную копию".equals(path[1])){
                // Previously the long message could hide both backup choices.
                tap("ПЕРЕЕЗД · Полная копия");
                expect("Полная резервная копия");
                expect("Перед удалением оригиналов");
                screenshot("backup-confirm");
                // The button must remain in the confirmation after the initial
                // list has dismissed. Do not scroll the background on failure.
                UiObject2 back=findVisible("Назад");
                assertNotNull("No Back in full-backup confirmation",back);
                back.click();
                device.waitForIdle();
                expect("Создать резервную копию");
            }
            close();
        }
        drawer();
        tap("Помощь и диагностика");
        tap("Помощь и инструкция");
        expect("Помощь · Telegram Archive");
        screenshot("help");
        close();
        expect("Мои переписки");
    }

    /** The main screen owns the only Import action. Do not reintroduce an
     * old duplicate menu item merely to appease a stale navigation test. */
    @Test public void homeImportOpensAndroidPickerWithoutExtraMenu()throws Exception {
        expect("Мои переписки");
        UiObject2 add=scrollFind("Добавить переписку");
        assertNotNull("Single Add chat action missing from Home",add);
        // UI Automator drives the app from outside its instrumentation process.
        // ActivityMonitor can miss ACTION_OPEN_DOCUMENT and, when blocking,
        // strand the system DocumentsUI, poisoning all subsequent test launches.
        // Verify the actual external Android file-picker window instead.
        String appPackage=activity.getActivity().getPackageName();
        boolean pickerOpened=false;
        String foreground="";
        try{
            add.click();
            for(int attempt=0;attempt<60;attempt++){
                foreground=device.getCurrentPackageName();
                if(foreground!=null&&!foreground.equals(appPackage)
                    &&(foreground.contains("documentsui")
                       ||foreground.contains("intentresolver")
                       ||foreground.contains("resolver"))){
                    pickerOpened=true;
                    break;
                }
                android.os.SystemClock.sleep(200);
            }
            if(!pickerOpened){
                android.util.Log.e("UI_MENU_TOUR",
                    "Add chat did not reach DocumentsUI; foreground="+foreground);
                screenshot("import-picker-failure");
            }
            assertTrue("Add chat must open Android's document picker; foreground="+foreground,
                pickerOpened);
        }finally{
            // Never leave a system picker open after this test (including an
            // assertion failure): the next ActivityTestRule must launch cleanly.
            String current=device.getCurrentPackageName();
            if(current!=null&&!current.equals(appPackage)){
                device.pressBack();
                device.waitForIdle();
            }
        }
        drawer();
        tap("Архивы и резервные копии");
        assertNull("Duplicate Import button appeared in drawer",findVisible("Импортировать чат"));
        close();
    }

    @Test public void settingsOptionsAreActuallyAppliedOnAndroid()throws Exception {
        SharedPreferences prefs=activity.getActivity().getPreferences(Context.MODE_PRIVATE);
        // Start with a DIFFERENT radio option: clicking the already selected
        // zero option can be a no-op on some widgets. Then return to zero.
        String[] modes={"Плавность ·","Экономия ·","Автоматически ·","Классический ·"};
        int[] values={1,2,3,0};
        for(int n=0;n<modes.length;n++){
            openDialog("performanceDialog");
            expect("Скорость и память");
            if(n==0)screenshot("performance-dialog");
            UiObject2 option=scrollFind(modes[n]);
            assertNotNull("Performance choice missing: "+modes[n],option);
            assertTrue("Performance target clipped: "+modes[n],
                option.getVisibleBounds().height()>=Math.round(40*activity.getActivity().getResources().getDisplayMetrics().density));
            option.click();
            long deadline=android.os.SystemClock.uptimeMillis()+4000L;
            int saved=prefs.getInt("appearance_performance",-1);
            while(saved!=values[n]&&android.os.SystemClock.uptimeMillis()<deadline){
                inst.waitForIdleSync();
                android.os.SystemClock.sleep(100);
                saved=prefs.getInt("appearance_performance",-1);
            }
            if(saved!=values[n]){
                screenshot("performance-option-"+values[n]+"-not-saved");
                device.executeShellCommand("uiautomator dump /sdcard/Download/ta_ui_tour_performance_failure.xml");
            }
            android.util.Log.i("QA00", "selected="+values[n]+", saved="+saved);
            assertEquals("Performance option not saved: "+values[n],values[n],saved);
        }
        String[] styles={"Обычные карточки","Стеклянный стиль"};
        for(int n=0;n<styles.length;n++){
            openDialog("glassDialog");
            expect(styles[n]);
            final boolean expected=n==1;
            tap(styles[n]);
            long deadline=android.os.SystemClock.uptimeMillis()+4000;
            while(prefs.getBoolean("appearance_glass",!expected)!=expected&&android.os.SystemClock.uptimeMillis()<deadline){
                inst.waitForIdleSync();
                android.os.SystemClock.sleep(100);
            }
            if(prefs.getBoolean("appearance_glass",!expected)!=expected)screenshot("glass-option-not-saved");
            assertEquals("Glass option not saved",expected,prefs.getBoolean("appearance_glass",!expected));
        }
        openDialog("performanceDialog");
        boolean old=prefs.getBoolean("appearance_less_motion",false);
        String motionLabel=old?"С анимацией":"Без анимации";
        UiObject2 motionButton=device.wait(Until.findObject(By.clazz("android.widget.Button").text(motionLabel)),3500L);
        assertNotNull("Motion button missing or UI state disagrees with saved setting: "+motionLabel,motionButton);
        assertFalse("Motion button is clipped",motionButton.getVisibleBounds().isEmpty());
        motionButton.click();inst.waitForIdleSync();
        assertEquals("Motion action must persist the opposite choice",!old,prefs.getBoolean("appearance_less_motion",old));
        openDialog("bubbleStyleDialog");
        expect("Скругление сообщений");
        // On Android 15 the tap can be dispatched while the dialog is still
        // transitioning. Check the actual positive button and wait for its
        // application callback rather than racing SharedPreferences.apply().
        UiObject2 apply=findVisible("Применить");
        assertNotNull("Bubble radius Apply button is not visible",apply);
        assertFalse("Bubble radius Apply button is clipped",apply.getVisibleBounds().isEmpty());
        apply.click();
        for(int attempt=0;attempt<25&&prefs.getInt("appearance_bubble_radius",-1)<0;attempt++){
            inst.waitForIdleSync();
            android.os.SystemClock.sleep(120L);
        }
        if(prefs.getInt("appearance_bubble_radius",-1)<0)
            screenshot("bubble-radius-not-saved");
        assertTrue("Bubble radius was not saved by the Apply button on this Android version",
            prefs.getInt("appearance_bubble_radius",-1)>=0);
        screenshot("settings-applied");
    }

    @Test public void performanceDialogMotionButtonIsFullyVisible()throws Exception {
        drawer();
        tap("Оформление и персонализация");
        tap("Умная производительность");
        expect("Скорость и память");
        screenshot("performance-action-visibility");
        boolean reduced=activity.getActivity().getPreferences(Context.MODE_PRIVATE)
            .getBoolean("appearance_less_motion",false);
        String label=reduced?"С анимацией":"Без анимации";
        UiObject2 button=findVisible(label);
        assertNotNull("Motion action is not visible: "+label,button);
        Rect visible=button.getVisibleBounds();
        float density=activity.getActivity().getResources().getDisplayMetrics().density;
        assertTrue("Motion action is clipped: visible height="+visible.height(),
            visible.height()>=Math.round(40*density));
        button.click();
        device.waitForIdle();
        // Android 15 can dispatch accessibility click and persist preference
        // after UI Automator first reports an idle transition. Observe the
        // actual persisted result before asserting; do not change app behavior.
        SharedPreferences settings=activity.getActivity().getPreferences(Context.MODE_PRIVATE);
        long deadline=android.os.SystemClock.uptimeMillis()+4000L;
        boolean updated=settings.getBoolean("appearance_less_motion",reduced);
        while(updated==reduced&&android.os.SystemClock.uptimeMillis()<deadline){
            inst.waitForIdleSync();
            android.os.SystemClock.sleep(120);
            updated=settings.getBoolean("appearance_less_motion",reduced);
        }
        if(updated==reduced)screenshot("motion-setting-not-applied");
        assertEquals("Motion button must actually update saved preference",!reduced,updated);
    }

    @Test public void fontPreviewAndThemeSelectionAreClickable()throws Exception {
        openDialog("showFontStudio");
        expect("Шрифты · оформление всего приложения");
        expect("Serif · классический");
        screenshot("font-choices");
        tap("Serif · классический");
        expect("Предпросмотр.");
        close();
        openDialog("appearanceDialog");
        expect("Тема оформления");
        tap("Графит · строгая тёмная");
        assertNotNull("Activity did not return from theme recreation",
            device.wait(Until.findObject(By.textContains("Мои переписки")),8000L));
        screenshot("theme-graphite");
    }
}

