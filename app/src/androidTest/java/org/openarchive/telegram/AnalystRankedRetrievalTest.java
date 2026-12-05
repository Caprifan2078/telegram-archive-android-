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
            // A definition question must not turn a generic filler into topical evidence.
            for(OfflineSynonymSearch.Plan plan:OfflineSynonymSearch.analystPlans("Кто такой Раскольников?")){
                assertFalse(plan.fts,plan.terms.contains("такой"));
                assertTrue(plan.fts,plan.terms.contains("раскольников"));
            }
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void compactPromptReservesNumericTopicEvidenceWithoutGrowingSourceCount(){
        java.util.List<DeepChatContext.Source> rows=new java.util.ArrayList<>();
        String[] bodies={"Китти вышла замуж за старика, княжна Марья прочла письмо.",
            "В 1814 году был сильный мороз.",
            "Княжна Марья вышла замуж в 18140 году.",
            "Другие обстоятельства.",
            "Осенью 1814-го года Николай женился на княжне Марье."};
        for(int i=0;i<bodies.length;i++)rows.add(new DeepChatContext.Source(i+1,"Роман","",bodies[i]));
        DeepChatContext context=new DeepChatContext(rows,5,"","",java.util.Arrays.asList(1L,2L,3L,4L,5L),true);
        String prompt=context.compactPrompt("За кого вышла замуж княжна Марья в 1814 году?",false);
        assertTrue(prompt,DeepChatContext.sentSource(prompt,5));
        assertFalse(prompt,DeepChatContext.sentSource(prompt,4));
        assertTrue(prompt,DeepChatContext.sentSource(prompt,1));
        assertTrue(prompt,prompt.length()<=1000);
        String ordinary=context.compactPrompt("За кого вышла замуж княжна Марья?",false);
        assertFalse(ordinary,DeepChatContext.sentSource(ordinary,5));
        assertTrue(ordinary,DeepChatContext.sentSource(ordinary,4));
    }
    @Test public void compareProductionRetrievalOnFullNovel()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context test=InstrumentationRegistry.getInstrumentation().getContext();
        String key="rank_ab_"+UUID.randomUUID().toString().replace("-","");
        java.io.File folder=new java.io.File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try{
            try(java.io.InputStream in=test.getAssets().open("war-and-peace/messages.html");
                java.io.OutputStream out=new java.io.FileOutputStream(new java.io.File(folder,"messages.html"))){
                byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            assertEquals(11247,TelegramImporter.importFiles(ctx.getContentResolver(),
                new DocumentFolder(ctx.getContentResolver(),folder),db,ignored->{}));
            java.io.File file=ctx.getDatabasePath(DeepChatContext.dbName(key));
            String[][] cases={
                {"За кого вышла замуж княжна Марья в 1814 году?","Том 4, строка 2015"},
                {"В каком году Наташа вышла замуж?","Том 4, строка 2116"},
                {"Сколько детей было у Наташи в 1820 году?","Том 4, строка 2116"},
                {"Как звали солдата Каратаева?","Том 4, строка 332"},
                {"С кем Пьер стрелялся на дуэли?","Том 2, строка 743"},
                {"Какой город Каратаев назвал городам матью?","Том 4, строка 332"},
                {"Что произошло со старым дубом, который увидел князь Андрей?","Том 2, строка 1327"},
                {"Почему Пьер вызвал Долохова на дуэль?","Том 2, строка 199"}
            };
            int baseline=0,ranked=0;
            for(String[] item:cases){
                long begin=android.os.SystemClock.elapsedRealtime();
                DeepChatContext a=DeepChatContext.read(file,item[0],new AtomicBoolean(),false);
                long elapsedA=android.os.SystemClock.elapsedRealtime()-begin;
                begin=android.os.SystemClock.elapsedRealtime();
                DeepChatContext b=DeepChatContext.read(file,item[0],new AtomicBoolean(),true);
                long elapsedB=android.os.SystemClock.elapsedRealtime()-begin;
                boolean old=referenceInFirstTwelve(a,item[1]),next=referenceInFirstTwelve(b,item[1]);
                if(old)baseline++;if(next)ranked++;
                android.util.Log.i("NovelRankAB","question="+item[0]+" baseline="+old+" hybrid="+next+
                    " ms_before="+elapsedA+" ms_after="+elapsedB+" budget=12");
                android.util.Log.i("NovelRankAB","compact_reference="+b.compactPrompt(item[0],false).contains(item[1])+" question="+item[0]);
                assertTrue(a.sources.size()<=DeepChatContext.MAX_SOURCES);
                assertTrue(b.sources.size()<=DeepChatContext.MAX_SOURCES);
            }
            android.util.Log.i("NovelRankAB","recall12 baseline="+baseline+"/8 hybrid="+ranked+"/8");
            assertEquals(11247,db.totalMessages());
            // Report recall without declaring victory on a tiny hand-selected corpus.
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(folder);}
    }
    private static boolean referenceInFirstTwelve(DeepChatContext context,String author){
        int n=0;
        for(DeepChatContext.Source source:context.compactSources()){
            if(n++==12)break;
            if(author.equals(source.author))return true;
        }
        return false;
    }

}
