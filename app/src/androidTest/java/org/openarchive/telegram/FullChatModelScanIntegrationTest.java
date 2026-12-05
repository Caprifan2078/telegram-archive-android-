package org.openarchive.telegram;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;

/** Actual SQLite archive and exact character coverage; deterministic generator
 * isolates the scanner from inference quality. Real weights tested separately. */
public class FullChatModelScanIntegrationTest {
    @Test public void interruptedScanPublishesAlreadyGeneratedNotesForEveryLayout()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        for(boolean[] layout:new boolean[][]{{false,false},{true,false},{true,true}})
        for(boolean cancelInstead:new boolean[]{false,true}){
            String key="qa_partial_"+UUID.randomUUID().toString().replace("-","");
            MessageDb db=new MessageDb(ctx,key);
            try{
                SQLiteDatabase sql=db.getWritableDatabase();
                long id=db.stage(sql,"А","2026-01-01","я".repeat(3600),null,"");
                db.publishStaged(sql);
                AtomicBoolean cancel=new AtomicBoolean();
                List<String> partial=new ArrayList<>(),complete=new ArrayList<>();
                int[] calls={0};
                FullChatModelScan.Progress progress=new FullChatModelScan.Progress(){
                    public void update(long a,long b,long c){}
                    public void detail(long a,long b,long c,long d){if(cancelInstead)cancel.set(true);}
                    public void block(long index,String note){complete.add(note);}
                    public void partial(long index,String note){assertEquals(1,index);partial.add(note);}
                };
                try{
                    FullChatModelScan.Report r=FullChatModelScan.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),"Что произошло?",layout[0],false,layout[1],cancel,p->{
                        if(++calls[0]>1)throw new java.io.IOException("Synthetic inference failure");
                        return "[#"+id+"] Сохранённый факт";
                    },progress);
                    assertTrue(cancelInstead);assertFalse(r.complete);assertEquals(0,r.blocks);
                    assertEquals(1,r.blockNotes.size());
                }catch(java.io.IOException expected){assertFalse(cancelInstead);}
                assertTrue(complete.isEmpty());
                assertEquals(1,partial.size());
                assertTrue(partial.get(0).contains("Незавершённый блок"));
                assertTrue(partial.get(0).contains("Сохранённый факт"));
                assertEquals(1,db.totalMessages());
            }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
        }
    }
    @Test public void allModelLayoutsRetainIndependentCitedFactsWhenReductionLosesThem()throws Exception{
        for(boolean[] layout:new boolean[][]{{false,false},{true,false},{true,true}}){
            FullChatModelScan.Report r=new FullChatModelScan.Report();
            AtomicBoolean cancel=new AtomicBoolean();
            FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Что произошло?",layout[0],true,layout[1],cancel,p->{
                if(p.startsWith("Объедини"))return "Первый факт [#11]";
                if(p.contains("[#11]"))return "Первый факт [#11]"+"а".repeat(layout[1]?240:layout[0]?200:500);
                if(p.contains("[#12]"))return "Второй факт [#12]"+"б".repeat(layout[1]?240:layout[0]?200:500);
                throw new AssertionError("Unexpected prompt "+p);
            },(a,b,c)->{});
            // Two long rows force separate micro prompts in all three layouts.
            s.add(11,"А","","а".repeat(900));
            s.add(12,"Б","","б".repeat(900));
            s.finish();
            assertTrue("Lost references must be reported",r.mergeStepsWithLostRefs>0);
            assertTrue(r.unverified);
            assertTrue("Second original note lost for layout "+java.util.Arrays.toString(layout),
                r.blockNotes.stream().anyMatch(n->n.contains("Второй факт [#12]")));
            assertTrue("Independent note missing from expanded report",r.expandedNotes.contains("Второй факт [#12]"));
            assertTrue(r.expandedNotes.length()<=AnalystExpandedNotes.CAP);
            assertEquals(1800,r.chars);
        }
    }
    @Test public void oversizedBodyIsReadWithoutOversizedCursorWindowRow()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        java.io.File file=new java.io.File(ctx.getCacheDir(),"qa_large_"+UUID.randomUUID()+".db");
        String body="я".repeat(1100000)+"😀"+(char)0+"конец";
        try{
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,date_text TEXT,body TEXT)");
                db.execSQL("INSERT INTO messages VALUES(1,?,?,?)",new Object[]{"А","2026-01-01",body});
            }
            boolean[] tail={false};
            FullChatModelScan.Report r=FullChatModelScan.read(file,"Что в конце?",false,new AtomicBoolean(),p->{
                if(p.contains("конец"))tail[0]=true;
                assertTrue(p,p.indexOf(0)<0);
                return "Факт [#1]";
            },(a,b,c)->{});
            assertTrue(r.complete);
            assertEquals(1,r.rows);
            assertEquals(body.codePointCount(0,body.length()),r.totalChars);
            assertEquals(r.totalChars,r.chars);
            assertTrue("Tail after embedded NUL must reach inference",tail[0]);
            assertEquals(1,r.sources.size());
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void allTextAndAllLogicalBlocksAreReadWithoutChangingDatabase()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_full_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long first=db.stage(sql,"А","2026-01-01",String.join("",Collections.nCopies(10000,"я")),null,"");
            long second=db.stage(sql,"Б","2026-01-02",String.join("",Collections.nCopies(10000,"ю")),null,"");
            long third=db.stage(sql,"А","2026-01-03","😀конец",null,"");
            db.publishStaged(sql);
            List<Long> completed=new ArrayList<>();
            boolean[] speakersSeen={false,false,false};
            FullChatModelScan.Report report=FullChatModelScan.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),"Что произошло?",true,new AtomicBoolean(),p->{
                assertTrue(p.length()<=1300);
                if(p.contains("[#"+first+"] А |"))speakersSeen[0]=true;
                if(p.contains("[#"+second+"] Б |"))speakersSeen[1]=true;
                if(p.contains("[#"+third+"] А |"))speakersSeen[2]=true;
                StringBuilder note=new StringBuilder();for(Long id:FullChatModelScan.ids(p))note.append("[#").append(id).append("] ");
                return note.toString();
            },new FullChatModelScan.Progress(){
                public void update(long rows,long total,long blocks){}
                public void block(long index,String note){completed.add(index);}
            });
            assertTrue(report.complete);assertEquals(20006,report.totalChars);assertEquals(report.totalChars,report.chars);
            assertEquals(3,report.rows);assertEquals(3,report.blocks);
            assertTrue("First speaker must stay attached to its message ID",speakersSeen[0]);
            assertTrue("Second speaker must stay attached to its message ID",speakersSeen[1]);
            assertTrue("Third speaker must stay attached to its message ID",speakersSeen[2]);
            assertEquals(Arrays.asList(1L,2L,3L),completed);
            assertEquals(new LinkedHashSet<>(Arrays.asList(first,second,third)),FullChatModelScan.ids(report.notes));
            assertEquals(3,report.sources.size());assertEquals(3,db.totalMessages());
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void halfMillionCharactersRetainEvidenceFromThreeParticipantsBeforeLossyMerge()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_500k_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String[] names={"Анна","Борис","Вера"};
            String body=String.join("",Collections.nCopies(5000,"я"));
            long first=0,last=0;
            for(int i=0;i<100;i++){
                long id=db.stage(sql,names[i%3],"2026-01-01",body,null,"");
                if(i==0)first=id;last=id;
            }
            db.publishStaged(sql);
            FullChatModelScan.Report report=FullChatModelScan.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),"Какие участники?",false,new AtomicBoolean(),p->{
                // Deliberately lossy deterministic reduction. The raw-message
                // reference ledger must survive even if a merge retains one ID.
                Set<Long> refs=FullChatModelScan.ids(p);
                return refs.isEmpty()?"НЕТ":"[#"+refs.iterator().next()+"]";
            },(a,b,c)->{});
            assertTrue(report.complete);
            assertEquals(500000,report.chars);assertEquals(100,report.rows);
            assertEquals(50,report.blocks);
            assertEquals(100,report.independentRefs.size());
            assertEquals(100,report.sources.size());
            assertFalse(report.sourceLimitReached);
            final long initial=first,ending=last;
            assertTrue(report.sources.stream().anyMatch(x->x.id==initial&&x.author.equals("Анна")));
            assertTrue(report.sources.stream().anyMatch(x->x.id==ending&&x.author.equals("Анна")));
            for(String name:names)assertTrue(report.sources.stream().anyMatch(x->x.author.equals(name)));
            assertEquals(100,db.totalMessages());
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void embeddedNulAndEmojiDoNotTruncateFullScanOrCharacterCount()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_unicode_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String body="до"+(char)0+"после😀";
            long id=db.stage(sql,"А","2026-01-01",body,null,"");
            db.publishStaged(sql);
            List<String> prompts=new ArrayList<>();
            FullChatModelScan.Report report=FullChatModelScan.read(ctx.getDatabasePath(DeepChatContext.dbName(key)),"Что после?",true,new AtomicBoolean(),p->{
                prompts.add(p);return "[#"+id+"]";
            },(a,b,c)->{});
            assertEquals(body.codePointCount(0,body.length()),report.totalChars);
            assertEquals(report.totalChars,report.chars);
            assertTrue(report.complete);
            assertTrue(prompts.stream().anyMatch(p->p.contains("после😀")));
            assertFalse(prompts.stream().anyMatch(p->p.indexOf(0)>=0));
            assertEquals(1,db.totalMessages());
        }finally{db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));}
    }
}
