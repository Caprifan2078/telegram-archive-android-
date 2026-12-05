package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;
import android.util.LruCache;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.content.SharedPreferences;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Local-only user customization media; no network, no external file permissions. */
final class PersonalImages {
    private static final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(6*1024*1024){
        @Override protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    private static final LruCache<String,Bitmap> circles=new LruCache<String,Bitmap>(4*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}
    };
    private static final String DIR="personal_images";
    static String avatarKey(String chat,String user){
        return "person_avatar_"+chat+"_"+digest(user==null?"":user.trim().toLowerCase(java.util.Locale.ROOT));
    }
    static String chatAvatarKey(String chat){return "chat_avatar_"+chat;}
    static String wallpaperKey(String chat){return "wallpaper_image_"+chat;}
    static String digest(String value){
        try{
            byte[] result=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            // Avatar keys are calculated while rendering messages. Avoid 32
            // Formatter instances per SHA-256; preserve the exact old keys.
            final char[] alphabet="0123456789abcdef".toCharArray();
            char[] hex=new char[result.length*2];
            for(int i=0;i<result.length;i++){int n=result[i]&255;hex[2*i]=alphabet[n>>>4];hex[2*i+1]=alphabet[n&15];}
            return new String(hex);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private static final int DECODE_EDGE=1600, STORED_EDGE=1280, PREVIEW_EDGE=640;
    private static final Object SAVE_LOCK=new Object();
    private static boolean validStem(String stem){return stem!=null&&stem.matches("[a-zA-Z0-9_-]{1,96}");}
    private static File imageFile(Context ctx,String filename){
        if(filename==null||!filename.endsWith(".jpg")||!validStem(filename.substring(0,filename.length()-4)))return null;
        return new File(new File(ctx.getFilesDir(),DIR),filename);
    }
    private static int sampleSize(int width,int height,int maxEdge){
        int max=Math.max(width,height),sample=1;
        while(max/sample>maxEdge)sample*=2;
        return sample;
    }
    /** Decode only the necessary resolution, reject unreadable and non-image sources. */
    private static Bitmap decodeSource(Context ctx,Uri source)throws IOException{
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inScaled=false;options.inJustDecodeBounds=true;
        try(InputStream input=ctx.getContentResolver().openInputStream(source)){
            if(input==null)throw new IOException("Не удалось открыть выбранное фото");
            BitmapFactory.decodeStream(input,null,options);
        }
        if(options.outWidth<1||options.outHeight<1)throw new IOException("Выбранный файл не является изображением");
        options.inJustDecodeBounds=false;
        options.inSampleSize=sampleSize(options.outWidth,options.outHeight,DECODE_EDGE);
        try(InputStream input=ctx.getContentResolver().openInputStream(source)){
            if(input==null)throw new IOException("Не удалось открыть выбранное фото");
            Bitmap bitmap=BitmapFactory.decodeStream(input,null,options);
            if(bitmap==null)throw new IOException("Не удалось декодировать фото");
            return bitmap;
        }
    }
    private static Bitmap limitEdge(Bitmap bitmap,int limit){
        int width=bitmap.getWidth(),height=bitmap.getHeight();
        int max=Math.max(width,height);
        if(max<=limit)return bitmap;
        double scale=(double)limit/max;
        // A very thin panorama may round to zero pixels on its short axis.
        return Bitmap.createScaledBitmap(bitmap,Math.max(1,(int)Math.round(width*scale)),
            Math.max(1,(int)Math.round(height*scale)),true);
    }
    /** Local immutable image: unique temporary file, fsync, no overwrite and cleanup on failure. */
    static String save(Context ctx,Uri source,String filename)throws IOException{
        if(!validStem(filename))throw new IOException("Недопустимое имя изображения");
        if(source==null)throw new IOException("Изображение не выбрано");
        String fileName=filename+".jpg";
        File dest=imageFile(ctx,fileName),dir=dest.getParentFile();
        if(!dir.isDirectory()&&!dir.mkdirs()&&!dir.isDirectory())throw new IOException("Не удалось создать папку персонализации");
        if(dest.exists())throw new IOException("Изображение с таким именем уже существует");
        Bitmap original=null,scaled=null;
        File temp=null;
        try{
            original=decodeSource(ctx,source);
            scaled=limitEdge(original,STORED_EDGE);
            temp=File.createTempFile("personal-", ".tmp",dir);
            try(FileOutputStream out=new FileOutputStream(temp)){
                if(!scaled.compress(Bitmap.CompressFormat.JPEG,85,out))throw new IOException("Ошибка сохранения JPEG");
                out.getFD().sync();
            }
            synchronized(SAVE_LOCK){
                // No replacement of an existing asset, even if two callers
                // finish encoding the same name at the same time.
                if(dest.exists())throw new IOException("Изображение с таким именем уже существует");
                java.nio.file.Files.move(temp.toPath(),dest.toPath());
                invalidate(dest);
            }
            return fileName;
        }catch(OutOfMemoryError memoryPressure){
            throw new IOException("Недостаточно памяти для выбранного изображения",memoryPressure);
        }finally{
            if(temp!=null&&temp.exists())temp.delete();
            if(scaled!=null&&scaled!=original)scaled.recycle();
            if(original!=null)original.recycle();
        }
    }
    private static String cachePrefix(File source){return source.getAbsolutePath()+"|";}
    private static String cacheKey(File source){return cachePrefix(source)+source.lastModified()+"|"+source.length();}
    private static void invalidate(File source){
        String prefix=cachePrefix(source);
        synchronized(memory){for(String key:memory.snapshot().keySet())if(key.startsWith(prefix))memory.remove(key);}
        synchronized(circles){for(String key:circles.snapshot().keySet())if(key.startsWith(prefix))circles.remove(key);}
    }
    static Bitmap load(Context ctx,String file){
        File source=imageFile(ctx,file);
        if(source==null||!source.isFile())return null;
        String key=cacheKey(source);
        synchronized(memory){Bitmap cached=memory.get(key);if(cached!=null&&!cached.isRecycled())return cached;}
        Bitmap loaded=null,result=null;
        try{
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inScaled=false;opts.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(source.getAbsolutePath(),opts);
            if(opts.outWidth<1||opts.outHeight<1)return null;
            opts.inJustDecodeBounds=false;opts.inSampleSize=sampleSize(opts.outWidth,opts.outHeight,PREVIEW_EDGE);
            loaded=BitmapFactory.decodeFile(source.getAbsolutePath(),opts);
            if(loaded==null)return null;
            result=limitEdge(loaded,PREVIEW_EDGE);
            if(!source.isFile()||!key.equals(cacheKey(source))){if(result!=loaded)result.recycle();loaded.recycle();return null;}
            synchronized(memory){
                Bitmap other=memory.get(key);
                if(other!=null&&!other.isRecycled()){
                    if(result!=loaded)result.recycle();loaded.recycle();return other;
                }
                memory.put(key,result);
            }
            if(result!=loaded)loaded.recycle();
            return result;
        }catch(OutOfMemoryError|RuntimeException bad){
            if(result!=null&&result!=loaded&&!result.isRecycled())result.recycle();
            if(loaded!=null&&!loaded.isRecycled())loaded.recycle();
            return null;
        }
    }
    static Bitmap circularCached(Context ctx,String file,int size){
        File source=imageFile(ctx,file);
        if(source==null||!source.isFile()||size<1||size>512)return null;
        String key=cacheKey(source)+"|"+size;
        synchronized(circles){Bitmap c=circles.get(key);if(c!=null&&!c.isRecycled())return c;}
        Bitmap original=load(ctx,file);if(original==null)return null;
        Bitmap result;
        try{result=circular(original,size);}catch(OutOfMemoryError|RuntimeException bad){return null;}
        if(!source.isFile()||!key.equals(cacheKey(source)+"|"+size)){result.recycle();return null;}
        synchronized(circles){Bitmap other=circles.get(key);
            if(other!=null&&!other.isRecycled()){result.recycle();return other;}
            circles.put(key,result);return result;
        }
    }
    static Bitmap circular(Bitmap bitmap,int size){
        Bitmap image=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float scale=Math.max((float)size/bitmap.getWidth(),(float)size/bitmap.getHeight());
        android.graphics.Matrix matrix=new android.graphics.Matrix();
        matrix.setScale(scale,scale);matrix.postTranslate((size-bitmap.getWidth()*scale)*.5f,(size-bitmap.getHeight()*scale)*.5f);
        BitmapShader shader=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);shader.setLocalMatrix(matrix);
        paint.setShader(shader);canvas.drawCircle(size/2f,size/2f,size/2f,paint);
        return image;
    }
    static Drawable wallpaper(Context ctx,SharedPreferences prefs,String chat,int base){
        String saved=prefs.getString(wallpaperKey(chat),"");
        Bitmap bitmap=load(ctx,saved);
        if(bitmap==null)return null;
        BitmapDrawable drawable=new BitmapDrawable(ctx.getResources(),bitmap);
        drawable.setGravity(Gravity.FILL);
        drawable.setAlpha(235);
        return new LayerDrawable(new Drawable[]{new ColorDrawable(base),drawable});
    }
}
