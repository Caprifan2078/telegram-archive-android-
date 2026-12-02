package org.openarchive.telegram;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AnalystRankedRetrievalTest {
    @Test public void actualReadOnlyRetrievalKeepsRareEvidenceAndOriginalIds()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="ranked_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<80;i++)db.stage(sql,"Аня","2026-02-01 10:00","Наташа беседовала с подругой "+i,null,"");
            long evidence=db.stage(sql,"Борис","2026-02-01 10:01","Наташа вышла замуж в 1813 году.",null,"");
            for(int i=0;i<80;i++)db.stage(sql,"Аня","2026-02-01 10:02","Наташа беседовала с подругой "+i,null,"");
            db.publishStaged(sql);
            DeepChatContext found=DeepChatContext.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),
                "В каком году Наташа вышла замуж?",new AtomicBoolean());
            assertTrue(found.method,found.method.contains("BM25"));
            assertTrue("Rare source must retain its actual ID",found.sources.stream().anyMatch(x->x.id==evidence&&x.body.contains("1813")));
            assertTrue(DeepChatContext.sentSource(found.prompt("В каком году Наташа вышла замуж?"),evidence));
            assertTrue(found.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(161,db.totalMessages());
            DeepChatContext absent=DeepChatContext.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),
                "Раскольников",new AtomicBoolean());
            assertFalse("Fallback excerpts must not be presented as matching evidence",absent.hasTopicEvidence);
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
}
