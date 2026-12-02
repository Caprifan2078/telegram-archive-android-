package org.openarchive.telegram;

import android.content.Context;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

/** Real import of four volumes and epilogue, FTS retrieval, and raw-question diagnostics. */
@RunWith(AndroidJUnit4.class)
public class LiteraryArchiveQaTest {
    @Test public void actualNovelImportAndLocalQuestions()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        AssetManager assets=InstrumentationRegistry.getInstrumentation().getContext().getAssets();
        String key=UUID.randomUUID().toString().replace("-","");
        File root=new File(ctx.getCacheDir(),"literary-"+key);
        assertTrue(root.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try{
            byte[] buffer=new byte[32768];
            for(int n=1;n<=27;n++){
                String name=n==1?"messages.html":"messages"+n+".html";
                try(InputStream in=assets.open("war_and_peace/"+name);OutputStream out=new FileOutputStream(new File(root,name))){
                    int k;while((k=in.read(buffer))!=-1)out.write(buffer,0,k);
                }
            }
            assertEquals(11247,TelegramImporter.importFiles(ctx.getContentResolver(),new DocumentFolder(ctx.getContentResolver(),root),db,s->{}));
            assertEquals(11247,db.totalMessages());
            SQLiteDatabase sql=db.getReadableDatabase();
            String[] expressions={"\"анна павловна\" AND княз* AND васили*","1806 AND отпуск*","границ* AND россии AND перешли","болезнь AND графин*","\"семь лет\" AND \"12 го года\""};
            long[] ids={4,3075,5989,8793,10504};
            for(int i=0;i<ids.length;i++){
                try(Cursor cursor=sql.rawQuery("SELECT docid FROM messages_fts WHERE messages_fts MATCH ? AND docid=?",new String[]{expressions[i],Long.toString(ids[i])})){
                    assertTrue("Missing expected original ID "+ids[i],cursor.moveToFirst());
                }
            }
            ChatAnalytics.Snapshot stats=db.analytics();
            assertEquals(11247L,stats.totalMessages);
            assertTrue(stats.totalCharacters>2800000L);
            assertTrue(stats.totalWords>400000L);
            String[] questions={"Кто принимал князя Василия в начале романа?","Кто вернулся в отпуск в начале 1806 года?","Когда силы западной Европы перешли границы России?","Кто заболел в начале четвертого тома?","Что сказано о семи годах после 1812?","Где упоминается смартфон с квантовым экраном?"};
            int recall=0,quoteRecall=0;
            for(int i=0;i<questions.length;i++){
                OfflineSynonymSearch.Plan plan=OfflineSynonymSearch.make(questions[i],true);
                ArrayList<DiscoveryRules.Hit> hits=new ArrayList<>();
                try(Cursor cursor=sql.rawQuery("SELECT m.id,m.author,m.date_text,substr(m.body,1,4096),length(m.body) FROM messages m WHERE m.id IN (SELECT docid FROM messages_fts WHERE messages_fts MATCH ?) ORDER BY m.id DESC LIMIT 80",new String[]{plan.fts})){
                    while(cursor.moveToNext())hits.add(new DiscoveryRules.Hit(key,"Война и мир",cursor.getLong(0),cursor.getString(1),cursor.getString(2),cursor.getString(3),cursor.getLong(4)>4096));
                }
                List<LocalEvidenceQa.Quote> quotes=LocalEvidenceQa.select(hits,Collections.singletonMap(key,plan));
                boolean retrieved=false,cited=false;
                if(i<ids.length){
                    for(DiscoveryRules.Hit h:hits)if(h.id==ids[i])retrieved=true;
                    for(LocalEvidenceQa.Quote q:quotes)if(q.source.id==ids[i])cited=true;
                    if(retrieved)recall++;if(cited)quoteRecall++;
                }else{assertTrue("Invented item unexpectedly retrieved",hits.isEmpty());assertTrue(quotes.isEmpty());}
                android.util.Log.i("LiteraryArchiveQA","question="+questions[i]+" results="+hits.size()+" quotes="+quotes.size()+" expected_retrieved="+retrieved+" expected_cited="+cited);
            }
            // Natural-question recall is a measured quality metric, not a predeclared success.
            android.util.Log.i("LiteraryArchiveQA","PASS import/FTS; natural_recall="+recall+"/5, citation_recall="+quoteRecall+"/5, words="+stats.totalWords+", chars="+stats.totalCharacters);
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");ArchiveFileImport.deleteTree(root);}
    }
}
