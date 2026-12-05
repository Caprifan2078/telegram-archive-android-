package org.openarchive.telegram;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.lang.reflect.Method;
import static org.junit.Assert.*;

/** Exercise the real minified native runtime entry points without model weights. */
public final class NativeRuntimeLoadAuditTest {
    @Test public void actualLiteRtNativeLogCallAndSamplerAbi()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ClassLoader loader=ctx.getClassLoader();
        Class<?> runtime=Class.forName("org.openarchive.telegram.LocalLlmRuntime",true,loader);
        Method verify=runtime.getDeclaredMethod("verifySamplerAbi");
        verify.setAccessible(true);verify.invoke(null);
        Class<?> engine=Class.forName("com.google.ai.edge.litertlm.Engine",true,loader);
        Class<?> severity=Class.forName("com.google.ai.edge.litertlm.LogSeverity",true,loader);
        Object companion=engine.getField("Companion").get(null);
        Object error=severity.getField("ERROR").get(null);
        companion.getClass().getMethod("setNativeMinLogSeverity",severity).invoke(companion,error);
        assertNotNull(Class.forName("org.openarchive.telegram.LocalSpeechRuntime",true,loader));
        android.util.Log.i("NativeUiQA","LiteRT native log call and Sampler ABI succeeded");
    }
}
