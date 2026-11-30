package org.openarchive.telegram;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class AnalystBackgroundSearchUiTest {
    private static void capture(Context ctx,UiDevice device,String stage)throws Exception{
        java.io.File dump=new java.io.File(ctx.getCacheDir(),"background-ui-"+stage+".xml");
        try{
            device.dumpWindowHierarchy(dump);
            android.util.Log.w("AnalystJob","failure stage="+stage+" package="+device.getCurrentPackageName()+" hierarchy="+
                new String(java.nio.file.Files.readAllBytes(dump.toPath()),java.nio.charset.StandardCharsets.UTF_8));
        }finally{dump.delete();}
    }
    private static void tapStable(Context ctx,UiDevice device,BySelector selector,String stage)throws Exception{
        long deadline=android.os.SystemClock.uptimeMillis()+15000;
        android.graphics.Rect previous=null;
        while(android.os.SystemClock.uptimeMillis()<deadline){
            try{
                UiObject2 node=device.findObject(selector);
                if(node!=null&&node.isEnabled()){
                    android.graphics.Rect bounds=node.getVisibleBounds();
                    if(!bounds.isEmpty()&&bounds.equals(previous)){
                        assertTrue("Tap not dispatched: "+stage,device.click(bounds.centerX(),bounds.centerY()));
                        return;
                    }
                    previous=bounds;
                }else previous=null;
            }catch(StaleObjectException changed){previous=null;}
            android.os.SystemClock.sleep(150);
        }
        capture(ctx,device,stage);
        fail("No stable visible control: "+stage);
    }
    @Test public void packagedManifestDeclaresAnalystServiceAndPermissions()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        android.content.pm.PackageManager pm=ctx.getPackageManager();
        android.content.pm.ServiceInfo svc=pm.getServiceInfo(new ComponentName(ctx,AnalystBackgroundService.class),0);
        assertFalse("Private analyst service must not be exported",svc.exported);
        assertTrue(svc.enabled);
        assertEquals(ctx.getPackageName()+":analyst",svc.processName);
        if(android.os.Build.VERSION.SDK_INT>=29)assertTrue((svc.getForegroundServiceType()&android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)!=0);
        String[] permissions=pm.getPackageInfo(ctx.getPackageName(),android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions;
        assertNotNull(permissions);
        java.util.List<String> declared=java.util.Arrays.asList(permissions);
        for(String permission:new String[]{"android.permission.FOREGROUND_SERVICE","android.permission.FOREGROUND_SERVICE_DATA_SYNC","android.permission.WAKE_LOCK","android.permission.POST_NOTIFICATIONS"})
            assertTrue("Missing manifest permission: "+permission,declared.contains(permission));
    }
    @Test public void backgroundSearchSurvivesLeavingAnalyst()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_bg_"+java.util.UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"Анна","2026-01-01 10:00","Встреча в 17:45",null,"");
            db.publishStaged(sql);db.close();
            Intent intent=new Intent(ctx,DeepAnalystActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("archive",key).putExtra("question","Встреча");
            ctx.startActivity(intent);
            UiObject2 title=device.wait(Until.findObject(By.text("Глубокий анализ")),15000);
            assertNotNull("Fresh analyst activity must replace any previous test screen",title);
            // Wait for the asynchronous scope calculation, not merely the first accessibility node.
            UiObject2 scope=device.wait(Until.findObject(By.textStartsWith("Текст переписки:")),15000);
            if(scope==null)capture(ctx,device,"scope");
            assertNotNull("Archive scope not ready",scope);
            tapStable(ctx,device,By.text("Работать в фоне  ›"),"open-menu");
            UiObject2 search=device.wait(Until.findObject(By.text("Найти сообщения")),10000);
            if(search==null)capture(ctx,device,"search-menu");
            assertNotNull("Background search missing",search);
            tapStable(ctx,device,By.text("Найти сообщения"),"start-search");
            // Android 13+ may ask for notification permission. The job must not depend on granting it.
            UiObject2 allow=device.wait(Until.findObject(By.res("com.android.permissioncontroller:id/permission_allow_button")),2500);
            if(allow!=null)allow.click();
            // Verify service submission was accepted before leaving; this must not
            // wait for completion, since the purpose is to test background execution.
            UiObject2 accepted=device.wait(Until.findObject(By.textContains("Фоновая задача")),5000);
            if(accepted==null)capture(ctx,device,"start-ack");
            assertNotNull("No background job acknowledgement",accepted);
            device.pressBack();device.pressHome();Thread.sleep(1200);
            ctx.startActivity(intent);
            UiObject2 result=device.wait(Until.findObject(By.textContains("Найденные сообщения · без нейросети")),20000);
            if(result==null){
                // Synthetic fixture only: capture visible tree and activity state for diagnosis.
                java.io.File dump=new java.io.File(ctx.getCacheDir(),"background-ui.xml");
                device.dumpWindowHierarchy(dump);
                android.util.Log.w("AnalystJob","failure package="+device.getCurrentPackageName()+" hierarchy="+new String(java.nio.file.Files.readAllBytes(dump.toPath()),java.nio.charset.StandardCharsets.UTF_8));
                dump.delete();
            }
            assertNotNull("Background result did not return",result);
            assertNotNull("Source must be available",device.wait(Until.findObject(By.textContains("Встреча в 17:45")),10000));
        }finally{device.pressBack();db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
}
