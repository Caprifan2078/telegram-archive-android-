package org.openarchive.telegram;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.SamplerConfig;
import com.google.ai.edge.litertlm.LogSeverity;
import com.google.ai.edge.litertlm.ThinkingConfig;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

/** Opt-in local model build; LiteRT-LM 0.18.0. CPU-first, one engine at a time. */
public final class LocalLlmRuntime {
    // Native code aborts the process on missing getters. Fail in Java instead.
    static void verifySamplerAbi(){
        try{
            java.lang.reflect.Method topK=SamplerConfig.class.getMethod("getTopK");
            if(topK.getReturnType()!=int.class||java.lang.reflect.Modifier.isStatic(topK.getModifiers()))
                throw new NoSuchMethodException("getTopK()I");
        }catch(ReflectiveOperationException bad){
            throw new IllegalStateException("LiteRT-LM JNI ABI mismatch: SamplerConfig.getTopK()I",bad);
        }
    }
    private static Engine open(String path,int contextTokens){return open(path,contextTokens,false);}
    private static Engine open(String path,int contextTokens,boolean vision){
        verifySamplerAbi();
        Engine.Companion.setNativeMinLogSeverity(LogSeverity.ERROR);
        String modelName=new java.io.File(path).getName();
        int threads=(memorySensitive(modelName)&&!modelName.equals("analyst-qwen17.litertlm")||AnalystChatTemplate.lfmMemoryProbe(modelName))?1:2;
        Backend cpu=new Backend.CPU(threads,null);
        try{return initialize(path,contextTokens,vision,cpu);}
        catch(RuntimeException failure){
            // A missing decoder section can be a backend constraint, not a bad
            // download. Probe GPU only for this exact known candidate and error.
            if(vision||!modelName.equals("analyst-gemma4skillsafe.litertlm")
                    ||!missingCpuDecoder(failure))throw failure;
            android.util.Log.i("AnalystRuntime","Skillsafe CPU decoder unavailable; trying GPU backend");
            try{return initialize(path,contextTokens,false,new Backend.GPU());}
            catch(RuntimeException|LinkageError gpuFailure){
                if(gpuFailure!=failure)gpuFailure.addSuppressed(failure);
                throw gpuFailure;
            }
        }
    }
    private static boolean missingCpuDecoder(Throwable error){
        for(Throwable cause=error;cause!=null;cause=cause.getCause()){
            String message=cause.getMessage();
            if(message!=null&&message.contains("tf_lite_prefill_decode")&&message.contains("not found"))return true;
            if(cause.getCause()==cause)break;
        }
        return false;
    }
    private static Engine initialize(String path,int contextTokens,boolean vision,Backend backend){
        Engine engine=new Engine(new EngineConfig(path,backend,vision?new Backend.CPU(2,null):null,null,contextTokens,vision?1:null,":nocache",null));
        try{
            engine.initialize();
            return engine;
        }catch(RuntimeException|LinkageError failure){
            try{engine.close();}catch(RuntimeException|LinkageError closeFailure){if(closeFailure!=failure)failure.addSuppressed(closeFailure);}
            throw failure;
        }
    }
    private static String infer(Engine engine,String prompt,int outputLimit,AtomicBoolean cancel,boolean preserveThinking)throws InterruptedException{return infer(engine,prompt,outputLimit,cancel,preserveThinking,null);}
    private static String infer(Engine engine,String prompt,int outputLimit,AtomicBoolean cancel,boolean preserveThinking,byte[] image)throws InterruptedException{
        return infer(engine,prompt,outputLimit,cancel,preserveThinking,image,null);
    }
    private static String infer(Engine engine,String prompt,int outputLimit,AtomicBoolean cancel,boolean preserveThinking,byte[] image,String template)throws InterruptedException{
        if(cancel.get())throw new InterruptedException();
        ConversationConfig config=new ConversationConfig(null,Collections.emptyList(),Collections.emptyList(),
            new SamplerConfig(20,0.85,0.2,0),false,null,Collections.emptyMap(),null,false,outputLimit,preserveThinking?null:new ThinkingConfig(false,-1),false,false,template);
        try(Conversation conversation=engine.createConversation(config)){
            // The upstream API explicitly supports cancellation of an ongoing
            // conversation. Join the watcher before closing native resources.
            AtomicBoolean finished=new AtomicBoolean();
            Thread watcher=new Thread(()->{
                while(!finished.get()){
                    if(cancel.get()){
                        try{conversation.cancelProcess();}catch(RuntimeException|LinkageError ignored){}
                    }
                    try{Thread.sleep(150);}catch(InterruptedException end){return;}
                }
            },"analyst-cancel");
            watcher.setDaemon(true);watcher.start();
            try{
                if(cancel.get())throw new InterruptedException();
                String answer=image==null?conversation.sendMessage(prompt,Collections.emptyMap()).toString():
                    conversation.sendMessage(com.google.ai.edge.litertlm.Contents.Companion.of(new com.google.ai.edge.litertlm.Content.ImageBytes(image),new com.google.ai.edge.litertlm.Content.Text(prompt)),Collections.emptyMap()).toString();
                if(cancel.get())throw new InterruptedException();
                return AnalystFinalAnswer.clean(answer);
            }catch(RuntimeException error){
                if(cancel.get())throw new InterruptedException();
                throw error;
            }finally{
                finished.set(true);watcher.interrupt();
                boolean interrupted=false;
                for(;;)try{watcher.join();break;}catch(InterruptedException e){interrupted=true;}
                if(interrupted)Thread.currentThread().interrupt();
            }
        }
    }
    // A conservative short-prompt tier: smaller KV cache for genuinely short requests.
    // Large evidence prompts and full scans keep the existing 4096-token context.
    static int contextTokens(String prompt,int outputLimit){
        return prompt!=null&&prompt.length()+outputLimit<=1500?2048:4096;
    }
    static boolean memorySensitive(String name){
        return name.equals("analyst-qwen17.litertlm")||name.equals("analyst-qwen3508.litertlm")
            ||name.equals("analyst-qwen352.litertlm")||name.equals("analyst-lfm2526.litertlm")
            ||name.equals("analyst-huihui352.litertlm")||name.equals("analyst-qwen2515.litertlm");
    }
    private static String single(String path,String prompt,int outputLimit,AtomicBoolean cancel)throws InterruptedException{
        if(cancel.get())throw new InterruptedException();
        String name=new java.io.File(path).getName();
        if(name.equals("analyst-qwen06q4.litertlm")){
            String completePrompt=AnalystShortPrompt.prepare(prompt);
            try(Engine engine=open(path,1280)){return infer(engine,completePrompt,AnalystShortPrompt.OUTPUT_LIMIT,cancel,true);}
        }
        if(name.equals("analyst-qwen25unc15.litertlm")){
            if(prompt.length()>1500)throw new IllegalArgumentException("Candidate requires short prompt");
            try(Engine engine=open(path,1280)){return infer(engine,prompt,256,cancel,true);}
        }
        if(name.equals("analyst-qwen2515.litertlm")){
            int budget=Math.min(outputLimit,256);
            String completePrompt=AnalystChatTemplate.text(prompt);
            try(Engine engine=open(path,AnalystChatTemplate.qwen25Context(completePrompt,budget))){
                return infer(engine,completePrompt,budget,cancel,true,null,AnalystChatTemplate.QWEN25);
            }
        }
        // QA-only candidate: embedded Qwen2 template concatenates a string with a text sequence.
        if(name.equals("analyst-qwen205probe.litertlm")){
            String prepared=AnalystChatTemplate.text(AnalystChatTemplate.attributed(prompt));
            int budget=Math.min(outputLimit,384);
            try(Engine engine=open(path,AnalystChatTemplate.qwen25Context(prepared,budget))){
                return infer(engine,prepared,budget,cancel,true,null,AnalystChatTemplate.QWEN2_TEXT);
            }
        }
        // QA-only LFM candidates: limit context and threads, retaining every input character.
        if(AnalystChatTemplate.lfmMemoryProbe(name)){
            int budget=Math.min(outputLimit,256);
            try(Engine engine=open(path,AnalystChatTemplate.qwen25Context(prompt,budget))){
                return infer(engine,prompt,budget,cancel,true);
            }
        }
        if(name.equals("analyst-qwen17.litertlm")){
            // The pinned model returned the same greeting for unrelated prompts.
            // Explicit text-only role template tests whether the embedded template
            // discarded the actual question. No fabricated answer or fallback.
            try(Engine engine=open(path,4096)){
                return infer(engine,AnalystChatTemplate.text(AnalystChatTemplate.attributed(prompt)),Math.max(768,outputLimit),cancel,true,null,AnalystChatTemplate.QWEN17_TEXT);
            }
        }
        if(memorySensitive(name)&&!name.equals("analyst-qwen17.litertlm")){
            // Native LMK now occurs during the first generation, not just the full scan.
            // Use the same bounded KV tier as deep scan whenever the entire prompt fits.
            // Never truncate evidence to fit a smaller cache.
            int budget=Math.min(outputLimit,256);
            int tokens=AnalystChatTemplate.qwen25Context(prompt,budget);
            try(Engine engine=open(path,tokens)){return infer(engine,prompt,budget,cancel,name.equals("analyst-qwen2515.litertlm"));}
        }
        if(name.equals("analyst-gemma4community.litertlm")){
            String grounded=prompt+"\nОтветь именно на вопрос. Используй только факты из данных; для каждого факта укажи его исходный [#ID].";
            try(Engine engine=open(path,contextTokens(grounded,outputLimit))){
                return infer(engine,grounded,outputLimit,cancel,false);
            }
        }
        if(name.equals("analyst-gemmae2baltprobe.litertlm")){
            String prepared=GemmaCitationContract.prepare(prompt);
            try(Engine engine=open(path,contextTokens(prepared,outputLimit))){
                return infer(engine,prepared,outputLimit,cancel,false);
            }
        }
        boolean compactLegacy=name.equals("analyst-qwen06.litertlm")||name.equals("analyst-qwen17.litertlm");
        // Qwen 1.7B returned reasoning about a literal closing think marker when
        // the runtime injected a disabled-thinking template. Honor its own template.
        int budget=compactLegacy?Math.max(768,outputLimit):outputLimit;
        try(Engine engine=open(path,compactLegacy?4096:contextTokens(prompt,budget))){return infer(engine,prompt,budget,cancel,compactLegacy);}
    }
    public static FullChatModelScan.Report generateFull(String path,String dbPath,String question,
            java.util.concurrent.atomic.AtomicBoolean cancel,FullChatModelScan.Progress progress)throws Exception{
        java.io.File db=new java.io.File(dbPath);
        // Hybrid recurrent state can leak across fresh Conversation objects on one Engine
        // in upstream 0.18.x (#3165). Recreate the engine for unknown/hybrid weights.
        // This trades full-scan speed for independent prompts; do not hold two engines.
        String name=new java.io.File(path).getName();
        if(name.equals("analyst-qwen06q4.litertlm")||name.equals("analyst-qwen06.litertlm")){
            // Observed old source facts reappearing in later unrelated chunks.
            // A separate engine per prompt prevents shared native conversation state.
            int tokens=name.equals("analyst-qwen06q4.litertlm")?1280:4096;
            int budget=name.equals("analyst-qwen06q4.litertlm")?384:768;
            return FullChatModelScan.read(db,question,true,false,name.equals("analyst-qwen06q4.litertlm"),cancel,prompt->{
                try(Engine engine=open(path,tokens)){
                    // The full-scan prompt already has stage-specific instructions and a completion cue.
                    // Do not append the ordinary multi-question QA instructions a second time.
                    String prepared=prompt;
                    // Qwen3 supports a soft no-thinking switch. Scope it to
                    // full-scan Qwen06; leave the nonthinking INT4 export intact.
                    if(name.equals("analyst-qwen06.litertlm"))prepared=AnalystChatTemplate.finalOnly(prepared);
                    return infer(engine,prepared,budget,cancel,true);
                }
            },progress);
        }
        if(name.equals("analyst-qwen17.litertlm")){
            return FullChatModelScan.read(db,question,true,cancel,prompt->single(path,AnalystChatTemplate.finalOnly(prompt),768,cancel),progress);
        }
        if(name.equals("analyst-qwen205probe.litertlm")||AnalystChatTemplate.lfmMemoryProbe(name)){
            return FullChatModelScan.read(db,question,true,true,cancel,prompt->single(path,prompt,384,cancel),progress);
        }
        if(name.equals("analyst-qwen2515.litertlm")){
            return FullChatModelScan.read(db,question,true,cancel,prompt->single(path,prompt,256,cancel),progress);
        }
        if(memorySensitive(name)){
            // Smaller prompts AND KV allocation; do not claim this cures weight memory.
            return FullChatModelScan.read(db,question,true,cancel,prompt->{
                try(Engine engine=open(path,AnalystChatTemplate.qwen25Context(prompt,256))){
                    return infer(engine,prompt,256,cancel,name.equals("analyst-qwen2515.litertlm"));
                }
            },progress);
        }
        // Only the pinned Gemma candidate passed the independent reuse quality
        // gates on both Android 11 and 15. One engine per job, new conversation
        // for every prompt; never carry a live engine into another archive/job.
        if(name.equals("analyst-gemmae2baltprobe.litertlm"))
            return generateFullReuseProbe(path,dbPath,question,cancel,progress);
        if(!AnalystModelCatalog.canReuseEngine(path))
            return FullChatModelScan.read(db,question,cancel,prompt->single(path,prompt,512,cancel),progress);
        try(Engine engine=open(path,4096)){
            return FullChatModelScan.read(db,question,cancel,prompt->infer(engine,prompt,512,cancel,false),progress);
        }
    }
    /** One native engine per full scan, independent conversations.
     * Only the pinned, preflight-verified Gemma candidate is routed here. */
    public static FullChatModelScan.Report generateFullReuseProbe(String path,String dbPath,String question,
            AtomicBoolean cancel,FullChatModelScan.Progress progress)throws Exception{
        requireGemmaProbe(path);
        if(cancel.get())throw new InterruptedException();
        try(Engine engine=open(path,4096)){
            return FullChatModelScan.read(new java.io.File(dbPath),question,false,true,cancel,
                prompt->infer(engine,GemmaCitationContract.prepare(prompt),512,cancel,false),progress);
        }
    }
    /** Retain the original isolated implementation for matched regression tests. */
    public static FullChatModelScan.Report generateFullIsolatedProbe(String path,String dbPath,String question,
            AtomicBoolean cancel,FullChatModelScan.Progress progress)throws Exception{
        requireGemmaProbe(path);
        return FullChatModelScan.read(new java.io.File(dbPath),question,false,true,cancel,
            prompt->single(path,prompt,512,cancel),progress);
    }
    private static void requireGemmaProbe(String path){
        if(!new java.io.File(path).getName().equals("analyst-gemmae2baltprobe.litertlm"))
            throw new IllegalArgumentException("Only pinned Gemma QA probe");
    }
    public static String[] generateIndependentReuseProbe(String path,String[] prompts,AtomicBoolean cancel)throws InterruptedException{
        requireGemmaProbe(path);
        if(prompts==null||prompts.length!=3)throw new IllegalArgumentException("Three independent probes required");
        if(cancel.get())throw new InterruptedException();
        String[] answers=new String[prompts.length];
        try(Engine engine=open(path,4096)){
            for(int i=0;i<prompts.length;i++)answers[i]=infer(engine,GemmaCitationContract.prepare(prompts[i]),512,cancel,false);
        }
        return answers;
    }
    /** Independent native calls; never synthesize a missing answer or load two engines. */
    public static String[] generateParts(String path,String[] prompts,AtomicBoolean cancel)throws InterruptedException{
        if(prompts==null||prompts.length<1||prompts.length>3)throw new IllegalArgumentException("Question plan size");
        String[] answers=new String[prompts.length];
        for(int i=0;i<prompts.length;i++){
            if(cancel.get())throw new InterruptedException();
            answers[i]=single(path,prompts[i],512,cancel);
        }
        return answers;
    }
    public static String generateVision(String path,byte[] image,String prompt,AtomicBoolean cancel)throws InterruptedException{
        if(image==null||image.length==0||image.length>2*1024*1024)throw new IllegalArgumentException("Invalid image");
        if(cancel.get())throw new InterruptedException();
        try(Engine engine=open(path,4096,true)){return infer(engine,prompt,512,cancel,false,image);}
    }
    public static String generate(String path,String prompt)throws InterruptedException{
        return generate(path,prompt,new AtomicBoolean());
    }
    public static String generate(String path,String prompt,AtomicBoolean cancel)throws InterruptedException{
        return single(path,prompt,512,cancel);
    }
}
