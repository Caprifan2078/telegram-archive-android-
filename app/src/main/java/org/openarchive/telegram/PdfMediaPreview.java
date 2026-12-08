package org.openarchive.telegram;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieDrawable;
import com.airbnb.lottie.RenderMode;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** Static, offline PDF-only previews. Never send TGS to BitmapFactory or change AI sampling. */
final class PdfMediaPreview {
    private static final int EDGE=256;
    private PdfMediaPreview(){}
    static String extension(String path){
        if(path==null)return "";
        int end=path.length(),q=path.indexOf('?'),h=path.indexOf('#');
        if(q>=0)end=Math.min(end,q);if(h>=0)end=Math.min(end,h);
        String clean=Uri.decode(path.substring(0,end)).toLowerCase(Locale.ROOT);
        int dot=clean.lastIndexOf('.');
        return dot<0?"":clean.substring(dot+1);
    }
    static boolean video(String ext){return "mp4".equals(ext)||"webm".equals(ext)||"m4v".equals(ext);}
    static void check(AtomicBoolean cancel)throws InterruptedIOException{
        if(cancel.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Экспорт PDF отменён");
    }
    static MediaVisionInput.BitmapSample sticker(Context context,Uri uri,AtomicBoolean cancel)throws Exception{
        check(cancel);
        String json;
        try(InputStream in=context.getContentResolver().openInputStream(uri)){json=TgsPayload.decode(in);}
        check(cancel);
        JSONObject root=new JSONObject(json);
        TgsPrecompSafety.requireAcyclic(root);
        double frames=root.optDouble("op",0)-root.optDouble("ip",0);
        if(!root.has("layers")||root.optDouble("fr",0)<=0||frames<=0||frames>360||
            root.optInt("w",0)<=0||root.optInt("h",0)<=0||root.optInt("w")>4096||root.optInt("h")>4096)
            throw new IOException("Некорректный TGS");
        LottieComposition composition=LottieCompositionFactory.fromJsonStringSync(json,null).getValue();
        if(composition==null)throw new IOException("Не удалось прочитать TGS");
        check(cancel);
        Bitmap bitmap=Bitmap.createBitmap(EDGE,EDGE,Bitmap.Config.ARGB_8888);
        LottieDrawable drawable=new LottieDrawable();
        boolean transfer=false;
        try{
            drawable.setRenderMode(RenderMode.SOFTWARE);
            drawable.setComposition(composition);
            drawable.setBounds(0,0,EDGE,EDGE);
            // Some stickers begin with a transparent frame. Prefer the same pose as chat,
            // then look at two other bounded positions, without starting an animation.
            for(float position:new float[]{.08f,.5f,.85f}){
                check(cancel);bitmap.eraseColor(Color.TRANSPARENT);drawable.setProgress(position);
                drawable.draw(new Canvas(bitmap));check(cancel);
                if(visible(bitmap)){transfer=true;return new MediaVisionInput.BitmapSample(bitmap,1);}
            }
            throw new IOException("Пустой кадр TGS");
        }finally{drawable.clearComposition();if(!transfer)bitmap.recycle();}
    }
    private static boolean visible(Bitmap b){
        int[] row=new int[b.getWidth()];
        for(int y=0;y<b.getHeight();y++){
            b.getPixels(row,0,row.length,0,y,row.length,1);
            for(int pixel:row)if(Color.alpha(pixel)>16)return true;
        }
        return false;
    }
    static MediaVisionInput.BitmapSample round(Context ctx,Uri uri,AtomicBoolean cancel)throws Exception{
        try{return MediaVisionInput.readRoundBitmap(ctx,uri,cancel);}
        catch(Exception unavailable){check(cancel);return frame(ctx,uri,cancel);}
    }
    /** Bounded single-frame fallback; also used for WebM video stickers. */
    static MediaVisionInput.BitmapSample frame(Context ctx,Uri uri,AtomicBoolean cancel)throws Exception{
        check(cancel);
        MediaMetadataRetriever reader=new MediaMetadataRetriever();
        try{
            reader.setDataSource(ctx,uri);
            int w=Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int h=Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            if(w<=0||h<=0||(long)w*h>35000000L)throw new IOException("Размер видео");
            if(Build.VERSION.SDK_INT<27&&(long)w*h>4000000L)throw new IOException("Размер видео на Android 8.0");
            long duration=0;
            try{duration=Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));}catch(NumberFormatException ignored){}
            if(duration<0||duration>86400000L)throw new IOException("Длительность видео");
            for(long at:new long[]{duration*500L,0L,-1L}){
                check(cancel);
                Bitmap raw=null;
                try{
                    raw=Build.VERSION.SDK_INT>=27?reader.getScaledFrameAtTime(at,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,EDGE,EDGE):
                        reader.getFrameAtTime(at,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    if(raw==null)continue;
                    check(cancel);
                    float ratio=Math.min(1f,(float)EDGE/Math.max(raw.getWidth(),raw.getHeight()));
                    Bitmap out=Bitmap.createScaledBitmap(raw,Math.max(1,Math.round(raw.getWidth()*ratio)),Math.max(1,Math.round(raw.getHeight()*ratio)),true);
                    if(out==raw)raw=null;
                    return new MediaVisionInput.BitmapSample(out,1);
                }catch(RuntimeException ignored){/* Try next sync timestamp. */}
                finally{if(raw!=null)raw.recycle();}
            }
            throw new IOException("Кадр видео недоступен");
        }finally{reader.release();}
    }
}
