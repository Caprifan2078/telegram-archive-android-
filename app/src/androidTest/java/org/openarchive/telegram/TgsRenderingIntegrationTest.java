package org.openarchive.telegram;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieDrawable;
import com.airbnb.lottie.LottieResult;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.InputStream;
import org.json.JSONObject;
import org.json.JSONArray;
import static org.junit.Assert.*;

/** Real Android Lottie parser and first-frame renderer: synthetic local Telegram TGS. */
@RunWith(AndroidJUnit4.class)
public class TgsRenderingIntegrationTest {
    @Test public void compressedStickerRendersVisiblePixelsOffline() throws Exception {
        String json;
        try(InputStream source=InstrumentationRegistry.getInstrumentation().getContext()
            .getAssets().open("offline-sticker.tgs")){
            json=TgsPayload.decode(source);
        }
        JSONObject manifest=new JSONObject(json);
        assertEquals(512,manifest.getInt("w"));
        assertEquals(60,manifest.getInt("fr"));
        TgsPrecompSafety.requireAcyclic(manifest);
        LottieResult<LottieComposition> parsed=LottieCompositionFactory.fromJsonStringSync(json,null);
        if(parsed.getException()!=null)throw new AssertionError(parsed.getException());
        assertNotNull(parsed.getValue());
        LottieDrawable drawable=new LottieDrawable();
        assertTrue(drawable.setComposition(parsed.getValue()));
        drawable.setBounds(0,0,256,256);
        drawable.setProgress(0.08f);
        Bitmap output=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
        try{
            drawable.draw(new Canvas(output));
            int colored=0;
            for(int y=32;y<224;y+=12)for(int x=32;x<224;x+=12){
                if((output.getPixel(x,y)>>>24)!=0)colored++;
            }
            assertTrue("TGS frame must be visible, not a blank tile",colored>10);
        }finally{drawable.clearComposition();output.recycle();}
    }

    /** A malicious imported TGS must never reach the Lottie renderer with a cyclic precomp graph. */
    private static String decodeFixture(String json) throws Exception {
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        try(java.util.zip.GZIPOutputStream gzip=new java.util.zip.GZIPOutputStream(bytes)){
            gzip.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return TgsPayload.decode(new java.io.ByteArrayInputStream(bytes.toByteArray()));
    }

    private static void requireRejected(String json) throws Exception {
        try{
            TgsPrecompSafety.requireAcyclic(new JSONObject(decodeFixture(json)));
            fail("Unsafe TGS precompositions must be rejected before rendering");
        }catch(java.io.IOException expected){
            assertNotNull(expected.getMessage());
        }
    }

    @Test public void rejectsRecursivePrecompTgs() throws Exception {
        String json="{\"fr\":60,\"assets\":[{\"id\":\"A\",\"layers\":[{\"ty\":0,\"refId\":\"A\"}]}],"
            +"\"layers\":[{\"ty\":0,\"refId\":\"A\"}]}";
        requireRejected(json);
    }

    @Test public void rejectsIndirectPrecompCycles() throws Exception {
        String json="{\"fr\":60,\"assets\":[{\"id\":\"A\",\"layers\":[{\"ty\":0,\"refId\":\"B\"}]},"
            +"{\"id\":\"B\",\"layers\":[{\"ty\":0,\"refId\":\"A\"}]}],"
            +"\"layers\":[{\"ty\":0,\"refId\":\"A\"}]}";
        requireRejected(json);
    }

    private static JSONObject precompRef(String id)throws Exception{
        return new JSONObject().put("ty",0).put("refId",id);
    }
    @Test public void rejectsExcessiveExpandedTreeEvenWithoutCycles()throws Exception{
        JSONArray assets=new JSONArray();
        assets.put(new JSONObject().put("id","n0").put("layers",new JSONArray().put(new JSONObject().put("ty",4))));
        for(int i=1;i<=16;i++)assets.put(new JSONObject().put("id","n"+i)
            .put("layers",new JSONArray().put(precompRef("n"+(i-1))).put(precompRef("n"+(i-1)))));
        JSONObject root=new JSONObject().put("assets",assets).put("layers",new JSONArray().put(precompRef("n16")));
        requireRejected(root.toString());
    }
    @Test public void rootOnlyLayerCountIsBoundedEvenWithoutAssets()throws Exception{
        JSONArray layers=new JSONArray();
        for(int i=0;i<TgsExpansionBudget.MAX_LAYERS;i++)layers.put(new JSONObject().put("ty",4));
        JSONObject root=new JSONObject().put("layers",layers);
        TgsPrecompSafety.requireAcyclic(new JSONObject(decodeFixture(root.toString())));
        layers.put(new JSONObject().put("ty",4));requireRejected(root.toString());
    }
    @Test public void acceptsNonRecursivePrecompTgs() throws Exception {
        String json="{\"fr\":60,\"assets\":[{\"id\":\"A\",\"layers\":[{\"ty\":0,\"refId\":\"B\"}]},"
            +"{\"id\":\"B\",\"layers\":[]}],"
            +"\"layers\":[{\"ty\":0,\"refId\":\"A\"}]}";
        assertEquals(json,decodeFixture(json));
        TgsPrecompSafety.requireAcyclic(new JSONObject(decodeFixture(json)));
    }


    @Test public void rejectsDeepJsonBeforeAndroidParser()throws Exception{
        StringBuilder json=new StringBuilder("{\"layers\":[],\"nested\":");
        for(int i=0;i<10000;i++)json.append('[');
        json.append('0');
        for(int i=0;i<10000;i++)json.append(']');
        json.append('}');
        try{decodeFixture(json.toString());fail("Deep JSON reached Android parser");}
        catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("глубокий"));}
    }
    @Test public void rejectsLenientJsonSyntaxBeforeAndroidParser()throws Exception{
        for(String json:new String[]{"{'layers':[]}","{/*ignore*/\"layers\":[]}","{\"layers\":[],}"}){
            try{decodeFixture(json);fail("Non-standard JSON accepted");}
            catch(java.io.IOException expected){assertNotNull(expected.getMessage());}
        }
        String valid="{\"layers\":[],\"label\":\"[{}]\\\\\\\" Привет\"}";
        assertEquals(valid,decodeFixture(valid));
        assertEquals("[{}]\\\" Привет",new JSONObject(valid).getString("label"));
    }

    @Test public void rejectsCyclicAndAmbiguousParentsBeforeRenderer()throws Exception{
        for(String json:new String[]{
            "{\"layers\":[{\"ty\":4,\"ind\":1,\"parent\":1}]}",
            "{\"layers\":[{\"ty\":4,\"ind\":1,\"parent\":2},{\"ty\":3,\"ind\":2,\"parent\":1}]}",
            "{\"assets\":[{\"id\":\"A\",\"layers\":[{\"ty\":3,\"ind\":7,\"parent\":7}]}],\"layers\":[]}",
            "{\"layers\":[{\"ty\":3,\"ind\":0},{\"ty\":3,\"ind\":0},{\"ty\":4,\"ind\":2,\"parent\":0}]}",
            "{\"layers\":[{\"ty\":4,\"ind\":-1}]}",
            "{\"layers\":[{\"ty\":4,\"ind\":2147483648}]}",
            "{\"layers\":[{\"ty\":4,\"ind\":1,\"parent\":0.5}]}"
        })requireRejected(json);
    }
    @Test public void rejectsDuplicateRootAndAssetKeysBeforeRenderer()throws Exception{
        for(String json:new String[]{
            "{\"layers\":[{\"ty\":4,\"ind\":1,\"parent\":1}],\"layers\":[]}",
            "{\"layers\":[],\"\\u006cayers\":[]}",
            "{\"assets\":[{\"id\":\"A\",\"layers\":[],\"layers\":[]}],\"layers\":[]}",
            "{\"assets\":[],\"assets\":[],\"layers\":[]}"
        }){
            try{decodeFixture(json);fail("Ambiguous JSON reached Android parser");}
            catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("Повторяющийся"));}
        }
        String valid="{\"layers\":[{\"ind\":1,\"parent\":2},{\"ind\":2}],\"other\":{\"layers\":[]}}";
        TgsPrecompSafety.requireAcyclic(new JSONObject(decodeFixture(valid)));
    }
    @Test public void validParentTransformStillRendersVisibleCenter()throws Exception{
        String json="{\"v\":\"5.6.6\",\"fr\":60,\"ip\":0,\"op\":60,\"w\":512,\"h\":512,\"layers\":["
            +"{\"ty\":4,\"ind\":1,\"parent\":2,\"ip\":0,\"op\":60,\"st\":0,\"sr\":1,"
            +"\"ks\":{\"o\":{\"a\":0,\"k\":100},\"r\":{\"a\":0,\"k\":0},\"p\":{\"a\":0,\"k\":[0,0,0]},\"a\":{\"a\":0,\"k\":[0,0,0]},\"s\":{\"a\":0,\"k\":[100,100,100]}},"
            +"\"shapes\":[{\"ty\":\"rc\",\"p\":{\"a\":0,\"k\":[0,0]},\"s\":{\"a\":0,\"k\":[200,200]},\"r\":{\"a\":0,\"k\":0}},{\"ty\":\"fl\",\"c\":{\"a\":0,\"k\":[1,0,0,1]},\"o\":{\"a\":0,\"k\":100},\"r\":1}]},"
            +"{\"ty\":3,\"ind\":2,\"ip\":0,\"op\":60,\"st\":0,\"sr\":1,"
            +"\"ks\":{\"o\":{\"a\":0,\"k\":100},\"r\":{\"a\":0,\"k\":0},\"p\":{\"a\":0,\"k\":[256,256,0]},\"a\":{\"a\":0,\"k\":[0,0,0]},\"s\":{\"a\":0,\"k\":[100,100,100]}}}]}";
        String checked=decodeFixture(json);
        TgsPrecompSafety.requireAcyclic(new JSONObject(checked));
        LottieResult<LottieComposition> parsed=LottieCompositionFactory.fromJsonStringSync(checked,null);
        if(parsed.getException()!=null)throw new AssertionError(parsed.getException());
        assertNotNull(parsed.getValue());
        LottieDrawable drawable=new LottieDrawable();
        drawable.setRenderMode(com.airbnb.lottie.RenderMode.SOFTWARE);
        Bitmap output=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
        try{
            assertTrue(drawable.setComposition(parsed.getValue()));
            drawable.setBounds(0,0,256,256);drawable.setProgress(.08f);
            drawable.draw(new Canvas(output));
            int center=output.getPixel(128,128);
            assertTrue("Parent position must move red shape to center",android.graphics.Color.red(center)>220&&android.graphics.Color.alpha(center)>220);
            assertEquals("Untranslated origin must stay clear",0,android.graphics.Color.alpha(output.getPixel(10,10)));
        }finally{drawable.clearComposition();output.recycle();}
    }
}
