package org.openarchive.telegram;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;
public class DeepChatContextIntegrationTest {
    @Test public void missingFtsTopicCueDoesNotMaskSpecificFact(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="no_fts_cues_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            for(int i=0;i<20;i++)db.stage(sql,"А","2026-02-01 10:00","Встреча",null,"");
            long fact=db.stage(sql,"Б","2026-02-02 12:45","В библиотеке на Лесной, кабинет 42",null,"");
            for(int i=0;i<20;i++)db.stage(sql,"А","2026-02-03 10:00","Встреча",null,"");
            db.publishStaged(sql);
            sql.execSQL("DROP TABLE messages_fts");
            DeepChatContext found=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"Где встреча в библиотеке?",new AtomicBoolean());
            assertTrue(found.method,found.method.contains("буквальный"));
            assertFalse(found.method,found.method.contains("BM25"));
            assertTrue("Specific evidence must not be masked by generic topic cues",
                found.sources.stream().anyMatch(x->x.id==fact&&x.body.contains("кабинет 42")));
            assertTrue(DeepChatContext.sentSource(found.compactPrompt("Где встреча в библиотеке?",false),fact));
            assertTrue(found.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(41,found.total);
            try(android.database.Cursor cursor=sql.rawQuery("SELECT count(*) FROM messages",null)){
                assertTrue(cursor.moveToFirst());assertEquals(41,cursor.getInt(0));
            }
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void missingFtsIndexUsesReadOnlyLiteralEvidence(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="no_fts_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"А","2026-02-01 10:00","Обычная запись",null,"");
            long id=db.stage(sql,"Б","2026-02-02 12:45","Встреча в библиотеке",null,"");
            db.publishStaged(sql);
            sql.execSQL("DROP TABLE messages_fts");
            DeepChatContext found=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"Когда встреча в библиотеке?",new AtomicBoolean());
            assertTrue(found.method,found.hasTopicEvidence);
            assertTrue(found.method,found.method.contains("буквальный"));
            assertTrue(found.sources.stream().anyMatch(x->x.id==id&&x.body.contains("библиотеке")));
            assertTrue(found.compactPrompt("Когда встреча в библиотеке?",false).contains("2026-02-02 12:45"));
            try(android.database.Cursor cursor=sql.rawQuery("SELECT count(*) FROM messages",null)){
                assertTrue(cursor.moveToFirst());assertEquals(2,cursor.getInt(0));
            }
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void longMessagePrefersCompoundEvidenceOverEarlyGenericMention(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="excerpt_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String body="Наташа. "+"обычный текст ".repeat(600)+"Она вышла замуж в 1813 году.";
            long id=db.stage(sql,"QA","2026-02-01 12:00",body,null,"");
            db.publishStaged(sql);
            String question="Когда Наташа вышла замуж?";
            DeepChatContext found=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),question,new AtomicBoolean(),true);
            assertTrue(found.method,found.sources.stream().anyMatch(x->x.id==id&&x.body.contains("1813")));
            assertTrue(found.compactPrompt(question,false).contains("1813"));
            assertTrue(DeepChatContext.sentSource(found.compactPrompt(question,false),id));
            assertEquals(1,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void focusedRankingFindsRareCompoundEvidenceBeyondEdgeBudget(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="focus_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long target=0;
            sql.beginTransaction();
            try{
                for(int i=1;i<=10001;i++){
                    long id=db.stage(sql,"QA","2026-02-01 12:00",
                        i==5001?"Наташа вышла замуж в 1813 году.":"Наташа беседовала с подругой",null,"");
                    if(i==5001)target=id;
                }
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
            String question="Когда Наташа вышла замуж?";
            DeepChatContext found=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),question,new AtomicBoolean(),true);
            final long expected=target;
            assertTrue(found.method,found.method.contains("BM25"));
            assertFalse(found.priority.isEmpty());
            assertEquals("Focused compound evidence should be the first candidate",expected,found.priority.get(0).longValue());
            assertTrue(DeepChatContext.sentSource(found.compactPrompt(question,false),expected));
            assertTrue(found.sources.stream().anyMatch(x->x.id==expected&&x.body.contains("1813")));
            assertTrue(found.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(10001,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void longFollowupFindsSpecificMessageWithoutRanker(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="followup_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String[] names={"Анна","Борис","Виктор","Галина","Дмитрий","Елена","Жанна","Константин"};
            long target=0;
            for(int i=0;i<101;i++){
                String body=i==50?"Встреча в библиотеке в 17:45":names[i%names.length]+" обычная запись";
                long id=db.stage(sql,"QA","2026-02-01 12:00",body,null,"");
                if(i==50)target=id;
            }
            db.publishStaged(sql);
            String topic="Анна Борис Виктор Галина Дмитрий Елена Жанна Константин Леонид Марина Николай Олег Павел Роман Сергей";
            String question=topic+"\nКогда встреча в библиотеке?";
            DeepChatContext found=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),question,new AtomicBoolean(),false);
            final long expected=target;
            assertTrue("Clarification must be retrieved even with BM25 disabled: "+found.method,
                found.sources.stream().anyMatch(x->x.id==expected&&x.body.contains("17:45")));
            assertTrue(found.hasTopicEvidence);
            assertTrue(found.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(101,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void explicitReplyTargetIsRetrievedEvenFarAway() {
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long target=db.stage(sql,"A","2026-01-01 10:00","Да, договорились на пятницу",null,"");
            db.stageTelegramId(sql,target,1001);
            for(int i=0;i<40;i++)db.stage(sql,"A","2026-01-02 10:00","Другой разговор "+i,null,"");
            long answer=db.stage(sql,"B","2026-01-03 10:00","Заберу ноутбук",null,"");
            db.stageTelegramId(sql,answer,1002);db.stageReply(sql,answer,1001);
            db.publishStaged(sql);
            try(android.database.Cursor link=sql.rawQuery("SELECT target_message_id FROM message_replies WHERE message_id=?",new String[]{Long.toString(answer)})){
                assertTrue("Telegram reply must be persisted",link.moveToFirst());
                assertEquals("Reply must resolve to original message",target,link.getLong(0));
            }
            DeepChatContext result=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean());
            assertTrue("Distant replied-to message missing: "+result.method,result.sources.stream().anyMatch(x->x.id==target));
            assertTrue("Topic search hit missing: "+result.method,result.sources.stream().anyMatch(x->x.id==answer));
            assertTrue("Reply provenance missing: "+result.method,result.method.contains("ответы Telegram"));
            String fast=result.compactPrompt("ноутбук",false);
            assertTrue(DeepChatContext.sentSource(fast,target));
            assertTrue(DeepChatContext.sentSource(fast,answer));
            assertEquals(42,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void retrievalUsesRealFtsAndAdjacentMessagesWithoutMutation(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"A","2026-01-01 10:00","Начало",null,"");
            long target=db.stage(sql,"B","2026-01-01 10:01","Купил ноутбук",null,"");
            db.stage(sql,"A","2026-01-01 10:02","Отлично",null,"");
            db.publishStaged(sql);
            DeepChatContext answer=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean());
            assertEquals(3,answer.total);assertEquals(3,answer.sources.size());
            assertTrue(answer.sources.stream().anyMatch(row->row.id==target));
            assertTrue(answer.prompt("ноутбук").contains("Купил ноутбук"));
            assertEquals(3,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }

    @Test public void temporalQuestionGetsBeginningMiddleAndEndWithoutLexicalMatches(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_time_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long[] ids=new long[101];
            for(int i=0;i<ids.length;i++)ids[i]=db.stage(sql,"QA","2026-01-01","Запись "+i,null,"");
            db.publishStaged(sql);
            DeepChatContext context=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"Как менялось общение со временем?",new AtomicBoolean());
            for(int i:new int[]{0,25,50,75,100})assertTrue("Timeline sample missing "+i,context.sources.stream().anyMatch(x->x.id==ids[i]));
            assertTrue(context.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertTrue(context.method.contains("порядку импорта"));
            String compact=context.compactPrompt("Как менялось общение со временем?",false);
            for(int i:new int[]{0,50,100})assertTrue("Compact timeline sample missing "+i,DeepChatContext.sentSource(compact,ids[i]));
            assertEquals(101,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void largeRelationshipArchiveKeepsTopicEvidenceAndReportsTimings(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="speed_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            sql.beginTransaction();
            long target=0;
            try{
                for(int i=0;i<10000;i++){
                    long id=db.stage(sql,i%2==0?"А":"Б","2026-02-01 12:00",
                        i==5200?"Я люблю тебя":i==8200?"Прости, я был неправ":"Обычная запись "+i,null,"");
                    if(i==5200)target=id;
                }
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
            long start=android.os.SystemClock.elapsedRealtime();
            DeepChatContext romance=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"Какие признания в любви встречались?",new AtomicBoolean());
            long romanceMs=android.os.SystemClock.elapsedRealtime()-start;
            assertEquals(10000,romance.total);
            final long expected=target;
            assertTrue("Rare central relationship evidence was missed",romance.sources.stream().anyMatch(x->x.id==expected));
            assertTrue("Fast mode must preserve rare evidence",DeepChatContext.sentSource(romance.compactPrompt("Какие признания в любви встречались?",false),expected));
            start=android.os.SystemClock.elapsedRealtime();
            DeepChatContext behavior=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"Какие конфликты были в отношениях?",new AtomicBoolean());
            long behaviorMs=android.os.SystemClock.elapsedRealtime()-start;
            assertEquals(10000,behavior.total);assertTrue(behavior.facts.contains("А = 5000"));assertTrue(behavior.facts.contains("Б = 5000"));
            assertTrue(behavior.sources.stream().anyMatch(x->x.body.contains("Прости")));
            assertTrue(romance.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(10000,db.totalMessages());
            android.util.Log.i("AnalystPerf","10000 rows: romance_ms="+romanceMs+" behavior_ms="+behaviorMs);
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void commonTopicDoesNotHideImportantMiddleMessage(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_middle_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            long target=0;
            sql.beginTransaction();
            try{
                for(int i=1;i<=1000;i++){
                    String body=i==501?"Ноутбук стоит 54000 рублей.":(i<=12||i>=990)?"Ноутбук":"Обычная запись "+i;
                    long id=db.stage(sql,i%2==0?"Борис":"Анна","2026-02-01 12:00",body,null,"");
                    if(i==501)target=id;
                }
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
            DeepChatContext context=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean());
            final long expected=target;
            assertTrue("Interior indexed hit must survive common edge matches: expected #"+expected+
                ", got "+context.sources.stream().map(x->Long.toString(x.id)).collect(java.util.stream.Collectors.joining(","))+
                ", method="+context.method,context.sources.stream().anyMatch(x->x.id==expected&&x.author.equals("Анна")&&x.body.contains("54000")));
            assertTrue(context.method.contains("середины архива"));
            assertTrue("Compact answer must see important middle evidence",
                DeepChatContext.sentSource(context.compactPrompt("ноутбук",false),expected));
            assertTrue(context.sources.size()<=DeepChatContext.MAX_SOURCES);
            assertEquals(1000,db.totalMessages());
            DeepChatContext cancelled=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean(true));
            assertTrue(cancelled.sources.isEmpty());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void longMatchingMessagePreservesRelevantExcerpt(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_long_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String body=String.join("",java.util.Collections.nCopies(300,"Обычный текст. "))+" Ноутбук стоит 54000 рублей.";
            long target=db.stage(sql,"QA","2026-02-01",body,null,"");
            db.publishStaged(sql);
            DeepChatContext context=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean());
            String prompt=context.compactPrompt("ноутбук",false);
            assertTrue(DeepChatContext.sentSource(prompt,target));
            assertTrue(prompt.contains("54000"));
            assertEquals(1,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void evidenceAfterFormer32kLimitSurvivesCompactPrompt(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_verylong_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String body=String.join("",java.util.Collections.nCopies(3000,"Обычный текст. "))+
                "📌 Ноутбук стоит 54000 рублей.";
            assertTrue(body.indexOf("Ноутбук")>32768);
            long id=db.stage(sql,"Анна","2026-02-01",body,null,"");db.publishStaged(sql);
            DeepChatContext context=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"ноутбук",new AtomicBoolean());
            assertTrue(context.sources.stream().anyMatch(x->x.id==id&&x.author.equals("Анна")&&x.body.contains("54000")&&x.body.length()<=321));
            assertTrue(context.compactPrompt("ноутбук",false).contains("54000"));
            assertEquals(1,db.totalMessages());
            DeepChatContext synonym=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"laptop",new AtomicBoolean());
            assertTrue("Indexed synonym must recover actual long-message excerpt",
                synonym.sources.stream().anyMatch(x->x.id==id&&x.body.contains("54000")));
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void noTopicHitsAreNotTreatedAsEvidence(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="deep_none_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            db.stage(sql,"А","2026-02-01","Мы купили яблоки",null,"");
            db.stage(sql,"Б","2026-02-02","Спасибо",null,"");
            db.publishStaged(sql);
            DeepChatContext none=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"космодром",new AtomicBoolean());
            assertFalse(none.hasTopicEvidence);
            assertFalse(none.sources.isEmpty());
            DeepChatContext match=DeepChatContext.read(c.getDatabasePath(DeepChatContext.dbName(key)),"яблоки",new AtomicBoolean());
            assertTrue(match.hasTopicEvidence);
            assertFalse(DualAnalystContext.combine("a",match,"b",none).context.hasTopicEvidence);
            assertEquals(2,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
    @Test public void optimizedFactsMatchReferenceScannerOnLargeMessages(){
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key="fast_facts_"+UUID.randomUUID().toString().replace("-","");
        MessageDb db=new MessageDb(c,key);
        try{
            SQLiteDatabase sql=db.getWritableDatabase();
            String[] names={"А"," А ","Б","","Неизвестный отправитель"};
            String[] dates={"2026-02-01 12:00","bad","2026-02-03","2026-02-04 20:00","2026-02-02 12:30"};
            String body=String.join("",java.util.Collections.nCopies(300,"Длинный текст. "));
            sql.beginTransaction();
            try{
                for(int i=0;i<1000;i++)db.stage(sql,names[i%5],dates[i%5],body,null,"");
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.publishStaged(sql);
            for(String question:new String[]{"Сколько сообщений?","Кто больше всего писал?","Кто меньше всего писал?","Сколько участников?","Сколько дней общались?","Самый активный день?","Самый долгий перерыв?","Сколько сообщений в активный день?","Самый активный час?","Сколько сообщений по выходным?"}){
                ChatQuestionAnalyst.Query q=ChatQuestionAnalyst.parse(question);
                ChatQuestionAnalyst.Accumulator reference=new ChatQuestionAnalyst.Accumulator(q);
                long start=android.os.SystemClock.elapsedRealtime();
                try(android.database.Cursor rows=sql.rawQuery("SELECT id,author,date_text,body FROM messages ORDER BY id",null)){
                    while(rows.moveToNext())reference.add(rows.getLong(0),rows.getString(1),rows.getString(2),rows.getString(3));
                }
                long baseline=android.os.SystemClock.elapsedRealtime()-start;
                start=android.os.SystemClock.elapsedRealtime();
                ChatQuestionAnalyst.Answer fast=ChatQuestionAnalyst.readOnly(c.getDatabasePath(DeepChatContext.dbName(key)),q,new AtomicBoolean());
                long optimized=android.os.SystemClock.elapsedRealtime()-start;
                assertNotNull(fast);
                assertEquals(question,reference.finish().text,fast.text);
                assertEquals(reference.finish().sources.size(),fast.sources.size());
                android.util.Log.i("AnalystPerf","facts "+q.kind+" reference_ms="+baseline+" optimized_ms="+optimized);
            }
            assertNull(ChatQuestionAnalyst.readOnly(c.getDatabasePath(DeepChatContext.dbName(key)),ChatQuestionAnalyst.parse("Сколько сообщений?"),new AtomicBoolean(true)));
            assertEquals(1000,db.totalMessages());
        }finally{db.close();c.deleteDatabase(DeepChatContext.dbName(key));}
    }
}
