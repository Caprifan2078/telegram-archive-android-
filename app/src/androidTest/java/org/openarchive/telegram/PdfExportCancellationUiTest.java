package org.openarchive.telegram;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.Button;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import static org.junit.Assert.*;

/** Real export progress button and a synthetic pre-existing FileProvider destination. */
public final class PdfExportCancellationUiTest {
    private static Field field(String name){
        try{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
        catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void set(MainActivity activity,String name,Object value){
        try{field(name).set(activity,value);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static Object get(MainActivity activity,String name){
        try{return field(name).get(activity);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    @Test public void actualCancelButtonPreservesExistingDestinationAndSource()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa286_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(context.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File destination=File.createTempFile("qa286-cancel-", ".pdf",folder);
        byte[] previous="synthetic existing destination, must not be overwritten".getBytes(StandardCharsets.UTF_8);
        try{
            try(FileOutputStream out=new FileOutputStream(destination)){out.write(previous);}
            try(MessageDb db=new MessageDb(context,key)){
                SQLiteDatabase sql=db.getWritableDatabase();
                StringBuilder body=new StringBuilder();
                for(int line=0;line<80;line++)body.append("Synthetic long message for PDF cancellation.\n");
                sql.beginTransaction();
                try{
                    for(int i=0;i<500;i++)db.stage(sql,"QA","2026-01-01","Message "+i+"\n"+body,null,"");
                    sql.setTransactionSuccessful();
                }finally{sql.endTransaction();}
                db.publishStaged(sql);
            }
            Uri uri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".files",destination);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    set(a,"pendingPdfKey",key);set(a,"pendingPdfName","QA286");set(a,"pendingPdfMedia",false);
                    // Simulate only the picker return; production code creates the dialog and runs the export.
                    a.onActivityResult(118,Activity.RESULT_OK,new Intent().setData(uri));
                    ProgressDialog progress=(ProgressDialog)get(a,"pdfProgressDialog");
                    assertNotNull(progress);assertTrue(progress.isShowing());
                    Button cancel=progress.getButton(DialogInterface.BUTTON_NEUTRAL);
                    assertNotNull(cancel);assertEquals("Отменить",cancel.getText().toString());
                    assertTrue(cancel.isEnabled());assertTrue(cancel.performClick());
                    PdfExportControl control=(PdfExportControl)get(a,"pdfExportControl");
                    assertNotNull(control);assertTrue(control.isCancelled());
                    assertFalse(cancel.isEnabled());
                });
                boolean[] finished={false};
                long deadline=SystemClock.uptimeMillis()+30000;
                while(!finished[0]&&SystemClock.uptimeMillis()<deadline){
                    scenario.onActivity(a->finished[0]=!(Boolean)get(a,"pdfExporting"));
                    if(!finished[0])SystemClock.sleep(100);
                }
                assertTrue("Cancelled export must settle",finished[0]);
                assertArrayEquals(previous,java.nio.file.Files.readAllBytes(destination.toPath()));
                try(MessageDb db=new MessageDb(context,key)){assertEquals(500,db.totalMessages());}
            }
        }finally{destination.delete();context.deleteDatabase("telegram_"+key+".db");}
    }
}
