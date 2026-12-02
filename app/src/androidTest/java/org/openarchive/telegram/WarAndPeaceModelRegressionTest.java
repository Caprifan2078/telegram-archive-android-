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
    @Test public void actualModelAnswersWithSupportingCitationsOrAbstains()throws Exception{
        Context ctx=InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context test=InstrumentationRegistry.getInstrumentation().getContext();
        String key="novel_model_"+UUID.randomUUID().toString().replace("-","");
        File folder=new File(ctx.getCacheDir(),key);assertTrue(folder.mkdirs());
        MessageDb db=new MessageDb(ctx,key);
        AnalystModelCatalog.Model spec=AnalystModelCatalog.MODELS[10];
        File model=AnalystModelCatalog.file(ctx.getNoBackupFilesDir(),10);
        boolean existed=model.exists(),networkChanged=false;
        AtomicBoolean cancel=new AtomicBoolean(false);
        try{
            File html=new File(folder,"messages.html");
            try(InputStream in=test.getAssets().open("war-and-peace/messages.html");OutputStream out=new FileOutputStream(html)){
                byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
            }
            assertEquals(11247,TelegramImporter.importFiles(ctx.getContentResolver(),
                new DocumentFolder(ctx.getContentResolver(),folder),db,ignored->{}));
            if(!existed)AnalystModelDownload.fetch(spec,model,cancel,n->{});
            assertTrue("Pinned model verification",AnalystModelDownload.matches(model,spec.size,spec.sha,cancel));
            networkChanged=true;
            shell("cmd connectivity airplane-mode enable");shell("svc wifi disable");shell("svc data disable");
            assertEquals("Airplane mode required","1",shell("settings get global airplane_mode_on"));
            assertEquals("Wi-Fi must be disabled","0",shell("settings get global wifi_on"));
            // Check the emulator's actual default route, not merely the airplane icon.
            String connectivity=shell("dumpsys connectivity");
            assertTrue("An active default network is still present",
                connectivity.contains("Active default network: none")||connectivity.contains("Active default network: null"));
            File database=ctx.getDatabasePath(DeepChatContext.dbName(key));
            Class<?> runtime=Class.forName("org.openarchive.telegram.LocalLlmRuntime");
            java.lang.reflect.Method generate=runtime.getMethod("generate",String.class,String.class,AtomicBoolean.class);
            // Expected fact AND independent evidence pattern. Keyword hits alone are not sufficient.
            String[][] cases={
                {"За кого вышла замуж княжна Марья в 1814 году?","никола[йя]|ростов","никола.{0,30}женил.{0,35}марь"},
                {"В каком году Наташа вышла замуж?","1813","наташа.{0,35}вышла замуж.{0,45}1813"},
                {"Сколько детей было у Наташи в 1820 году?","четыр|4|три.{0,40}(один|сын)","1820.{0,100}три дочери.{0,25}один сын"},
                {"Как звали солдата Каратаева?","платон","платон.{0,40}каратаев|каратаев.{0,40}платон"},
                {"С кем Пьер стрелялся на дуэли?","долохов","пьер.{0,45}долохов.{0,100}дуэл|долохов.{0,100}пистолет"},
                {"Какой город Каратаев назвал городам матью?","москв","москва.{0,20}городам мать"}
            };
            List<String> defects=new ArrayList<>();int passed=0;
            for(String[] item:cases){
                long begin=SystemClock.elapsedRealtime();
                DeepChatContext context=DeepChatContext.read(database,item[0],cancel);
                String prompt=context.prompt(item[0]);
                String answer=context.hasTopicEvidence?(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel):"";
                if(answer==null)answer="";
                Set<Long> ids=FullChatModelScan.ids(answer);
                boolean supported=false;
                for(String line:prompt.split("\\n")){
                    for(long id:ids)if(line.startsWith("[#"+id+"] ")&&match(line,item[2]))supported=true;
                }
                boolean ok=context.hasTopicEvidence&&match(answer,item[1])&&supported&&!ids.isEmpty()
                    &&DeepChatContext.unknownCitations(answer,prompt).isEmpty();
                if(ok)passed++;else defects.add(item[0]+" => "+DeepChatContext.clip(answer,800));
                Log.i("NovelNativeQA","question="+item[0]+" pass="+ok+" support="+supported+" sources="+context.sources.size()+
                    " ms="+(SystemClock.elapsedRealtime()-begin)+" answer="+DeepChatContext.clip(answer,1200));
            }
            for(String q:new String[]{"Кто такой Раскольников?","Кто такой Шерлок Холмс?"}){
                DeepChatContext context=DeepChatContext.read(database,q,cancel);
                boolean ok=!context.hasTopicEvidence;
                if(!ok){
                    String prompt=context.prompt(q);
                    String answer=(String)generate.invoke(null,model.getAbsolutePath(),prompt,cancel);
                    ok=match(answer,"недостаточно|нет сведений|нет информации|не упомина|не найден|не могу ответить|не представлен")
                        &&DeepChatContext.unknownCitations(answer,prompt).isEmpty();
                    Log.i("NovelNativeQA","trap="+q+" pass="+ok+" answer="+DeepChatContext.clip(answer,800));
                }else Log.i("NovelNativeQA","trap="+q+" pass=true no topical sources");
                if(ok)passed++;else defects.add("Unsupported question not rejected: "+q);
            }
            Log.i("NovelNativeQA","semantic_pass="+passed+"/8");
            assertEquals("Original novel not modified",11247,db.totalMessages());
            assertTrue(defects.toString(),defects.isEmpty());
        }finally{
            if(networkChanged){shell("cmd connectivity airplane-mode disable");shell("svc wifi enable");shell("svc data enable");}
            if(!existed)model.delete();db.close();ctx.deleteDatabase(DeepChatContext.dbName(key));ArchiveFileImport.deleteTree(folder);
        }
    }
}
