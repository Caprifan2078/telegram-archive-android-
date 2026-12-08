package org.openarchive.telegram;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;

/** Streaming user-initiated copy. Never modifies the Telegram export source. */
final class MediaSaver {
    static final class Result {
        final Uri uri;
        final long bytes;
        Result(Uri uri,long bytes){this.uri=uri;this.bytes=bytes;}
    }
    private MediaSaver(){ }
    /** Separate from write failures: callers must never delete an aliased original. */
    static final class SameSourceException extends IOException {
        SameSourceException(){super("Нельзя сохранять поверх исходного файла");}
    }
    static void requireDistinct(Context context,Uri source,Uri destination)throws IOException{
        requireDistinct(context,source,destination,true);
    }
    private static void requireDistinct(Context context,Uri source,Uri destination,boolean checkBackingFile)throws IOException{
        if(source==null||destination==null)throw new IOException("Не выбран файл");
        if(source.equals(destination))throw new SameSourceException();
        if("file".equals(source.getScheme())&&"file".equals(destination.getScheme())){
            java.io.File a=new java.io.File(source.getPath()).getCanonicalFile();
            java.io.File b=new java.io.File(destination.getPath()).getCanonicalFile();
            if(a.equals(b)||(a.exists()&&b.exists()&&java.nio.file.Files.isSameFile(a.toPath(),b.toPath())))
                throw new SameSourceException();
            return;
        }
        if("content".equals(source.getScheme())&&"content".equals(destination.getScheme())&&
            java.util.Objects.equals(source.getAuthority(),destination.getAuthority())){
            try{
                if(DocumentsContract.isDocumentUri(context,source)&&DocumentsContract.isDocumentUri(context,destination)&&
                    DocumentsContract.getDocumentId(source).equals(DocumentsContract.getDocumentId(destination)))
                    throw new SameSourceException();
            }catch(IllegalArgumentException ignored){/* not a document URI */}
        }
        // FileProvider and other local providers may expose the very same file
        // through a different authority, encoded path, or scheme. Compare the
        // regular file identity before opening any output stream, not the text
        // of the URI. Pipes and write-only/opaque providers cannot be proved.
        if(checkBackingFile){
            StructStat a=regularFileIdentity(context,source);
            if(a!=null){
                StructStat b=regularFileIdentity(context,destination);
                if(b!=null&&a.st_dev==b.st_dev&&a.st_ino==b.st_ino)
                    throw new SameSourceException();
            }
        }
    }
    private static StructStat regularFileIdentity(Context context,Uri uri){
        try{
            StructStat stat;
            if("file".equals(uri.getScheme())){
                String path=uri.getPath();
                if(path==null)return null;
                stat=Os.stat(path);
            }else if("content".equals(uri.getScheme())){
                try(ParcelFileDescriptor fd=context.getContentResolver().openFileDescriptor(uri,"r")){
                    if(fd==null)return null;
                    stat=Os.fstat(fd.getFileDescriptor());
                }
            }else return null;
            return OsConstants.S_ISREG(stat.st_mode)&&stat.st_ino!=0?stat:null;
        }catch(ErrnoException|IOException|RuntimeException unavailable){
            // Preserve valid write-only/streaming provider exports; this is a
            // best-effort identity check, not an atomic provider guarantee.
            return null;
        }
    }
    static Result saveToLibrary(Context context, Uri source, MediaSavePolicy.Spec spec) throws IOException {
        return saveToLibrary(context,source,spec,new byte[128*1024],null);
    }
    static Result saveToLibrary(Context context, Uri source, MediaSavePolicy.Spec spec,byte[] buffer,java.util.concurrent.atomic.AtomicBoolean cancel) throws IOException {
        if(Build.VERSION.SDK_INT<29)throw new IOException("На Android 8–9 выберите папку через системное окно");
        ContentResolver resolver=context.getContentResolver();
        Uri collection;
        String relative;
        switch(spec.destination) {
            case PICTURES:
                collection=MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                relative=Environment.DIRECTORY_PICTURES+"/Telegram Archive";break;
            case MOVIES:
                collection=MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
                relative=Environment.DIRECTORY_MOVIES+"/Telegram Archive";break;
            case MUSIC:
                collection=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
                relative=Environment.DIRECTORY_MUSIC+"/Telegram Archive";break;
            default:
                collection=MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                relative=Environment.DIRECTORY_DOWNLOADS+"/Telegram Archive";break;
        }
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,"TA_"+System.currentTimeMillis()+"_"+spec.filename);
        values.put(MediaStore.MediaColumns.MIME_TYPE,spec.mime);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,relative);
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri destination=resolver.insert(collection,values);
        if(destination==null)throw new IOException("Android не смог создать файл в медиатеке");
        boolean finished=false;
        try {
            // This MediaStore row was just inserted by us. Retain the URI
            // alias check but avoid a redundant provider open for every item.
            long bytes=copy(context,source,destination,buffer,cancel,false);
            if(bytes==0)throw new IOException("Исходный файл пуст");
            ContentValues publish=new ContentValues();publish.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(resolver.update(destination,publish,null,null)!=1)throw new IOException("Android не подтвердил сохранение файла");
            finished=true;
            return new Result(destination,bytes);
        } catch(SameSourceException alias) {
            finished=true; // Do not remove the original on an unexpected alias.
            throw alias;
        } finally {
            if(!finished)try{resolver.delete(destination,null,null);}catch(Exception ignored){}
        }
    }
    static long copy(Context context,Uri source,Uri destination) throws IOException {
        return copy(context,source,destination,new byte[128*1024],null);
    }
    static long copy(Context context,Uri source,Uri destination,byte[] buffer,java.util.concurrent.atomic.AtomicBoolean cancel) throws IOException {
        return copy(context,source,destination,buffer,cancel,true);
    }
    private static long copy(Context context,Uri source,Uri destination,byte[] buffer,java.util.concurrent.atomic.AtomicBoolean cancel,boolean checkBackingFile) throws IOException {
        if(buffer==null||buffer.length==0)throw new IllegalArgumentException("Empty copy buffer");
        MediaCopyStream.check(cancel);
        requireDistinct(context,source,destination,checkBackingFile);
        MediaCopyStream.check(cancel);
        ContentResolver resolver=context.getContentResolver();
        try(InputStream input=resolver.openInputStream(source)) {
            if(input==null)throw new IOException("Нет доступа к исходному файлу");
            // A selected destination may already contain data. Check the first
            // source read before opening it; explicit wt prevents stale suffixes.
            return MediaCopyStream.copy(input,()->resolver.openOutputStream(destination,"wt"),buffer,cancel);
        }
    }
    static void discardIncompleteDocument(Context context, Uri uri){
        if(uri!=null)try{DocumentsContract.deleteDocument(context.getContentResolver(),uri);}catch(Exception ignored){}
    }
}
