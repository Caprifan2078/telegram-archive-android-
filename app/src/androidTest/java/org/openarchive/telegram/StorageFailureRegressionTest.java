package org.openarchive.telegram;

import android.content.Context;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class StorageFailureRegressionTest {
    private final Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
    private static String key(){return UUID.randomUUID().toString().replace("-","");}
    @Test public void rejectedReimportDiscardsOnlyStaging()throws Exception{
        String key=key();File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb source=new MessageDb(ctx,key);
        try{
            SQLiteDatabase db=source.getWritableDatabase();
            long id=source.stage(db,"Original","2026-01-01","Keep me",null,"");
            source.publishStaged(db);source.toggleFavorite(id);
            try(FileOutputStream out=new FileOutputStream(new File(folder,"messages.html"))){
                out.write(("<div class='history'><div class='message default' id='message1'><div class='body'><div class='from_name'>Changed</div><div class='text'>Reject me</div></div></div></div>").getBytes("UTF-8"));
            }
            try{TelegramImporter.importFiles(ctx.getContentResolver(),new DocumentFolder(ctx.getContentResolver(),folder),source,msg->{});fail("unsafe reimport accepted");}
            catch(IllegalStateException expected){}
            assertEquals(1,source.totalMessages());
            assertEquals(1,source.count("",false,"",false,true));
            for(String table:new String[]{"staged_messages","staged_attachments","staged_telegram_ids","staged_reply_ids"})
                assertEquals(table,0,DatabaseUtils.queryNumEntries(db,table));
        }finally{source.close();ctx.deleteDatabase("telegram_"+key+".db");ArchiveFileImport.deleteTree(folder);}
    }
    @Test public void zipDirectoryPayloadIsRejectedAndCleaned()throws Exception{
        String key=key();File zip=File.createTempFile("dir-payload-",".zip",ctx.getCacheDir());
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(zip))){
                out.putNextEntry(new ZipEntry("hidden/"));out.write(new byte[64]);out.closeEntry();
                out.putNextEntry(new ZipEntry("messages.html"));out.write("test".getBytes("UTF-8"));out.closeEntry();
            }
            try{ArchiveFileImport.extract(ctx,Uri.fromFile(zip),"zip",key,msg->{});fail("directory payload accepted");}
            catch(IOException expected){assertTrue(expected.getMessage().contains("содержит данные"));}
            assertFalse(new File(new File(ctx.getFilesDir(),"telegram_imports"),key).exists());
        }finally{zip.delete();ArchiveFileImport.deleteTree(new File(new File(ctx.getFilesDir(),"telegram_imports"),key));}
    }
    @Test public void budgetRejectsDeepPathsAndLowSpace()throws Exception{
        ArchiveFileImport.Budget budget=new ArchiveFileImport.Budget(new File("."){
            @Override public long getUsableSpace(){return 1024;}
        });
        try{budget.add(1,1);fail("low space accepted");}catch(IOException expected){}
        assertEquals(0,budget.total);
        StringBuilder path=new StringBuilder();for(int i=0;i<65;i++)path.append("a/");
        try{budget.next(path+"x");fail("deep path accepted");}catch(IOException expected){}
    }
    @Test public void rollbackDoesNotFollowSymlinks()throws Exception{
        File root=new File(ctx.getCacheDir(),"rollback-"+key()),outside=new File(ctx.getCacheDir(),"outside-"+key());
        assertTrue(root.mkdirs());assertTrue(outside.mkdirs());
        File survivor=new File(outside,"keep");assertTrue(survivor.createNewFile());
        try{
            java.nio.file.Files.createSymbolicLink(new File(root,"link").toPath(),outside.toPath());
            ArchiveFileImport.deleteTree(root);
            assertTrue(survivor.isFile());assertFalse(root.exists());
        }finally{ArchiveFileImport.deleteTree(root);ArchiveFileImport.deleteTree(outside);}
    }
}
