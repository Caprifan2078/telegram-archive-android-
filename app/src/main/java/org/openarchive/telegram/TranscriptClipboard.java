package org.openarchive.telegram;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;

/** One deliberate user action; no automatic clipboard writes. */
final class TranscriptClipboard {
    static boolean copy(Context context,String text){
        if(text==null||text.trim().isEmpty())return false;
        ClipboardManager clipboard=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
        if(clipboard==null)return false;
        ClipData data=ClipData.newPlainText("Расшифровка",text);
        if(Build.VERSION.SDK_INT>=24){
            PersistableBundle extras=new PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);
            data.getDescription().setExtras(extras);
        }
        try{clipboard.setPrimaryClip(data);return true;}
        catch(RuntimeException denied){return false;}
    }
    private TranscriptClipboard(){}
}
