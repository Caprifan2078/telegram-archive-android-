package org.openarchive.telegram;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

/** Public-domain text only, imported through the production Telegram HTML parser. */
@RunWith(AndroidJUnit4.class)
public class WarAndPeaceCorpusRegressionTest {
    @Test public void actualNovelImportAndLiteralQuestions() throws Exception {
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context test=InstrumentationRegistry.getInstrumentation().getContext();
        String key="novel_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(ctx.getCacheDir(),key);
        assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        try {
            File html=new File(folder,"messages.html");
            try(InputStream in=test.getAssets().open("war-and-peace/messages.html");
                OutputStream out=new FileOutputStream(html)){
                byte[] buffer=new byte[65536];int n;
                while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            long start=SystemClock.elapsedRealtime();
            int imported=TelegramImporter.importFiles(ctx.getContentResolver(),
                new DocumentFolder(ctx.getContentResolver(),folder),db,ignored->{});
            assertEquals(11247,imported);assertEquals(11247,db.totalMessages());
            Log.i("TG_ARCHIVE_BENCH","War and Peace import_ms="+(SystemClock.elapsedRealtime()-start)+" bytes="+html.length());
            int tested=0;
            AtomicBoolean cancelled=new AtomicBoolean(false);
            try(BufferedReader in=new BufferedReader(new InputStreamReader(
                    test.getAssets().open("war-and-peace/expected.tsv"),StandardCharsets.UTF_8))){
                String line;
                while((line=in.readLine())!=null){
                    String[] fields=line.split("\\t");
                    String term=fields[0];long messages=Long.parseLong(fields[1]),occurrences=Long.parseLong(fields[2]);
                    for(String q:new String[]{"Найди «"+term+"»","Сколько раз упоминали "+term+"?"}){
                        ChatQuestionAnalyst.Query query=ChatQuestionAnalyst.parse(q);
                        assertEquals(q,ChatQuestionAnalyst.Kind.TOPIC,query.kind);
                        ChatQuestionAnalyst.Answer answer=ChatQuestionAnalyst.readOnly(ctx.getDatabasePath("telegram_"+key+".db"),query,cancelled);
                        assertNotNull(q,answer);
                        if(messages==0){assertTrue(q,answer.sources.isEmpty());assertTrue(q,answer.text.contains("не найдено"));}
                        else{
                            assertTrue(q+": "+answer.text,answer.text.contains("»: "+messages+"."));
                            assertTrue(q+": "+answer.text,answer.text.contains("вхождений: "+occurrences+"."));
                            assertEquals(q,(int)Math.min(8,messages),answer.sources.size());
                            for(ChatQuestionAnalyst.Evidence source:answer.sources){
                                assertTrue(q,source.id>0);
                                assertTrue(q,source.author.startsWith("Том "));
                                assertTrue(q,AnalystLiteralSearch.fold(source.excerpt).contains(query.phrase));
                            }
                        }
                        tested++;
                    }
                }
            }
            assertEquals(60,tested);assertEquals(11247,db.totalMessages());
            cancelled.set(true);
            assertNull(ChatQuestionAnalyst.readOnly(ctx.getDatabasePath("telegram_"+key+".db"),
                ChatQuestionAnalyst.parse("Найди Пьер"),cancelled));
            Log.i("TG_ARCHIVE_BENCH","War and Peace literal_questions_passed="+tested+
                " java_heap_used_bytes="+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory()));
        }finally{db.close();ctx.deleteDatabase("telegram_"+key+".db");ArchiveFileImport.deleteTree(folder);}
    }

    @Test public void semanticQuestionsAreNotMisrepresentedAsExactCalculations(){
        String[] questions={
            "Кто такой Пьер Безухов?","За кого вышла замуж Наташа Ростова?","Как погиб Андрей Болконский?",
            "Как менялись взгляды Пьера?","Почему князь Андрей разочаровался в славе?",
            "Какую роль играет Платон Каратаев?","Почему Наташа увлеклась Анатолем?",
            "Что произошло на Бородинском поле?","Как Пьер оказался в плену?",
            "Что символизирует дуб?","Что означает небо Аустерлица?","Какова судьба Сони?",
            "Почему Кутузов оставил Москву?","Кого любил Николай Ростов?","Как Пьер познакомился с Наташей?",
            "Почему Андрей простил Анатоля?","Каким показан Наполеон?","Как изменилась княжна Марья?",
            "Что объединяет семьи Ростовых и Болконских?","Какую роль играет Элен?",
            "Почему Пьер вызвал Долохова на дуэль?","Каковы последствия дуэли?",
            "Почему Петя отправился на войну?","Что происходит с Петей Ростовым?",
            "Что Толстой говорит о ходе истории?","Какие изменения пережила Наташа?",
            "Как описан пожар Москвы?","Что значит свобода для Пьера?","Каков смысл эпилога?",
            "Какие события связывают Пьера и Каратаева?","Как роман показывает семью?",
            "Как Андрей относится к отцу?","В чем различие взглядов Андрея и Пьера?",
            "Почему князь Андрей уезжает из дома?","Как показано отношение к смерти?",
            "Что связывает Наташу с княжной Марьей?","Почему Раскольников убил старуху?",
            "Кто такой Шерлок Холмс в этом романе?","Как герои используют смартфоны?",
            "Какой космический корабль пилотирует Пьер?"
        };
        assertEquals(40,questions.length);
        for(String q:questions)assertEquals(q,ChatQuestionAnalyst.Kind.UNKNOWN,ChatQuestionAnalyst.parse(q).kind);
        // UNKNOWN only means routing to retrieval/model, NOT a successful answer.
    }
}
