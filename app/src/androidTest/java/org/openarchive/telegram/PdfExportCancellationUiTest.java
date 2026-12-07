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
    @Test public void recreatedActivityCannotStartSecondExportWhileFirstIsQueued()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa291_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(context.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File first=File.createTempFile("qa291-first-", ".pdf",folder);
        File second=File.createTempFile("qa291-second-", ".pdf",folder);
        byte[] previous="unchanged synthetic destination".getBytes(StandardCharsets.UTF_8);
        java.util.concurrent.CountDownLatch unblock=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<PdfExportControl> firstControl=new java.util.concurrent.atomic.AtomicReference<>();
        try{
            try(FileOutputStream out=new FileOutputStream(second)){out.write(previous);}
            try(MessageDb db=new MessageDb(context,key)){
                SQLiteDatabase sql=db.getWritableDatabase();
                for(int i=0;i<20;i++)db.stage(sql,"QA","2026-01-01","Lifecycle message "+i,null,"");
                db.publishStaged(sql);
            }
            Uri firstUri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".files",first);
            Uri secondUri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".files",second);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    // Occupy the actual worker so recreation cannot race a very fast export.
                    java.util.concurrent.ExecutorService worker=(java.util.concurrent.ExecutorService)get(a,"pdfWorker");
                    worker.execute(()->{
                        try{unblock.await(60,java.util.concurrent.TimeUnit.SECONDS);}
                        catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
                    });
                    set(a,"pendingPdfKey",key);set(a,"pendingPdfName","QA291");set(a,"pendingPdfMedia",false);
                    a.onActivityResult(118,Activity.RESULT_OK,new Intent().setData(firstUri));
                    firstControl.set((PdfExportControl)get(a,"pdfExportControl"));
                    assertNotNull(firstControl.get());assertSame(firstControl.get(),PdfExportLease.current());
                });
                scenario.recreate();
                scenario.onActivity(a->{
                    assertSame(firstControl.get(),PdfExportLease.current());
                    assertFalse((Boolean)get(a,"pdfExporting"));
                    set(a,"pendingPdfKey",key);set(a,"pendingPdfName","QA291 duplicate");set(a,"pendingPdfMedia",false);
                    a.onActivityResult(118,Activity.RESULT_OK,new Intent().setData(secondUri));
                    assertFalse("New Activity must not start another export",(Boolean)get(a,"pdfExporting"));
                    assertNull(get(a,"pdfProgressDialog"));
                    assertSame(firstControl.get(),PdfExportLease.current());
                });
                unblock.countDown();
                long deadline=SystemClock.uptimeMillis()+30000;
                while(PdfExportLease.current()!=null&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(100);
                assertNull("First worker must release lease after completion",PdfExportLease.current());
                assertArrayEquals(previous,java.nio.file.Files.readAllBytes(second.toPath()));
                try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(first,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
                    android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd)){
                    assertTrue(renderer.getPageCount()>0);
                }
                try(MessageDb db=new MessageDb(context,key)){assertEquals(20,db.totalMessages());}
            }
        }finally{
            unblock.countDown();
            // The old Activity worker is allowed to finish; never free its live lease from the test.
            long deadline=SystemClock.uptimeMillis()+30000;
            while(firstControl.get()!=null&&PdfExportLease.current()==firstControl.get()&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(100);
            first.delete();second.delete();context.deleteDatabase("telegram_"+key+".db");
        }
    }
    @Test public void missingSourceDoesNotRecreateDeletedArchiveOrOverwriteDestination()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa291_missing_"+UUID.randomUUID().toString().replace("-","");
        File source=context.getDatabasePath("telegram_"+key+".db");
        assertFalse(source.exists());
        File folder=new File(context.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File destination=File.createTempFile("qa291-missing-", ".pdf",folder);
        byte[] previous="existing destination".getBytes(StandardCharsets.UTF_8);
        try{
            try(FileOutputStream out=new FileOutputStream(destination)){out.write(previous);}
            Uri uri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".files",destination);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    set(a,"pendingPdfKey",key);set(a,"pendingPdfName","QA291 missing");set(a,"pendingPdfMedia",false);
                    a.onActivityResult(118,Activity.RESULT_OK,new Intent().setData(uri));
                });
                boolean[] finished={false};
                long deadline=SystemClock.uptimeMillis()+30000;
                while(!finished[0]&&SystemClock.uptimeMillis()<deadline){
                    scenario.onActivity(a->finished[0]=!(Boolean)get(a,"pdfExporting"));
                    if(!finished[0])SystemClock.sleep(100);
                }
                assertTrue(finished[0]);assertNull(PdfExportLease.current());assertFalse(source.exists());
                assertArrayEquals(previous,java.nio.file.Files.readAllBytes(destination.toPath()));
            }
        }finally{destination.delete();context.deleteDatabase("telegram_"+key+".db");}
    }
    @Test public void completedExportReplacesLongDestinationAndRenders()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa289_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(context.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File destination=File.createTempFile("qa289-verified-", ".pdf",folder);
        try{
            try(RandomAccessFile original=new RandomAccessFile(destination,"rw")){original.setLength(4L*1024*1024);}
            try(MessageDb db=new MessageDb(context,key)){
                SQLiteDatabase sql=db.getWritableDatabase();
                for(int i=0;i<20;i++)db.stage(sql,"QA","2026-01-01","Verified PDF message "+i,null,"");
                db.publishStaged(sql);
            }
            Uri uri=androidx.core.content.FileProvider.getUriForFile(context,context.getPackageName()+".files",destination);
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{
                    set(a,"pendingPdfKey",key);set(a,"pendingPdfName","QA289");set(a,"pendingPdfMedia",false);
                    a.onActivityResult(118,Activity.RESULT_OK,new Intent().setData(uri));
                    assertNotNull(get(a,"pdfProgressDialog"));
                });
                boolean[] finished={false};
                long deadline=SystemClock.uptimeMillis()+30000;
                while(!finished[0]&&SystemClock.uptimeMillis()<deadline){
                    scenario.onActivity(a->finished[0]=!(Boolean)get(a,"pdfExporting"));
                    if(!finished[0])SystemClock.sleep(100);
                }
                assertTrue("Verified export must settle",finished[0]);
                assertTrue(destination.length()>100&&destination.length()<4L*1024*1024);
                try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(destination,android.os.ParcelFileDescriptor.MODE_READ_ONLY);
                    android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd)){
                    assertTrue(renderer.getPageCount()>0);
                    try(android.graphics.pdf.PdfRenderer.Page page=renderer.openPage(0)){
                        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(page.getWidth(),page.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
                        try{
                            page.render(image,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                            boolean ink=false;
                            for(int y=40;y<image.getHeight()-40&&!ink;y+=3)
                                for(int x=40;x<image.getWidth()-40;x+=3)if(image.getPixel(x,y)!=android.graphics.Color.WHITE){ink=true;break;}
                            assertTrue("Rendered PDF has content",ink);
                        }finally{image.recycle();}
                    }
                }
                try(MessageDb db=new MessageDb(context,key)){assertEquals(20,db.totalMessages());}
            }
        }finally{destination.delete();context.deleteDatabase("telegram_"+key+".db");}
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
