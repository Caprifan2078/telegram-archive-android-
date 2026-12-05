package org.openarchive.telegram;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Verify append-only reimport and rejection of changed source rows preserve annotations. */
@RunWith(AndroidJUnit4.class)
public final class AnnotationReimportAuditTest {
    private static void stage(MessageDb db,SQLiteDatabase sql,boolean changed,boolean append){
        db.clearStage(sql);
        long first=db.stage(sql,"A","2026-01-01 10:00:00",changed?"Изменённый исходник":"Первый исходник",null,"");
        db.stageTelegramId(sql,first,101);
        long second=db.stage(sql,"B","2026-01-02 10:00:00","Второй исходник",null,"");
        db.stageTelegramId(sql,second,102);
        if(append){
            long third=db.stage(sql,"A","2026-01-03 10:00:00","Новое сообщение",null,"");
            db.stageTelegramId(sql,third,103);
        }
    }
    private static void verify(MessageDb db,SavedStore store,String key,long quoteId,int expected){
        assertEquals(expected,db.totalMessages());
        assertTrue(db.isFavorite(1));assertTrue(db.isPinned(2));
        assertTrue(db.isMessageCollapsed(2));assertFalse(db.isMessageCollapsed(1));
        assertEquals(MessageMark.BLUE,db.messageMark(1));assertEquals(MessageMark.NONE,db.messageMark(2));
        assertEquals(MessageMark.BLUE,db.page(0,1,"",false,"",false,false).get(0).mark);
        assertEquals(MessageMark.BLUE,db.pageAfter(0,1,"",false,"",false,false).get(0).mark);
        assertEquals(1,db.periods().size());
        ConversationPeriods.Chapter p=db.periods().get(0);
        assertEquals("Этап",p.name);assertEquals("Описание",p.note);
        assertEquals(1,p.start.messageId);assertEquals(2,p.start.offset);
        assertEquals(2,p.end.messageId);assertEquals(3,p.end.offset);
        assertEquals(1,db.relationshipEvents().size());
        assertEquals(1,db.relationshipEvents().get(0).anchorId);
        assertEquals("Событие",db.relationshipEvents().get(0).title);
        assertTrue(db.page(0,10,"",false,"",false,false).stream().anyMatch(m->m.id==1&&"Первый исходник".equals(m.body)));
        assertTrue(store.recent(200).stream().anyMatch(n->n.id==quoteId&&key.equals(n.originArchive)&&n.originMessageId==1&&"Цитата".equals(n.body)));
    }
    @Test public void appendAndRejectedMutationKeepUserAnnotationsAfterReopen(){
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="qa_reimport_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(ctx,key);SavedStore store=new SavedStore(ctx);
        long quoteId=-1;
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            stage(db,sql,false,false);db.publishStaged(sql);
            assertTrue(db.toggleFavorite(1));assertTrue(db.togglePinned(2));
            assertTrue(db.setMessageMark(1,MessageMark.BLUE));assertTrue(db.setMessageCollapsed(2,true));
            assertFalse(db.setMessageMark(99999,MessageMark.RED));
            db.addPeriod("Этап","Описание",new ConversationPeriods.Boundary(1,2),new ConversationPeriods.Boundary(2,3));
            db.addRelationshipEvent("Событие","Описание",1,2);
            quoteId=store.addQuote("Цитата",key,1);
            verify(db,store,key,quoteId,2);
            stage(db,sql,false,true);db.publishStaged(sql);
            verify(db,store,key,quoteId,3);
            stage(db,sql,true,true);
            try{db.publishStaged(sql);fail("Changing old message must be rejected");}
            catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("Повторный импорт"));}
            verify(db,store,key,quoteId,3);
            db.close();db=new MessageDb(ctx,key);
            verify(db,store,key,quoteId,3);
        }finally{
            if(quoteId>0)store.delete(quoteId);
            store.close();db.close();ctx.deleteDatabase("telegram_"+key+".db");
        }
    }
}
