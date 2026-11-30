package org.openarchive.telegram;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

/** Separate native vision gate. No text benchmark can satisfy this test. */
public final class RealLocalVisionSmokeTest {
    @Test public void pinnedModelDistinguishesImagesAndSpatialLayout() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key=InstrumentationRegistry.getArguments().getString("analystModel","gemmae2baltprobe");
        assertTrue("Unknown vision candidate",key.equals("gemmae2baltprobe")||key.equals("gemma4community"));
        AnalystModelCatalog.Model spec=null;
        for(AnalystModelCatalog.Model item:AnalystModelCatalog.MODELS)if(item.key.equals(key))spec=item;
        assertNotNull(spec);
        File dir=new File(context.getCacheDir(),"vision-native-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        File model=new File(dir,"analyst-"+key+".litertlm"),photo=new File(dir,"synthetic.png");
        AtomicBoolean cancel=new AtomicBoolean();
        try{
            AnalystModelDownload.fetch(spec,model,cancel,n->{});
            assertEquals(spec.size,model.length());
            assertTrue(AnalystModelDownload.matches(model,spec.size,spec.sha,cancel));
            java.lang.reflect.Method generate=Class.forName("org.openarchive.telegram.LocalLlmRuntime")
                .getMethod("generateVision",String.class,byte[].class,String.class,AtomicBoolean.class);
            String question="Какого цвета левая половина изображения? Ответь одним словом по-русски.";
            for(boolean reverse:new boolean[]{false,true}){
                Bitmap b=Bitmap.createBitmap(512,256,Bitmap.Config.ARGB_8888);
                try{
                    Canvas canvas=new Canvas(b);canvas.drawColor(reverse?Color.BLUE:Color.RED);
                    Paint paint=new Paint();paint.setColor(reverse?Color.RED:Color.BLUE);
                    canvas.drawRect(256,0,512,256,paint);
                    try(FileOutputStream out=new FileOutputStream(photo)){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}
                }finally{b.recycle();}
                MediaVisionInput.Sample sample=MediaVisionInput.read(context,Uri.fromFile(photo),false,cancel);
                assertEquals(1,sample.frames);
                String answer=(String)generate.invoke(null,model.getAbsolutePath(),sample.jpeg,question,cancel);
                assertNotNull(answer);
                String value=answer.trim().toLowerCase(Locale.ROOT);
                android.util.Log.i("VisionSmoke","reverse="+reverse+" answer="+value);
                assertTrue("Wrong or ambiguous left-side color: "+value,
                    reverse?value.contains("син")&&!value.contains("красн"):value.contains("красн")&&!value.contains("син"));
            }
        }finally{photo.delete();model.delete();dir.delete();}
    }
}
