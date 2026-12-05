package org.openarchive.telegram;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.*;

/** Bounded sequential model pass, including long message bodies in pieces.
 * No intermediate report is stored on disk. Compression is lossy; not an exhaustive verdict. */
final class FullChatModelScan {
    static final int BLOCK=1800, PART=800, NOTES=1700;
    interface Generator { String generate(String prompt)throws Exception; }
    interface Progress {void update(long rows,long total,long blocks);default void detail(long chars,long totalChars,long blocks,long passes){} default void block(long index,String note){} default void partial(long index,String note){}}
    interface Sink {void accept(String text)throws Exception;}
    static final class Chunks {
        private final StringBuilder block=new StringBuilder();
        private final Sink sink;
        Chunks(Sink sink){this.sink=sink;}
        private static String safe(String value){return value==null?"":value.replace((char)0,'\uFFFD').replace("[#","［#").replace('\r',' ').replace('\n',' ');}
        void add(long id,String author,String date,String body)throws Exception{
            String raw=body==null||body.isEmpty()?"[Нет текстового содержимого]":body;
            String prefix="[#"+id+"] "+safe(DeepChatContext.clip(author,60))+" | "+safe(DeepChatContext.clip(date,45))+" | ";
            for(int from=0;from<raw.length();){
                int to=Math.min(raw.length(),from+PART);
                if(to<raw.length()&&Character.isHighSurrogate(raw.charAt(to-1)))to--;
                String line=prefix+safe(raw.substring(from,to))+"\n";
                if(block.length()+line.length()>BLOCK)flush();
                block.append(line);from=to;
            }
        }
        void flush()throws Exception{if(block.length()==0)return;sink.accept(block.toString());block.setLength(0);}
    }
    static final int LOGICAL_BLOCK=10000, MAX_VISIBLE_NOTES=1000, MAX_SOURCE_PREVIEWS=128;
    static final int MAX_BLOCK_FRAGMENTS=256, SOURCE_BATCH=32;
    static final class Report {
        long rows,total,blocks,passes,memoHits,chars,totalChars,mergeStepsWithLostRefs,mergeFallbacks,sameCitationMerges;boolean complete,unverified;
        String notes="",expandedNotes="";
        final List<String> blockNotes=new ArrayList<>();
        final List<DeepChatContext.Source> sources=new ArrayList<>();
        final Set<Long> independentRefs=new LinkedHashSet<>();
        boolean sourceLimitReached;
        void rememberRefs(Set<Long> refs){
            for(long id:refs){
                if(independentRefs.contains(id))continue;
                if(independentRefs.size()>=MAX_SOURCE_PREVIEWS){sourceLimitReached=true;break;}
                independentRefs.add(id);
            }
        }
    }
    /** A binary reduction tree: each completed summary contributes to the final
     * result exactly once, with O(log blocks) working memory. Independent block
     * notes remain available for inspection; they never overwrite older ones. */
    static final class Reducer {
        final Session session;final ArrayList<String> levels=new ArrayList<>();
        Reducer(Session session){this.session=session;}
        void add(String value)throws Exception{
            for(int i=0;;i++){
                if(i==levels.size()){levels.add(value);return;}
                String prior=levels.get(i);
                if(prior==null){levels.set(i,value);return;}
                value=session.merge(prior,value);levels.set(i,null);
            }
        }
        String finish()throws Exception{
            String result="";
            for(int i=levels.size()-1;i>=0;i--){
                String value=levels.get(i);if(value!=null)result=result.isEmpty()?value:session.merge(result,value);
            }
            return result;
        }
    }
    static final class Session {
        final Report report;final String question;final AtomicBoolean cancel;final Generator generator;final Progress progress;
        final boolean small,preserveCitedNotes,wideSmall;final int microLimit,partLimit,noteLimit;
        final StringBuilder micro=new StringBuilder();
        private final ScanPromptMemo memo=new ScanPromptMemo();
        private final AnalystMicroNotes independentNotes=new AnalystMicroNotes();
        final Reducer all;
        Reducer current;
        int logicalChars, pendingChars;
        long logicalRows;
        Session(Report report,String question,boolean small,AtomicBoolean cancel,Generator generator,Progress progress){
            this(report,question,small,false,cancel,generator,progress);
        }
        Session(Report report,String question,boolean small,boolean preserveCitedNotes,AtomicBoolean cancel,Generator generator,Progress progress){
            this(report,question,small,preserveCitedNotes,false,cancel,generator,progress);
        }
        Session(Report report,String question,boolean small,boolean preserveCitedNotes,boolean wideSmall,AtomicBoolean cancel,Generator generator,Progress progress){
            this.report=report;this.small=small;this.preserveCitedNotes=preserveCitedNotes;this.wideSmall=small&&wideSmall;this.cancel=cancel;this.generator=generator;this.progress=progress;
            this.question=safe(AnalystFollowup.compactQuestion(question,small?140:220));
            microLimit=this.wideSmall?AnalystScanLayout.MICRO:small?480:BLOCK;partLimit=this.wideSmall?AnalystScanLayout.PART:small?280:PART;noteLimit=this.wideSmall?AnalystScanLayout.NOTE:small?280:720;
            all=new Reducer(this);current=new Reducer(this);
        }
        private static String safe(String value){return value==null?"":value.replace((char)0,'\uFFFD').replace("[#","［#").replace('\r',' ').replace('\n',' ');}
        private void check()throws InterruptedException{if(cancel.get())throw new InterruptedException();}
        private String call(String task,String data,boolean captureOriginalRefs)throws Exception{
            check();
            String prompt=AnalystScanPrompt.build(task,question,data,captureOriginalRefs,small,noteLimit);
            if(small&&prompt.length()>1300)throw new java.io.IOException("Short model prompt exceeds budget");
            String cached=memo.get(prompt);
            if(cached!=null){check();report.memoHits++;if(captureOriginalRefs){report.rememberRefs(ids(cached));rememberNote(cached);}return cached;}
            boolean retried=false;
            String next=generator.generate(prompt);check();report.passes++;
            // A deterministic repeat of the identical prompt often returns
            // another empty answer. Keep the complete evidence and question,
            // but explicitly ask for a final answer rather than reasoning.
            if(small&&(next==null||next.trim().isEmpty())){
                report.unverified=true;retried=true;
                next=generator.generate(recoveryPrompt(prompt));check();report.passes++;
            }
            if(next==null||next.trim().isEmpty())throw new java.io.IOException("Empty inference after bounded retry");
            if(small&&noFacts(next)){report.unverified=true;return "НЕТ";}
            AnalystNoteResult result=AnalystNoteResult.from(next,ids(data),noteLimit,captureOriginalRefs?780:noteLimit);
            if(captureOriginalRefs)rememberNote(result.detail);
            report.unverified|=result.unverified;
            // Keep validated original IDs even if the bounded visible note loses them.
            // Never append a missing ID to unrelated generated prose.
            if(captureOriginalRefs)report.rememberRefs(result.originalRefs);
            if(!retried&&result.cacheable)memo.put(prompt,result.text);
            return result.text;
        }
        private void rememberNote(String note){
            // The note has already been sanitized against its original input.
            // Keep useful diagnostic text even when an unknown ID was removed;
            // it remains labelled unverified and expandedNotes filters markers.
            if(!noFacts(note)&&AnalystPartEvidence.hasProse(note)&&!ids(note).isEmpty()
                    &&!AnalystPartEvidence.invalidSyntax(note))
                independentNotes.add(note);
        }
        static String recoveryPrompt(String original){
            String cue="\nДай сразу итоговый ответ с исходным номером, без рассуждений. Если фактов нет: НЕТ.";
            // Same input, bounded extra instruction. The limit leaves room for
            // the model-specific short-context adapter and never drops evidence.
            return original.length()+cue.length()<=1300?original+cue:original;
        }
        // Only explicit, reference-free empty answers are neutral. Never treat an
        // arbitrary uncited answer as empty or invent facts from source text.
        static boolean noFacts(String note){
            if(note==null||!ids(note).isEmpty())return false;
            String value=note.trim().replaceFirst("^[-•]\\s*","").replaceFirst("[.!]+$","").trim();
            return value.equalsIgnoreCase("НЕТ")||value.equalsIgnoreCase("Нет подходящих фактов")
                ||value.matches("(?iu)Нет подходящих фактов\\s*[—–-]\\s*НЕТ");
        }
        String merge(String first,String second)throws Exception{
            check();
            if(small||preserveCitedNotes){
                if(noFacts(first))return noFacts(second)?"НЕТ":second;
                if(noFacts(second))return first;
                if(first.equals(second))return first;
                // Do not ask a model to rewrite two already-cited notes
                // when their complete text fits. Preserve both verbatim and in order.
                String joined=first+"\n"+second;
                if(joined.length()<=noteLimit&&!ids(first).isEmpty()&&!ids(second).isEmpty())return joined;
            }
            Set<Long> firstIds=ids(first),secondIds=ids(second);
            if(!first.equals(second)&&!firstIds.isEmpty()&&firstIds.equals(secondIds))report.sameCitationMerges++;
            String input=first+"\n---\n"+second;
            String result=call("Объедини два конспекта по порядку. Сохрани важные факты из обоих.",input,false);
            // Check the actual retained output, after sanitizing and clipping.
            // This signals lossy evidence compression, not a semantic verdict.
            if(!ids(result).containsAll(ids(input))){
                report.mergeStepsWithLostRefs++;
                report.unverified=true;
                // Preserve original model notes with their existing citations; never
                // attach a missing ID to an unverified generated claim.
                String preserved=first+"\n"+second;
                if(preserved.length()<=noteLimit){report.mergeFallbacks++;return preserved;}
            }
            return result;
        }
        void add(long id,String author,String date,String body)throws Exception{
            check();
            String raw=body==null?"":body;
            String prefix="[#"+id+"] "+safe(DeepChatContext.clip(author==null?"":author,small?36:60))+" | "+(small?"Отправлено: ":"")+safe(DeepChatContext.clip(date==null?"":date,small?24:45))+" | ";
            if(raw.isEmpty()){
                append(prefix+"[Нет текста]\n",0);logicalRows++;
                if(logicalRows>=MAX_BLOCK_FRAGMENTS)finishBlock();
                return;
            }
            for(int from=0;from<raw.length();){
                check();
                int remaining=LOGICAL_BLOCK-logicalChars;
                int take=Math.min(partLimit,remaining);
                int to=from;
                if(wideSmall)to=AnalystScanLayout.end(raw,from,take,partLimit);
                else for(int n=0;n<take&&to<raw.length();n++){
                    int width=Character.charCount(raw.codePointAt(to));if(to-from+width>partLimit)break;to+=width;
                }
                String part=raw.substring(from,to);
                int chars=part.codePointCount(0,part.length());
                append(prefix+safe(part)+"\n",chars);
                logicalChars+=chars;from=to;logicalRows++;
                if(logicalChars>=LOGICAL_BLOCK||logicalRows>=MAX_BLOCK_FRAGMENTS)finishBlock();
            }
        }
        private void append(String line,int chars)throws Exception{
            if(micro.length()+line.length()>microLimit)flushMicro();
            if(line.length()>microLimit)throw new java.io.IOException("Message fragment exceeds budget");
            micro.append(line);pendingChars+=chars;
        }
        private void flushMicro()throws Exception{
            if(micro.length()==0)return;
            String note=call("Кратко ответь по этим сообщениям.",micro.toString(),true);
            current.add(note);report.chars+=pendingChars;pendingChars=0;micro.setLength(0);
            progress.update(report.rows,report.total,report.blocks);progress.detail(report.chars,report.totalChars,report.blocks,report.passes);
        }
        private void finishBlock()throws Exception{
            if(logicalRows==0)return;
            flushMicro();
            String note=current.finish();
            report.blocks++;
            String formatted="Блок "+report.blocks+" · "+logicalChars+" знаков\n"+note;
            formatted+=independentNotes.finish(note);
            if(report.blockNotes.size()<MAX_VISIBLE_NOTES)report.blockNotes.add(formatted);
            progress.block(report.blocks,formatted);
            all.add(note);
            current=new Reducer(this);logicalChars=0;logicalRows=0;
            progress.update(report.rows,report.total,report.blocks);progress.detail(report.chars,report.totalChars,report.blocks,report.passes);
        }
        void publishPartial(){
            String detail=independentNotes.finishPartial();
            if(detail.isEmpty())return;
            report.unverified=true;
            if(report.blockNotes.size()<MAX_VISIBLE_NOTES)report.blockNotes.add(detail);
            progress.partial(report.blocks+1,detail);
        }
        void finish()throws Exception{
            finishBlock();
            report.notes=all.finish();
            report.expandedNotes=AnalystExpandedNotes.extra(report.notes,report.blockNotes);
        }
    }
    static Report read(File file,String question,AtomicBoolean cancel,Generator generator,Progress progress)throws Exception{
        return read(file,question,false,cancel,generator,progress);
    }
    static Report read(File file,String question,boolean small,AtomicBoolean cancel,Generator generator,Progress progress)throws Exception{
        return read(file,question,small,false,cancel,generator,progress);
    }
    static Report read(File file,String question,boolean small,boolean preserveCitedNotes,AtomicBoolean cancel,Generator generator,Progress progress)throws Exception{
        return read(file,question,small,preserveCitedNotes,false,cancel,generator,progress);
    }
    static Report read(File file,String question,boolean small,boolean preserveCitedNotes,boolean wideSmall,AtomicBoolean cancel,Generator generator,Progress progress)throws Exception{
        Report r=new Report();
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
            long[] scope=countScope(db);r.total=scope[0];r.totalChars=scope[1];
            Session session=new Session(r,question,small,preserveCitedNotes,wideSmall,cancel,generator,progress);
            // Never place a multi-megabyte body in a CursorWindow. The ordinary
            // path stays a single ordered query; only oversized rows use slices.
            String query="SELECT id,author,date_text,CASE WHEN length(CAST(body AS BLOB))<=65536 THEN body ELSE NULL END,"+
                "CASE WHEN length(CAST(body AS BLOB))<=65536 AND instr(body,char(0))>0 THEN CAST(body AS BLOB) ELSE NULL END,"+
                "COALESCE(length(CAST(body AS BLOB)),0) FROM messages ORDER BY id";
            try(Cursor rows=db.rawQuery(query,null)){
                while(!cancel.get()&&rows.moveToNext()){
                    long id=rows.getLong(0),size=rows.getLong(5);
                    String author=rows.getString(1),date=rows.getString(2);
                    if(size<=65536)session.add(id,author,date,rows.isNull(4)?rows.getString(3):decodeBody(rows.getBlob(4)));
                    else streamBody(db,id,size,part->session.add(id,author,date,part));
                    r.rows++;
                }
                if(!cancel.get()){
                    session.finish();r.complete=r.rows==r.total&&r.chars==r.totalChars;
                    progress.update(r.rows,r.total,r.blocks);progress.detail(r.chars,r.totalChars,r.blocks,r.passes);
                }
            }catch(InterruptedException cancelled){
                session.publishPartial();
                if(!cancel.get())throw cancelled;
            }catch(Exception failure){
                session.publishPartial();
                throw failure;
            }
            if(!r.complete)session.publishPartial();
            if(!r.complete&&r.notes.isEmpty())r.notes="Итог не сформирован. Завершённые блоки доступны отдельно.";
            Set<Long> refs=ids(r.notes);
            for(String block:r.blockNotes)refs.addAll(ids(block));
            refs.addAll(r.independentRefs);
            if(refs.size()>MAX_SOURCE_PREVIEWS)r.sourceLimitReached=true;
            List<Long> selected=new ArrayList<>(refs);
            if(selected.size()>MAX_SOURCE_PREVIEWS)selected=new ArrayList<>(selected.subList(0,MAX_SOURCE_PREVIEWS));
            // Resolve up to 128 original previews with four bounded SQL calls, not
            // 128 separate full-body cursor reads. Preserve the reference order.
            for(int start=0;start<selected.size();start+=SOURCE_BATCH){
                List<Long> batch=selected.subList(start,Math.min(selected.size(),start+SOURCE_BATCH));
                String[] args=new String[batch.size()];
                for(int i=0;i<args.length;i++)args[i]=Long.toString(batch.get(i));
                String marks=String.join(",",Collections.nCopies(args.length,"?"));
                Map<Long,DeepChatContext.Source> found=new HashMap<>();
                try(Cursor c=db.rawQuery("SELECT id,author,date_text,substr(body,1,321) FROM messages WHERE id IN ("+marks+")",args)){
                    while(c.moveToNext())found.put(c.getLong(0),new DeepChatContext.Source(c.getLong(0),c.getString(1),c.getString(2),c.getString(3)));
                }
                for(long id:batch){DeepChatContext.Source src=found.get(id);if(src!=null)r.sources.add(src);else r.unverified=true;}
            }
        }
        return r;
    }
    /** SQLite LENGTH(text) stops at embedded NUL; count the remaining Unicode
     * code points in only those exceptional rows. Ordinary text stays SQL-only. */
    static long[] countScope(SQLiteDatabase db){
        long rows=0,chars=0,exceptional=0;
        try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(SUM(LENGTH(body)),0),COALESCE(SUM(CASE WHEN instr(body,char(0))>0 THEN 1 ELSE 0 END),0) FROM messages",null)){
            if(c.moveToFirst()){rows=c.getLong(0);chars=c.getLong(1);exceptional=c.getLong(2);}
        }
        if(exceptional>0)try(Cursor c=db.rawQuery("SELECT id,length(CAST(body AS BLOB)),LENGTH(body) FROM messages WHERE instr(body,char(0))>0",null)){
            while(c.moveToNext()){
                try{chars+=streamBody(db,c.getLong(0),c.getLong(1),null)-c.getLong(2);}
                catch(Exception failure){throw new IllegalStateException("Cannot count exceptional archive body",failure);}
            }
        }
        return new long[]{rows,chars};
    }
    private static long streamBody(SQLiteDatabase db,long id,long size,ScanBodyStream.Text sink)throws Exception{
        return ScanBodyStream.read(size,(offset,count)->{
            try(Cursor c=db.rawQuery("SELECT substr(CAST(body AS BLOB),?,?) FROM messages WHERE id=?",
                    new String[]{Long.toString(offset+1),Integer.toString(count),Long.toString(id)})){
                if(!c.moveToFirst()||c.isNull(0))throw new java.io.EOFException("Missing archive body");
                return c.getBlob(0);
            }
        },sink);
    }
    private static String decodeBody(byte[] bytes){return new String(bytes,java.nio.charset.StandardCharsets.UTF_8);}
    static Set<Long> ids(String text){
        return AnalystPartEvidence.ids(text,false);
    }
}
