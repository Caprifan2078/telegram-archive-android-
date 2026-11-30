package org.openarchive.telegram;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

/** Exercises the real separate-process production screen, native model and local files. */
public class RealAnalystEndToEndUiTest {
    private UiObject2 require(UiDevice device,BySelector selector,long wait,String message){
        UiObject2 result=device.wait(Until.findObject(selector),wait);
        assertNotNull(message,result);
        return result;
    }
    @Test public void installedGemmaAnswersThroughActualButtonsAndAnalyzesPhoto()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        String key="native_ui_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        File model=AnalystModelCatalog.file(ctx.getNoBackupFilesDir(),10);
        AnalystModelCatalog.Model spec=AnalystModelCatalog.MODELS[10];
        File photo=File.createTempFile("synthetic-ui-photo",".png",ctx.getCacheDir());
        boolean existed=model.exists();
        android.content.SharedPreferences prefs=ctx.getSharedPreferences("analyst_model_selection",Context.MODE_PRIVATE);
        java.util.Map<String,?> old=prefs.getAll();
        try{
            if(!existed)AnalystModelDownload.fetch(spec,model,new AtomicBoolean(),n->{});
            assertTrue("Installed weights must match pinned digest",AnalystModelDownload.matches(model,spec.size,spec.sha,new AtomicBoolean()));
            assertTrue(prefs.edit().putString("selected_key",spec.key).putBoolean("auto_model",false).commit());
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"Аня","2026-02-01 10:00","Давай завтра встретимся.",null,"");
            long source=db.stage(sql,"Борис","2026-02-01 10:02","Договорились, встреча в 17:45.",null,"");
            db.stage(sql,"Аня","2026-02-01 10:03","Хорошо, до встречи.",null,"");
            db.publishStaged(sql);db.close();
            Intent base=new Intent(ctx,DeepAnalystActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("archive",key).putExtra("question","Во сколько назначили встречу? Укажи время цифрами и номер источника.");
            ctx.startActivity(base);
            require(device,By.text("Спросить ИИ"),20000,"Actual model action missing").click();
            UiObject2 title=require(device,By.text("Ответ модели · сверены номера цитат"),180000,"Native UI answer did not pass citation check");
            assertTrue(title.getVisibleBounds().height()>0);
            UiObject2 answer=require(device,By.textContains("[#"+source+"]"),10000,"Expected actual native citation missing");
            assertTrue("Incorrect actual model answer: "+answer.getText(),answer.getText().contains("17:45"));
            android.util.Log.i("NativeUiQA","Text answer passed via real UI");
            device.pressBack();
            device.wait(Until.gone(By.text("Глубокий анализ")),10000);
            Bitmap image=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
            try{image.eraseColor(Color.RED);try(FileOutputStream out=new FileOutputStream(photo)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));}}finally{image.recycle();}
            Intent visual=new Intent(base).putExtra("vision_uri",Uri.fromFile(photo).toString())
                .putExtra("vision_video",false).putExtra("question","Какого цвета это изображение? Ответь одним словом.");
            ctx.startActivity(visual);
            UiObject2 action=require(device,By.text("Фото и видео · Gemma · экспериментально"),20000,"Visual action missing");
            action.click();
            require(device,By.text("Описание медиа · экспериментально"),180000,"Real visual UI answer did not return");
            require(device,By.textContains("красн"),10000,"Visual native output did not identify red");
            android.util.Log.i("NativeUiQA","Visual answer passed via real UI");
            MessageDb check=new MessageDb(ctx,key);
            try{assertEquals("Native UI must not modify synthetic archive",3,check.totalMessages());}finally{check.close();}
        }finally{
            device.pressBack();device.wait(Until.gone(By.text("Глубокий анализ")),10000);
            if(!existed)model.delete();
            photo.delete();db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));
            android.content.SharedPreferences.Editor edit=prefs.edit().clear();
            for(java.util.Map.Entry<String,?> e:old.entrySet()){
                Object v=e.getValue();if(v instanceof String)edit.putString(e.getKey(),(String)v);
                else if(v instanceof Boolean)edit.putBoolean(e.getKey(),(Boolean)v);
                else if(v instanceof Integer)edit.putInt(e.getKey(),(Integer)v);
                else if(v instanceof Long)edit.putLong(e.getKey(),(Long)v);
                else if(v instanceof Float)edit.putFloat(e.getKey(),(Float)v);
                else if(v instanceof java.util.Set)edit.putStringSet(e.getKey(),(java.util.Set<String>)v);
            }
            edit.commit();
        }
    }
}
