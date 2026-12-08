package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import static org.junit.Assert.*;

/** Synthetic picture only; always removes the test item from the user's media library. */
@RunWith(AndroidJUnit4.class)
public class MediaSaveIntegrationTest {
    @Test public void galleryImageCopyIsByteIdentical() throws Exception {
        if(Build.VERSION.SDK_INT<29)return; // Android 8–9 use user-selected SAF destination.
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File source=new File(ctx.getCacheDir(),"ta-save-test-"+System.nanoTime()+".png");
        MediaSaver.Result saved=null;
        try {
            try(InputStream in=InstrumentationRegistry.getInstrumentation().getContext().getAssets().open("photo.png");
                FileOutputStream out=new FileOutputStream(source)){
                byte[] block=new byte[8192];int n;
                while((n=in.read(block))!=-1)out.write(block,0,n);
            }
            byte[] expected=java.nio.file.Files.readAllBytes(source.toPath());
            MediaSavePolicy.Spec spec=MediaSavePolicy.plan(source.getName(),"image",false);
            saved=MediaSaver.saveToLibrary(ctx,Uri.fromFile(source),spec);
            assertEquals(expected.length,saved.bytes);
            ByteArrayOutputStream actual=new ByteArrayOutputStream();
            try(InputStream input=ctx.getContentResolver().openInputStream(saved.uri)){
                assertNotNull(input);byte[] block=new byte[8192];int n;
                while((n=input.read(block))!=-1)actual.write(block,0,n);
            }
            assertArrayEquals(expected,actual.toByteArray());
        }finally {
            if(saved!=null)ctx.getContentResolver().delete(saved.uri,null,null);
            source.delete();
        }
    }
    @Test public void missingSourceDoesNotKeepOrphanMedia() throws Exception {
        if(Build.VERSION.SDK_INT<29)return;
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        MediaSavePolicy.Spec spec=MediaSavePolicy.plan("missing.png","image",false);
        try {
            MediaSaver.saveToLibrary(ctx,Uri.fromFile(new File(ctx.getCacheDir(),"does-not-exist.png")),spec);
            fail("Missing media should fail");
        }catch(java.io.IOException expected){assertNotNull(expected.getMessage());}
    }

    @Test public void identicalSourceAndDestinationCannotTruncateOriginal()throws Exception {
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File source=File.createTempFile("ta-original-",".bin",ctx.getCacheDir());
        byte[] expected={1,2,3,4,5,6};
        try{
            java.nio.file.Files.write(source.toPath(),expected);
            Uri original=Uri.fromFile(source);
            try{MediaSaver.copy(ctx,original,original);fail("Same URI must be rejected");}
            catch(MediaSaver.SameSourceException good){}
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
            Uri alias=Uri.fromFile(new File(source.getParentFile(),"./"+source.getName()));
            try{MediaSaver.copy(ctx,original,alias);fail("Canonical alias must be rejected");}
            catch(MediaSaver.SameSourceException good){}
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
        }finally{source.delete();}
    }

    @Test public void sharedBufferPreservesBytesAndCancelledCopyLeavesDestinationUntouched()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File source=File.createTempFile("ta-copy-",".bin",ctx.getCacheDir()),destination=File.createTempFile("ta-target-",".bin",ctx.getCacheDir());
        try{
            byte[] expected=new byte[512*1024+17];new java.util.Random(1234).nextBytes(expected);
            java.nio.file.Files.write(source.toPath(),expected);
            byte[] old={4,5,6};java.nio.file.Files.write(destination.toPath(),old);
            java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean(true);
            byte[] buffer=new byte[128*1024];
            try{MediaSaver.copy(ctx,Uri.fromFile(source),Uri.fromFile(destination),buffer,cancel);fail("Cancelled copy opened destination");}
            catch(java.io.InterruptedIOException good){}
            assertArrayEquals(old,java.nio.file.Files.readAllBytes(destination.toPath()));
            cancel.set(false);
            assertEquals(expected.length,MediaSaver.copy(ctx,Uri.fromFile(source),Uri.fromFile(destination),buffer,cancel));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(destination.toPath()));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
        }finally{source.delete();destination.delete();}
    }

    @Test public void emptyOrMissingSourceDoesNotOpenExistingPickerDocument()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File folder=new File(ctx.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File empty=File.createTempFile("ta-empty-",".bin",ctx.getCacheDir());
        File absent=File.createTempFile("ta-absent-",".bin",ctx.getCacheDir());
        File destination=File.createTempFile("ta-picker-",".bin",folder);
        byte[] old={7,1,3,5,9};
        try{
            assertTrue(absent.delete());
            java.nio.file.Files.write(destination.toPath(),old);
            Uri target=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",destination);
            assertEquals(0,MediaSaver.copy(ctx,Uri.fromFile(empty),target));
            assertArrayEquals(old,java.nio.file.Files.readAllBytes(destination.toPath()));
            try{MediaSaver.copy(ctx,Uri.fromFile(absent),target);fail("Missing media must fail");}
            catch(java.io.IOException expected){}
            assertArrayEquals(old,java.nio.file.Files.readAllBytes(destination.toPath()));
            assertTrue(destination.isFile());
        }finally{empty.delete();absent.delete();destination.delete();}
    }

    @Test public void pickerReplacementTruncatesOldSuffixAndKeepsSource()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File folder=new File(ctx.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File source=File.createTempFile("ta-small-",".bin",ctx.getCacheDir());
        File destination=File.createTempFile("ta-old-",".bin",folder);
        byte[] expected=new byte[128*1024+17];new java.util.Random(336).nextBytes(expected);
        try{
            java.nio.file.Files.write(source.toPath(),expected);
            try(java.io.RandomAccessFile old=new java.io.RandomAccessFile(destination,"rw")){old.setLength(1024*1024);}
            Uri target=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",destination);
            assertEquals(expected.length,MediaSaver.copy(ctx,Uri.fromFile(source),target));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(destination.toPath()));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
        }finally{source.delete();destination.delete();}
    }

    @Test public void mixedUriAliasesAndDistinctProviderUrisCannotTruncateOriginal()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File folder=new File(ctx.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File source=File.createTempFile("ta-alias-",".bin",folder);
        byte[] expected=new byte[512*1024+17];new java.util.Random(339).nextBytes(expected);
        try{
            java.nio.file.Files.write(source.toPath(),expected);
            Uri local=Uri.fromFile(source);
            Uri provider=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",source);
            Uri other=provider.buildUpon().appendQueryParameter("qa-alias","1").build();
            assertNotEquals(local,provider);assertNotEquals(provider,other);
            android.system.StructStat original=android.system.Os.stat(source.getAbsolutePath());
            for(Uri uri:new Uri[]{provider,other}){
                try(android.os.ParcelFileDescriptor fd=ctx.getContentResolver().openFileDescriptor(uri,"r")){
                    assertNotNull(fd);
                    android.system.StructStat stat=android.system.Os.fstat(fd.getFileDescriptor());
                    assertTrue(android.system.OsConstants.S_ISREG(stat.st_mode));
                    assertEquals(original.st_dev,stat.st_dev);assertEquals(original.st_ino,stat.st_ino);
                }
            }
            for(Uri[] pair:new Uri[][]{{local,provider},{provider,local},{provider,other},{other,provider}}){
                // First prove the guard itself, before invoking the real copy.
                try{MediaSaver.requireDistinct(ctx,pair[0],pair[1]);fail("Aliased backing file must be rejected");}
                catch(MediaSaver.SameSourceException good){}
                try{MediaSaver.copy(ctx,pair[0],pair[1]);fail("Aliased copy must never open output");}
                catch(MediaSaver.SameSourceException good){}
                assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
            }
        }finally{source.delete();}
    }

    @Test public void distinctRegularProviderFilesStillCopyExactly()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File folder=new File(ctx.getFilesDir(),"telegram_imports");
        assertTrue(folder.isDirectory()||folder.mkdirs());
        File source=File.createTempFile("ta-provider-source-",".bin",folder);
        File destination=File.createTempFile("ta-provider-target-",".bin",folder);
        byte[] expected=new byte[384*1024+29];new java.util.Random(340).nextBytes(expected);
        try{
            java.nio.file.Files.write(source.toPath(),expected);
            try(java.io.RandomAccessFile old=new java.io.RandomAccessFile(destination,"rw")){old.setLength(1024*1024);}
            Uri from=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",source);
            Uri to=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.getPackageName()+".files",destination);
            assertNotEquals(from,to);
            MediaSaver.requireDistinct(ctx,from,to);
            assertEquals(expected.length,MediaSaver.copy(ctx,from,to));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(source.toPath()));
            assertArrayEquals(expected,java.nio.file.Files.readAllBytes(destination.toPath()));
        }finally{source.delete();destination.delete();}
    }
}
