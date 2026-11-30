package org.openarchive.telegram;

import android.app.AlertDialog;
import android.app.Instrumentation;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** App-owned choice menus must not fall back to platform-grey AlertDialog ListViews. */
@RunWith(AndroidJUnit4.class)
public final class FontDialogMenuRegressionTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
    private final UiDevice device=UiDevice.getInstance(instrumentation);

    @Test public void actionMenuUsesRoundedRowsAndDispatchesSelection(){
        AtomicInteger selected=new AtomicInteger(-1);
        AtomicReference<AlertDialog> shown=new AtomicReference<>();
        instrumentation.runOnMainSync(()->{
            AlertDialog dialog=new FontDialog.Builder(rule.getActivity()).setTitle("Меню приложения")
                .setItems(new String[]{"Открыть источник","Скопировать ссылку"},(d,index)->selected.set(index)).show();
            assertNull("Native Android ListView must be replaced by app rows",dialog.getListView());
            shown.set(dialog);
        });
        UiObject2 option=device.wait(Until.findObject(By.text("Скопировать ссылку")),5000);
        assertNotNull("Custom action row missing",option);option.click();
        instrumentation.waitForIdleSync();
        assertEquals(1,selected.get());assertFalse("Action menu must dismiss after selection",shown.get().isShowing());
    }

    @Test public void singleChoiceKeepsSelectionCallbackAndCanDismiss(){
        AtomicInteger selected=new AtomicInteger(-1);
        AtomicReference<AlertDialog> shown=new AtomicReference<>();
        instrumentation.runOnMainSync(()->{
            AlertDialog dialog=new FontDialog.Builder(rule.getActivity()).setTitle("Режим")
                .setSingleChoiceItems(new String[]{"Обычный","Компактный"},0,(d,index)->{selected.set(index);d.dismiss();}).show();
            assertNull("Single-choice menu must use app rows",dialog.getListView());shown.set(dialog);
        });
        UiObject2 option=device.wait(Until.findObject(By.text("Компактный")),5000);
        assertNotNull(option);option.click();instrumentation.waitForIdleSync();
        assertEquals(1,selected.get());assertFalse(shown.get().isShowing());
    }

    @Test public void multiChoiceUsesTintedAppCheckboxesAndUpdatesCallerArray(){
        boolean[] checked={false,false};AtomicInteger callbacks=new AtomicInteger();
        AtomicReference<AlertDialog> shown=new AtomicReference<>();
        instrumentation.runOnMainSync(()->{
            AlertDialog dialog=new FontDialog.Builder(rule.getActivity()).setTitle("Фильтры")
                .setMultiChoiceItems(new String[]{"Фотографии","Видео"},checked,(d,index,value)->callbacks.incrementAndGet())
                .setPositiveButton("Готово",null).show();
            assertNull("Multi-choice menu must use app rows",dialog.getListView());shown.set(dialog);
        });
        UiObject2 option=device.wait(Until.findObject(By.text("Фотографии")),5000);
        assertNotNull(option);option.click();instrumentation.waitForIdleSync();
        assertTrue("Caller selection array must be updated",checked[0]);
        assertEquals(1,callbacks.get());
        instrumentation.runOnMainSync(()->shown.get().dismiss());
    }
}
