#!/usr/bin/env python3
"""Exercise the actual production scan session on a JVM; Android database calls
are stubbed and never reached. Native inference is deliberately not simulated
as a quality result. Compare the parent implementation and current one."""
import pathlib
import subprocess
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/org/openarchive/telegram"
PACKAGE = "org.openarchive.telegram"
NAMES = ["FullChatModelScan", "AnalystNoteResult", "AnalystNoteLimit", "AnalystMicroNotes",
         "AnalystExpandedNotes", "AnalystPartEvidence", "AnalystFollowup", "AnalystScanPrompt",
         "AnalystScanLayout", "ScanPromptMemo", "ScanBodyStream",
         "AnalystAnswerRecovery", "AnalystPromptTail"]
BASE = "505b2718628e9b1fe24252cc3dd1ed1550aa0c34"
STUBS = {
    "android/database/Cursor.java": """package android.database;
public interface Cursor extends AutoCloseable {
 boolean moveToFirst(); boolean moveToNext(); long getLong(int i); String getString(int i);
 boolean isNull(int i); byte[] getBlob(int i); void close();
}""",
    "android/database/sqlite/SQLiteDatabase.java": """package android.database.sqlite;
import android.database.Cursor;
public class SQLiteDatabase implements AutoCloseable {
 public static final int OPEN_READONLY=1;
 public static SQLiteDatabase openDatabase(String p,Object f,int flags){throw new AssertionError("DB not used");}
 public Cursor rawQuery(String q,String[] a){throw new AssertionError("DB not used");}
 public void close(){}
}""",
    "org/openarchive/telegram/DeepChatContext.java": """package org.openarchive.telegram;
final class DeepChatContext {
 static String clip(String s,int max){if(s==null)return "";if(s.length()<=max)return s;
 int end=max;if(end>0&&Character.isHighSurrogate(s.charAt(end-1)))end--;return s.substring(0,end)+"…";}
 static final class Source { Source(long i,String a,String d,String b){} }
}""",
    "org/openarchive/telegram/BlockNotesHostCheck.java": """package org.openarchive.telegram;
import java.util.concurrent.atomic.AtomicBoolean;
public class BlockNotesHostCheck {
 public static void main(String[] args)throws Exception {
   int passed=0;
   if(args.length>0&&args[0].equals("sanitized")){
     for(boolean[] layout:new boolean[][]{{false,false},{true,false},{true,true}}){
       FullChatModelScan.Report r=new FullChatModelScan.Report();
       int limit=layout[1]?400:layout[0]?280:720;
       String raw="[#1] "+"а".repeat(limit+5)+" Сохранённый факт [#1] [#999]";
       FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Что произошло?",layout[0],true,layout[1],new AtomicBoolean(),p->raw,(a,b,c)->{});
       s.add(1,"А","date","сообщение");s.finish();
       if(r.unverified&&r.blockNotes.get(0).contains("Сохранённый факт")&&
          r.blockNotes.get(0).contains("[неизвестный источник]")&&
          !r.blockNotes.get(0).contains("[#999]")&&!r.notes.contains("Сохранённый факт")&&
          !r.expandedNotes.contains("Сохранённый факт")&&!r.independentRefs.contains(999L))passed++;
     }
     System.out.println("Sanitized diagnostic retention: "+passed+"/3 layouts");
     if(passed!=3)System.exit(1);
     return;
   }
   for(boolean[] layout:new boolean[][]{{false,false},{true,false},{true,true}}){
     FullChatModelScan.Report r=new FullChatModelScan.Report();
     FullChatModelScan.Session s=new FullChatModelScan.Session(r,"Что произошло?",layout[0],true,layout[1],new AtomicBoolean(),p->{
       if(p.startsWith("Объедини"))return "Первый факт [#11]";
       if(p.contains("[#11]"))return "Первый факт [#11]"+"а".repeat(layout[1]?240:layout[0]?200:500);
       if(p.contains("[#12]"))return "Второй факт [#12]"+"б".repeat(layout[1]?240:layout[0]?200:500);
       throw new AssertionError("Unexpected prompt");
     },(a,b,c)->{});
     s.add(11,"А","","а".repeat(900));s.add(12,"Б","","б".repeat(900));s.finish();
     if(r.mergeStepsWithLostRefs==0||!r.unverified||r.chars!=1800)throw new AssertionError("Fixture did not exercise lossy merge");
     if(r.expandedNotes.contains("Второй факт [#12]")&&r.expandedNotes.length()<=AnalystExpandedNotes.CAP)passed++;
   }
   System.out.println("Independent note retention: "+passed+"/3 layouts");
   if(passed!=3)System.exit(1);
 }
}"""
}

def run(base=False, revision=BASE, mode=''):
    with tempfile.TemporaryDirectory() as work:
        work = pathlib.Path(work)
        files = []
        for name, body in STUBS.items():
            f = work / name
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(body, encoding="utf-8")
            files.append(str(f))
        for name in NAMES:
            source = SRC / (name + ".java")
            f = work / (name + ".java")
            if base and name == "FullChatModelScan":
                f.write_bytes(subprocess.check_output(["git", "show", revision+":"+str(source.relative_to(ROOT))],cwd=ROOT))
            else:
                f.write_bytes(source.read_bytes())
            files.append(str(f))
        subprocess.run(["javac","-encoding","UTF-8","-d",str(work),*files],check=True)
        return subprocess.run(["java","-cp",str(work),PACKAGE+".BlockNotesHostCheck",mode],capture_output=True,text=True)

if __name__ == "__main__":
    before=run(True)
    print("BEFORE:",before.stdout,end="")
    assert before.returncode==1 and "1/3 layouts" in before.stdout, before.stderr+before.stdout
    after=run()
    print("AFTER:",after.stdout,end="")
    assert after.returncode==0 and "3/3 layouts" in after.stdout, after.stderr+after.stdout

    before_sanitized=run(True,"c5f10156b051b0affd810681fc109dec930d5c36","sanitized")
    print("BEFORE:",before_sanitized.stdout,end="")
    assert before_sanitized.returncode==1 and "0/3 layouts" in before_sanitized.stdout, before_sanitized.stderr+before_sanitized.stdout
    after_sanitized=run(mode="sanitized")
    print("AFTER:",after_sanitized.stdout,end="")
    assert after_sanitized.returncode==0 and "3/3 layouts" in after_sanitized.stdout, after_sanitized.stderr+after_sanitized.stdout
