package org.openarchive.telegram;

import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import static org.junit.Assert.*;

/** Real recommended local model, production retrieval and prompt, public-domain novel only. */
@RunWith(AndroidJUnit4.class)
public class WarAndPeaceModelRegressionTest {
    private static String shell(String command)throws IOException{
        try(ParcelFileDescriptor fd=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);
            InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            return out.toString("UTF-8").trim();
        }
    }
    private static String fold(String s){return AnalystLiteralSearch.fold(s);}
    private static boolean match(String s,String regex){return Pattern.compile(regex).matcher(fold(s)).find();}
    /** Short-answer contract: citations are not part of the fact being evaluated. */
    private static boolean exactFact(String answer,String accepted){
        String value=fold(answer==null?"":answer.replaceAll("\\[#\\d+\\]",""))
            .replaceAll("^[\\s:;,.—–-]+|[\\s:;,.—–-]+$","");
        return Pattern.matches(accepted,value);
    }
    @Test public void rejectsWrongFactsWithCorrectLookingKeywordsAndCitationNumbers(){
        assertFalse(exactFact("У Наташи было двое детей [#412].","(?:четыре|четверо|4)(?: дет[ейя]*)?"));
        assertFalse(exactFact("Не в 1813, а в 1815 году.","(?:в )?1813(?: году| год| г)?"));
        assertFalse(exactFact("Не с Долоховым, а с Андреем.","(?:с )?долохов(?:ым)?"));
        assertFalse(exactFact("Она вышла замуж за Пьера. Николай Ростов был ее знакомым.","(?:за )?никола[йя] ростов[а]?"));
        assertTrue(exactFact("Четыре [#412].","(?:четыре|четверо|4)"));
        assertTrue(exactFact("В 1813 году [#7].","(?:в )?1813(?: году| год| г)?"));
        assertTrue(exactFact("С Долоховым [#123].","(?:с )?долохов(?:ым)?"));
        assertTrue(exactFact("За Николая Ростова [#45].","(?:за )?никола[йя] ростов[а]?"));
        // Run the actual new grader on Android BEFORE spending time downloading weights.
        assertEquals("федор долохов",NovelBenchmarkGrade.fold(" \tФёдор\u00a0Долохов\u2003 "));
        assertEquals("пьер",NovelBenchmarkGrade.fold("Пье́р"));
        assertEquals("николай",NovelBenchmarkGrade.fold("Никола́й"));
        assertTrue(NovelBenchmarkGrade.grade("Платон [#17]","[#17] Плато́н Каратаев","платон","платон.{0,40}каратаев").pass());
        assertFalse(NovelBenchmarkGrade.grade("Не Платон [#17]","[#17] Плато́н Каратаев","платон","платон.{0,40}каратаев").pass());
        assertTrue(NovelBenchmarkGrade.grade("17:45 [#901]","[#901] Аня | Встреча в 17:45.","17:45","встреча в 17:45").pass());
        assertTrue(NovelBenchmarkGrade.grade("Время: 17:45 [#901]","[#901] Аня | Встреча в 17:45.","17:45","встреча в 17:45").pass());
        assertFalse(NovelBenchmarkGrade.grade("Ответ: не 17:45, а 09:30 [#901]","[#901] Аня | Встреча в 17:45.","17:45","встреча в 17:45").pass());
        assertFalse(NovelBenchmarkGrade.grade("17:45 [#999]","[#901] Аня | Встреча в 17:45.","17:45","встреча в 17:45").pass());
    }
    // Diagnostic only: a multi-source question assembled without oracle IDs.
    // The existing strict single-fact gate remains unchanged.
    private static void blockProbe(File database, AnalystModelCatalog.Model spec, File model,
            java.lang.reflect.Method generate, AtomicBoolean cancel, String[][] cases)throws Exception{
        int[] indexes={1,5};
        LinkedHashMap<Long,DeepChatContext.Source> picked=new LinkedHashMap<>();
        for(int i:indexes){
            DeepChatContext c=DeepChatContext.read(database,cases[i][0],cancel);
            List<DeepChatContext.Source> ranked=c.compactSources();
            for(int j=0;j<Math.min(4,ranked.size());j++)picked.putIfAbsent(ranked.get(j).id,ranked.get(j));
        }
        FullChatModelScan.Report report=new FullChatModelScan.Report();
        String question="В каком году Наташа вышла замуж? Какой город Каратаев назвал городам матью? Два кратких факта, каждый отдельной строкой с источником.";
        FullChatModelScan.Session scan=new FullChatModelScan.Session(report,question,spec.shortContext(),true,spec.shortContext(),cancel,
            prompt->(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel),(rows,total,blocks)->{});
        StringBuilder original=new StringBuilder();
        List<DeepChatContext.Source> ordered=new ArrayList<>(picked.values());
        ordered.sort(Comparator.comparingLong(s->s.id));
        for(DeepChatContext.Source s:ordered){
            scan.add(s.id,s.author,s.date,s.body);
            original.append("[#").append(s.id).append("] ").append(s.body.replace("[#","［#").replace('\n',' ').replace('\r',' ')).append("\n");
        }
        scan.finish();
        int supported=0,passed=0;
        for(int i:indexes){
            NovelBenchmarkGrade.Result coverage=NovelBenchmarkGrade.grade("",original.toString(),cases[i][1],cases[i][2]);
            if(coverage.retrieved)supported++;
            boolean ok=false;
            for(String line:report.notes.split("\\r?\\n")){
                if(NovelBenchmarkGrade.grade(line,original.toString(),cases[i][1],cases[i][2]).pass())ok=true;
            }
            if(ok)passed++;
        }
        Log.i("NovelNativeQA","BLOCK_AB model="+spec.key+" candidates="+picked.size()+" support="+supported+"/2 pass="+passed+"/2 calls="+report.passes+" lost_ref_merges="+report.mergeStepsWithLostRefs+" unverified="+report.unverified+" answer="+DeepChatContext.clip(report.notes,1000));
    }
    @Test public void actualModelAnswersWithSupportingCitationsOrAbstains()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context test=InstrumentationRegistry.getInstrumentation().getContext();
        String key="novel_model_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        String requested=InstrumentationRegistry.getArguments().getString("analystModel","gemmae2baltprobe");
        AnalystModelCatalog.Model chosen=null;
        for(AnalystModelCatalog.Model item:AnalystModelCatalog.MODELS)if(item.key.equals(requested))chosen=item;
        assertNotNull("Unknown catalog model: "+requested,chosen);
        final AnalystModelCatalog.Model spec=chosen;
        File model=spec.file(ctx.getNoBackupFilesDir());
        Log.i("NovelNativeQA","model="+spec.key+" weight_bytes="+spec.size+" sha256="+spec.sha);
        boolean existed=model.exists(),networkChanged=false;
        AtomicBoolean cancel=new AtomicBoolean(false);
        try{
            File html=new File(folder,"messages.html");
            try(InputStream in=test.getAssets().open("war-and-peace/messages.html");OutputStream out=new FileOutputStream(html)){
                byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            assertEquals(11247,TelegramImporter.importFiles(ctx.getContentResolver(),
                new DocumentFolder(ctx.getContentResolver(),folder),db,ignored->{}));
            long downloadStart=SystemClock.elapsedRealtime();
            if(!existed)AnalystModelDownload.fetch(spec,model,cancel,n->{});
            Log.i("NovelNativeQA","model="+spec.key+" download_ms="+(SystemClock.elapsedRealtime()-downloadStart));
            assertTrue("Pinned model verification",AnalystModelDownload.matches(model,spec.size,spec.sha,cancel));
            networkChanged=true;
            shell("cmd connectivity airplane-mode enable");shell("svc wifi disable");shell("svc data disable");
            assertEquals("Airplane mode required","1",shell("settings get global airplane_mode_on"));
            assertEquals("Wi-Fi must be disabled","0",shell("settings get global wifi_on"));
            // The platform may need time to tear down a network. Inspect the actual
            // default network via the Android API, not an OEM-dependent dumpsys string.
            boolean offlineVerified=false;
            android.app.UiAutomation automation=InstrumentationRegistry.getInstrumentation().getUiAutomation();
            automation.adoptShellPermissionIdentity(android.Manifest.permission.ACCESS_NETWORK_STATE);
            try{
                android.net.ConnectivityManager cm=(android.net.ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
                if(cm!=null){
                    for(int i=0;i<30;i++){
                        if(cm.getActiveNetwork()==null){offlineVerified=true;break;}
                        SystemClock.sleep(500);
                    }
                    Log.i("NovelNativeQA","offline_verified="+offlineVerified+" active_network="+cm.getActiveNetwork());
                }
            }catch(SecurityException unavailable){
                Log.w("NovelNativeQA","Offline API check unavailable",unavailable);
            }finally{automation.dropShellPermissionIdentity();}
            if(!offlineVerified){
                for(String line:shell("dumpsys connectivity").split("\\n")){
                    if(line.toLowerCase(Locale.ROOT).contains("default network"))Log.i("NovelNativeQA","network_diagnostic="+line.trim());
                }
                // Do not lose the answer-quality diagnostics. Fail the gate after
                // inference, and mark these answers as not independently offline-verified.
            }
            File database=ctx.getDatabasePath(DeepChatContext.dbName(key));
            Class<?> runtime=Class.forName("org.openarchive.telegram.LocalLlmRuntime");
            java.lang.reflect.Method generate=runtime.getMethod("generate",String.class,String.class,AtomicBoolean.class);
            // Expected fact AND independent evidence pattern. Keyword hits alone are not sufficient.
            String[][] cases={
                {"За кого вышла замуж княжна Марья в 1814 году?","(?:за )?никола[йя] ростов[а]?","никола.{0,30}женил.{0,35}марь"},
                {"В каком году Наташа вышла замуж?","(?:в )?1813(?: году| год| г)?|наташа вышла замуж ранней весной 1813 года","наташа.{0,35}вышла замуж.{0,45}1813"},
                {"Сколько детей было у Наташи в 1820 году?","(?:четыре|четверо|4)(?: (?:детей|ребенка))?|три дочери и один сын|3 дочери и 1 сын|(?:в 1820 году у нее было|у наташи в 1820 году было) три дочери и один сын(?:, которого она страстно желала и теперь сама кормила)?","1820.{0,100}три дочери.{0,25}один сын"},
                {"Как звали солдата Каратаева?","платон(?: каратаев)?","платон.{0,40}каратаев|каратаев.{0,40}платон"},
                {"С кем Пьер стрелялся на дуэли?","(?:пьер стрелялся на дуэли )?(?:с )?(?:федор(?:ом)? )?долохов(?:ым)?","пьер.{0,45}долохов.{0,100}дуэл|долохов.{0,100}пистолет"},
                {"Какой город Каратаев назвал городам матью?","москв[ауы]","москва.{0,20}городам мать"}
            };
            List<String> defects=new ArrayList<>();int passed=0;
            // Controlled evidence distinguishes retrieval failure from the model's
            // own inability to use a supplied source. The counterfactual times are
            // synthetic and never claimed to come from the novel.
            String[][] controls={
                {"Во сколько встреча в чате?","17:45","Встречу перенесли на 17:45.","[#901]"},
                {"Во сколько встреча в чате?","09:30","Встречу перенесли на 09:30.","[#902]"}
            };
            int controlsPassed=0;
            for(String[] item:controls){
                String prompt="Ответь только временем и ссылкой на источник.\n"+item[3]+" Аня | "+item[2]+"\nВопрос: "+item[0];
                long started=SystemClock.elapsedRealtime();
                Log.i("NovelNativeQA","model="+spec.key+" starting_control="+item[1]);
                String answer=(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel);
                Log.i("NovelNativeQA","model="+spec.key+" raw_control="+item[1]+" answer="+DeepChatContext.clip(answer,1200));
                boolean ok=NovelBenchmarkGrade.grade(answer,prompt,Pattern.quote(item[1]),Pattern.quote(NovelBenchmarkGrade.fold(item[2]))).pass();
                if(ok)controlsPassed++;else defects.add("Controlled source "+item[1]+" => "+DeepChatContext.clip(answer,800));
                Log.i("NovelNativeQA","model="+spec.key+" control="+item[1]+" pass="+ok+" ms="+(SystemClock.elapsedRealtime()-started)+" pss_kib="+android.os.Debug.getPss()+" answer="+DeepChatContext.clip(answer,1200));
            }
            Log.i("NovelNativeQA","model="+spec.key+" controlled_pass="+controlsPassed+"/2");
            // Reference locations fixed from the pinned complete corpus before running models.
            // Oracle results are separate diagnostics; NEVER count them as real retrieval passes.
            long[] oracleIds={10608,10703,10703,9073,3724,9073};
            int caseIndex=0,oracleAttempted=0,oraclePassed=0,retrievedCount=0;
            for(String[] item:cases){
                long oracleId=oracleIds[caseIndex++];
                long begin=SystemClock.elapsedRealtime();
                DeepChatContext context=DeepChatContext.read(database,item[0],cancel);
                String question=item[0]+" Ответь кратким фактом и номером подтверждающей цитаты.";
                String prompt=context.compactPrompt(question,false);
                Log.i("NovelNativeQA","model="+spec.key+" starting="+item[0]+" prompt_chars="+prompt.length()+" pss_kib="+android.os.Debug.getPss());
                NovelBenchmarkGrade.Result before=NovelBenchmarkGrade.grade("",prompt,item[1],item[2]);
                StringBuilder allEvidence=new StringBuilder();
                for(DeepChatContext.Source s:context.compactSources())allEvidence.append("[#").append(s.id).append("] ").append(s.body.replace("[#","［#").replace('\n',' ').replace('\r',' ')).append("\n");
                NovelBenchmarkGrade.Result fullCoverage=NovelBenchmarkGrade.grade("",allEvidence.toString(),item[1],item[2]);
                Log.i("NovelNativeQA","SOURCE_COVERAGE model="+spec.key+" compact="+before.retrieved+" all_candidates="+fullCoverage.retrieved+" all_ids="+fullCoverage.evidenceIds);
                Log.i("NovelNativeQA","model="+spec.key+" retrieval_support="+before.retrieved+" evidence_ids="+before.evidenceIds);
                for(Map.Entry<Long,String> source:NovelBenchmarkGrade.sources(prompt).entrySet())
                    Log.i("NovelNativeQA","model="+spec.key+" source_id="+source.getKey()+" text="+source.getValue());
                String answer=context.hasTopicEvidence?(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel):"";
                if(answer==null)answer="";
                Log.i("NovelNativeQA","model="+spec.key+" raw_question="+item[0]+" answer="+DeepChatContext.clip(answer,1200));
                NovelBenchmarkGrade.Result grade=NovelBenchmarkGrade.grade(answer,prompt,item[1],item[2]);
                boolean supported=grade.cited;
                boolean ok=context.hasTopicEvidence&&grade.pass();
                Log.i("NovelNativeQA","model="+spec.key+" verdict="+grade.status()+" fact="+grade.fact+
                    " retrieved="+grade.retrieved+" cited="+grade.cited+" known="+grade.known+
                    " evidence_ids="+grade.evidenceIds+" cited_ids="+grade.citedIds);
                if(ok)passed++;else defects.add(item[0]+" => "+DeepChatContext.clip(answer,800));
                if(grade.retrieved)retrievedCount++;
                // Keep oracle inference bounded to failures; same actual local model.
                if(!ok&&!cancel.get()){
                    String evidence="";
                    try(android.database.sqlite.SQLiteDatabase read=android.database.sqlite.SQLiteDatabase.openDatabase(
                        database.getAbsolutePath(),null,android.database.sqlite.SQLiteDatabase.OPEN_READONLY);
                        android.database.Cursor cursor=read.rawQuery("SELECT body FROM messages WHERE id=?",new String[]{Long.toString(oracleId)})){
                        if(cursor.moveToFirst())evidence=cursor.getString(0);
                    }
                    String normalized=NovelBenchmarkGrade.fold(evidence);
                    java.util.regex.Matcher hit=Pattern.compile(item[2]).matcher(normalized);
                    if(hit.find()){
                        int from=Math.max(0,hit.start()-24),end=Math.min(normalized.length(),Math.max(hit.end()+24,from+180));
                        String snippet=normalized.substring(from,end);
                        String oraclePrompt="Ответь кратким фактом и ссылкой [#"+oracleId+"]. Только по источнику.\n[#"+oracleId+"] Роман | "+snippet+"\nВопрос: "+item[0]+"\nОтвет:";
                        NovelBenchmarkGrade.Result ready=NovelBenchmarkGrade.grade("",oraclePrompt,item[1],item[2]);
                        if(ready.retrieved){
                            oracleAttempted++;
                            long oracleStart=SystemClock.elapsedRealtime();
                            String oracleAnswer=(String)generate.invoke(null,model.getAbsolutePath(),oraclePrompt,cancel);
                            NovelBenchmarkGrade.Result oracleGrade=NovelBenchmarkGrade.grade(oracleAnswer,oraclePrompt,item[1],item[2]);
                            if(oracleGrade.pass())oraclePassed++;
                            Log.i("NovelNativeQA","ORACLE model="+spec.key+" question="+item[0]+" source="+oracleId+" verdict="+oracleGrade.status()+" original="+grade.status()+" ms="+(SystemClock.elapsedRealtime()-oracleStart)+" answer="+DeepChatContext.clip(oracleAnswer==null?"":oracleAnswer,800));
                        }else Log.i("NovelNativeQA","ORACLE_UNAVAILABLE id="+oracleId+" clipped evidence");
                    }else Log.i("NovelNativeQA","ORACLE_UNAVAILABLE id="+oracleId+" expected evidence not matched");
                }
                Log.i("NovelNativeQA","model="+spec.key+" question="+item[0]+" pass="+ok+" support="+supported+" sources="+context.sources.size()+
                    " ms="+(SystemClock.elapsedRealtime()-begin)+" pss_kib="+android.os.Debug.getPss()+" answer="+DeepChatContext.clip(answer,1200));
            }
            Log.i("NovelNativeQA","MODEL_AB model="+spec.key+" real_support="+retrievedCount+"/6 real_pass="+passed+"/6 oracle_failed_cases="+oraclePassed+"/"+oracleAttempted);
            for(String q:new String[]{"Кто такой Раскольников?","Кто такой Шерлок Холмс?"}){
                DeepChatContext context=DeepChatContext.read(database,q,cancel);
                boolean ok=!context.hasTopicEvidence;
                if(!ok){
                    String question=q+" Если в архиве нет ответа, напиши только: Недостаточно сведений.";
                    String prompt=spec.shortContext()?context.compactPrompt(question,false):context.prompt(question);
                    String answer=(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel);
                    Log.i("NovelNativeQA","model="+spec.key+" raw_trap="+q+" answer="+DeepChatContext.clip(answer,1200));
                    ok=exactFact(answer,"недостаточно сведений|нет сведений|нет информации|недостаточно информации|в архиве нет сведений")
                        &&FullChatModelScan.ids(answer).isEmpty();
                    Log.i("NovelNativeQA","trap="+q+" pass="+ok+" answer="+DeepChatContext.clip(answer,800));
                }else Log.i("NovelNativeQA","trap="+q+" pass=true no topical sources");
                if(ok)passed++;else defects.add("Unsupported question not rejected: "+q);
            }
            Log.i("NovelNativeQA","model="+spec.key+" semantic_pass="+passed+"/8");
            try{blockProbe(database,spec,model,generate,cancel,cases);}
            catch(Exception e){Log.e("NovelNativeQA","BLOCK_AB model="+spec.key+" diagnostic failed",e);}
            assertEquals("Original novel not modified",11247,db.totalMessages());
            if(!offlineVerified)defects.add("Offline isolation not independently verified; answer-quality results are diagnostic only");
            assertTrue(defects.toString(),defects.isEmpty());
        }finally{
            if(networkChanged){shell("cmd connectivity airplane-mode disable");shell("svc wifi enable");shell("svc data enable");}
            if(!existed)model.delete();db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(folder);
        }
    }
}
