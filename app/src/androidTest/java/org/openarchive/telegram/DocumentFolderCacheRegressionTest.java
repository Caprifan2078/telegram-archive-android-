package org.openarchive.telegram;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

/** Exercises actual resolver path handling with synthetic document-tree listings. */
@RunWith(AndroidJUnit4.class)
public final class DocumentFolderCacheRegressionTest {
    @Test public void evictedFolderIsResolvedAgainWithoutLosingHotFolder()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        List<DocumentFolder.Entry> root=new ArrayList<>();
        for(int i=0;i<2200;i++)root.add(new DocumentFolder.Entry("folder-"+i,"d"+i,DocumentsContract.Document.MIME_TYPE_DIR));
        DocumentFolder folder=new DocumentFolder(ctx.getContentResolver(),Uri.parse("content://qa.synthetic/tree/root")){
            @Override List<Entry> children(String parent){
                if("root".equals(parent))return root;
                if(parent.startsWith("folder-"))return Collections.singletonList(new Entry(parent+"/file","pic #1?.jpg","image/jpeg"));
                throw new AssertionError("Unexpected parent: "+parent);
            }
        };
        java.lang.reflect.Field field=DocumentFolder.class.getDeclaredField("folderIds");
        field.setAccessible(true);
        FolderIdCache cache=(FolderIdCache)field.get(folder);
        for(int i=0;i<2200;i++){
            Uri result=folder.resolve("d"+i+"/pic%20%231%3F.jpg?ignored=true");
            assertNotNull(result);
            assertEquals("folder-"+i+"/file",DocumentsContract.getDocumentId(result));
            assertEquals("folder-0/file",DocumentsContract.getDocumentId(folder.resolve("d0/pic%20%231%3F.jpg")));
        }
        assertEquals(FolderIdCache.MAX_ENTRIES,cache.size());
        assertNull("Cold folder must have been evicted",cache.get("d1"));
        assertNotNull("Frequently used folder should remain cached",cache.get("d0"));
        assertEquals("folder-1/file",DocumentsContract.getDocumentId(folder.resolve("d1/pic%20%231%3F.jpg")));
        assertNotNull(cache.get("d1"));
        assertNull(folder.resolve("../d1/pic%20%231%3F.jpg"));
        assertNull(folder.resolve("d1/%2e%2e/pic%20%231%3F.jpg"));
        assertNull(folder.resolve("d1/missing.jpg"));
        assertTrue(cache.retainedChars()<=FolderIdCache.MAX_CHARS);
    }
}
