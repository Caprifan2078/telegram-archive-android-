package org.openarchive.telegram;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import java.io.IOException;

/** Shared recognition admission policy for inline and advanced speech paths.
 * Check before an automatic download and again after it. Install-only remains available.
 */
final class SpeechPreflight {
    static String rejection(SpeechModelFiles.Spec spec, long available, boolean lowMemory, boolean overheated) {
        if (overheated) return "Телефон перегрет. Дай ему остыть перед распознаванием.";
        if (!SpeechModelFiles.hasEnoughMemory(spec, available, lowMemory)) {
            long required=SpeechModelFiles.minimumMemoryBytes(spec)/SpeechModelFiles.MIB;
            return "Недостаточно свободной памяти для "+spec.label+" (нужно от "+required+
                " МиБ доступной ОЗУ). Закрой другие приложения или выбери более лёгкую модель.";
        }
        return null;
    }

    static void require(Context context, SpeechModelFiles.Spec spec) throws IOException {
        boolean overheated=false;
        if(Build.VERSION.SDK_INT>=29){
            PowerManager power=(PowerManager)context.getSystemService(Context.POWER_SERVICE);
            overheated=power!=null&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE;
        }
        ActivityManager manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
        if(manager==null) throw new IOException("Не удалось проверить доступную память телефона.");
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        manager.getMemoryInfo(info);
        String error=rejection(spec,info.availMem,info.lowMemory,overheated);
        if(error!=null)throw new IOException(error);
    }

    private SpeechPreflight(){}
}
