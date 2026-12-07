package org.openarchive.telegram;
import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Decode only the user-selected local attachment, in bounded RAM. */
final class MediaVisionInput {
    static final int MAX_EDGE=768, VIDEO_FRAME=256;
    static final class Sample {
        final byte[] jpeg; final int frames;
        Sample(byte[] bytes,int frames){jpeg=bytes;this.frames=frames;}
    }
    static Sample read(Context ctx,Uri uri,boolean video,AtomicBoolean cancel)throws Exception{
        BitmapSample sample=readBitmap(ctx,uri,video,cancel);
        try{return new Sample(jpeg(sample.bitmap),sample.frames);}
        finally{sample.bitmap.recycle();}
    }
    /** Caller owns the decoded bitmap. PDF needs pixels, not an encoded AI input. */
    static final class BitmapSample {
        final Bitmap bitmap; final int frames;
        BitmapSample(Bitmap bitmap,int frames){this.bitmap=bitmap;this.frames=frames;}
    }
    static BitmapSample readBitmap(Context ctx,Uri uri,boolean video,AtomicBoolean cancel)throws Exception{
        if(uri==null||(!"file".equals(uri.getScheme())&&!"content".equals(uri.getScheme())))throw new IOException("Unsupported URI");
        check(cancel);
        if(video)return video(ctx,uri,cancel);
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        try(InputStream in=ctx.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Missing image");BitmapFactory.decodeStream(in,null,bounds);}
        if(bounds.outWidth<=0||bounds.outHeight<=0||(long)bounds.outWidth*bounds.outHeight>120000000L)throw new IOException("Image size");
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
        while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>MAX_EDGE)opts.inSampleSize*=2;
        Bitmap bitmap;
        try(InputStream in=ctx.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Missing image");bitmap=BitmapFactory.decodeStream(in,null,opts);}
        if(bitmap==null)throw new IOException("Image decode");
        Bitmap oriented=bitmap;
        boolean transferred=false;
        try{
            check(cancel);
            // BitmapFactory returns encoded pixel orientation, not the camera's
            // EXIF display orientation. Preserve it before making a new JPEG.
            if("image/jpeg".equalsIgnoreCase(bounds.outMimeType)){
                int orientation=android.media.ExifInterface.ORIENTATION_NORMAL;
                try(InputStream in=ctx.getContentResolver().openInputStream(uri)){
                    if(in!=null)orientation=new android.media.ExifInterface(in).getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,android.media.ExifInterface.ORIENTATION_NORMAL);
                }catch(IOException|RuntimeException ignored){/* Valid decoded pixels are still usable. */}
                check(cancel);
                oriented=orient(bitmap,orientation);
            }
            check(cancel);
            BitmapSample result=new BitmapSample(oriented,1);transferred=true;return result;
        }finally{
            if(oriented!=bitmap)bitmap.recycle();
            if(!transferred)oriented.recycle();
        }
    }
    private static Bitmap orient(Bitmap bitmap,int orientation){
        Matrix matrix=new Matrix();
        // Explicit linear transforms avoid ambiguous pre/post concatenation for
        // mirrored rotations. Bitmap.createBitmap offsets the resulting bounds.
        switch(orientation){
            case 2: matrix.setScale(-1,1);break;
            case 3: matrix.setRotate(180);break;
            case 4: matrix.setScale(1,-1);break;
            case 5: matrix.setValues(new float[]{0,1,0,1,0,0,0,0,1});break;
            case 6: matrix.setRotate(90);break;
            case 7: matrix.setValues(new float[]{0,-1,0,-1,0,0,0,0,1});break;
            case 8: matrix.setRotate(270);break;
            default:return bitmap;
        }
        return Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
    }
    /** A PDF round preview is a single square, not a three-frame AI contact sheet.
     * Preserve the same central timestamp, scaling and letterboxing; fall back
     * to the existing multi-frame reader if the central frame is unavailable.
     */
    static BitmapSample readRoundBitmap(Context ctx,Uri uri,AtomicBoolean cancel)throws Exception{
        if(uri==null||(!"file".equals(uri.getScheme())&&!"content".equals(uri.getScheme())))throw new IOException("Unsupported URI");
        check(cancel);
        if(Build.VERSION.SDK_INT<27)throw new IOException("Video sampling requires Android 8.1");
        MediaMetadataRetriever reader=new MediaMetadataRetriever();
        Bitmap square=null;
        try{
            reader.setDataSource(ctx,uri);
            long duration=checkedVideoDuration(reader);
            check(cancel);
            Bitmap frame=reader.getScaledFrameAtTime(duration*5/10*1000L,
                MediaMetadataRetriever.OPTION_CLOSEST,VIDEO_FRAME,VIDEO_FRAME);
            if(frame!=null){
                try{
                    check(cancel);
                    square=Bitmap.createBitmap(VIDEO_FRAME,VIDEO_FRAME,Bitmap.Config.ARGB_8888);
                    Canvas canvas=new Canvas(square);canvas.drawColor(Color.BLACK);
                    drawFrame(canvas,frame,0,new Paint(Paint.FILTER_BITMAP_FLAG));
                    check(cancel);
                    BitmapSample result=new BitmapSample(square,1);square=null;return result;
                }finally{frame.recycle();}
            }
        }finally{if(square!=null)square.recycle();reader.release();}
        check(cancel);
        return video(ctx,uri,cancel);
    }
    private static long checkedVideoDuration(MediaMetadataRetriever reader)throws IOException{
        long duration=Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        int width=Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
        int height=Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
        if(duration<=0||duration>24L*60*60*1000||width<=0||height<=0||(long)width*height>35000000L)throw new IOException("Video size");
        return duration;
    }
    private static void drawFrame(Canvas canvas,Bitmap frame,int index,Paint paint){
        float scale=Math.min((float)VIDEO_FRAME/frame.getWidth(),(float)VIDEO_FRAME/frame.getHeight());
        float fw=frame.getWidth()*scale,fh=frame.getHeight()*scale;
        float left=index*VIDEO_FRAME+(VIDEO_FRAME-fw)/2,top=(VIDEO_FRAME-fh)/2;
        canvas.drawBitmap(frame,null,new RectF(left,top,left+fw,top+fh),paint);
    }
    private static BitmapSample video(Context ctx,Uri uri,AtomicBoolean cancel)throws Exception{
        if(Build.VERSION.SDK_INT<27)throw new IOException("Video sampling requires Android 8.1");
        MediaMetadataRetriever reader=new MediaMetadataRetriever();Bitmap sheet=null;
        try{
            reader.setDataSource(ctx,uri);
            long duration=checkedVideoDuration(reader);
            sheet=Bitmap.createBitmap(VIDEO_FRAME*3,VIDEO_FRAME,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(sheet);canvas.drawColor(Color.BLACK);
            int count=0;
            Paint framePaint=new Paint(Paint.FILTER_BITMAP_FLAG);
            for(int i=0;i<3;i++){
                check(cancel);
                long at=duration*(1+4*i)/10*1000L;
                Bitmap frame=reader.getScaledFrameAtTime(at,MediaMetadataRetriever.OPTION_CLOSEST,VIDEO_FRAME,VIDEO_FRAME);
                if(frame==null)continue;
                try{
                    drawFrame(canvas,frame,count,framePaint);
                    count++;
                }finally{frame.recycle();}
            }
            if(count==0)throw new IOException("No video frames");
            if(count<3){
                Bitmap crop=Bitmap.createBitmap(sheet,0,0,count*VIDEO_FRAME,VIDEO_FRAME);
                BitmapSample result=new BitmapSample(crop,count);
                if(crop==sheet)sheet=null;
                return result;
            }
            BitmapSample result=new BitmapSample(sheet,count);sheet=null;return result;
        }finally{if(sheet!=null)sheet.recycle();reader.release();}
    }
    private static void check(AtomicBoolean cancel)throws InterruptedException{if(cancel.get())throw new InterruptedException();}
    static byte[] jpeg(Bitmap bitmap)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(!bitmap.compress(Bitmap.CompressFormat.JPEG,88,out)||out.size()==0||out.size()>2*1024*1024)throw new IOException("Image encoding");
        return out.toByteArray();
    }
    private MediaVisionInput(){}
}
