package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.zip.*;
import static org.junit.Assert.*;

public final class ImportCancellationRegressionTest {
    private final Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private static String key(){return UUID.randomUUID().toString().replace("-","");}
    @Test public void cancelledExtractionRemovesPrivateStagingAndDoesNotPoisonNextJob()throws Exception{
        File zip=new File(ctx.getCacheDir(),key()+".zip");
        String cancelledKey=key(),successfulKey=key();
        File parent=new File(ctx.getFilesDir(),"telegram_imports");
        File cancelledRoot=new File(parent,cancelledKey),successfulRoot=new File(parent,successfulKey);
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(zip))){
                out.putNextEntry(new ZipEntry("files/media.bin"));
                byte[] bytes=new byte[128*1024];Random rng=new Random(212);
                for(int i=0;i<64;i++){rng.nextBytes(bytes);out.write(bytes);}out.closeEntry();
                out.putNextEntry(new ZipEntry("messages.html"));
                out.write("<div class='history'><div class='message default'><div class='text'>QA</div></div></div>".getBytes(java.nio.charset.StandardCharsets.UTF_8));out.closeEntry();
            }
            byte[] original=java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(zip.toPath()));
            ImportCancellation token=new ImportCancellation();
            int[] checks={0};
            boolean[] wrote={false};
            try{
                ArchiveFileImport.extract(ctx,Uri.fromFile(zip),"zip",cancelledKey,null,new ArchiveFileImport.Progress(){
                    public void update(String message){}
                    public void checkpoint(){
                        if(++checks[0]>=16&&new File(cancelledRoot,"files/media.bin").length()>0){wrote[0]=true;token.cancel();}
                        token.check();
                    }
                });
                fail("Cancelled extraction returned a chat");
            }catch(CancellationException expected){}
            assertTrue("Exercise cancellation after actual output, not merely before work",wrote[0]);
            assertFalse("No cancelled extraction may remain",cancelledRoot.exists());
            assertArrayEquals(original,java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(zip.toPath())));
            File result=ArchiveFileImport.extract(ctx,Uri.fromFile(zip),"zip",successfulKey,null,p->{});
            assertEquals(8L*1024*1024,new File(result,"files/media.bin").length());
        }finally{
            ArchiveFileImport.deleteTree(cancelledRoot);ArchiveFileImport.deleteTree(successfulRoot);zip.delete();
        }
    }
    @Test public void cancelledHtmlIndexNeverPublishesPartialReplacement()throws Exception{
        String key=key();File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try{
            android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"Old","2026-01-01","ORIGINAL",null,"");db.publishStaged(sql);
            try(Writer out=new OutputStreamWriter(new FileOutputStream(new File(folder,"messages.html")),java.nio.charset.StandardCharsets.UTF_8)){
                out.write("<div class='history'>");
                for(int i=1;i<=2000;i++)out.write("<div class='message default' id='message"+i+"'><div class='body'><div class='from_name'>New</div><div class='text'>NEW "+i+"</div></div></div>");
                out.write("</div>");
            }
            ImportCancellation token=new ImportCancellation();int[] checks={0};
            try{
                TelegramImporter.importFiles(ctx.getContentResolver(),new DocumentFolder(ctx.getContentResolver(),folder),db,new TelegramImporter.Progress(){
                    public void post(String message){}
                    public void checkpoint(){if(++checks[0]>=200)token.cancel();token.check();}
                });
                fail("Cancelled importer must not publish");
            }catch(CancellationException expected){}
            assertEquals(1,db.totalMessages());
            assertEquals("ORIGINAL",db.page(0,1,"",false,"",false,false).get(0).body);
            assertTrue(checks[0]>=200);
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(folder);}
    }
}
