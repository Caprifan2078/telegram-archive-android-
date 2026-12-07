#!/usr/bin/env bash
# Host-only regression: compile exact recovery source with isolated cancellation helper.
# No Android SDK, model weights, user archives or network access required.
set -euo pipefail
repo="$(cd "$(dirname "$0")/../.." && pwd)"
src="$repo/app/src/main/java/org/openarchive/telegram/SpeechBundleRecovery.java"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
pkg="$work/org/openarchive/telegram"
mkdir -p "$pkg"
cp "$src" "$pkg/"
git hash-object "$src"
cat > "$pkg/SpeechModelFiles.java" <<'JAVA'
package org.openarchive.telegram;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
final class SpeechModelFiles {
    static void cancelled(AtomicBoolean cancel)throws InterruptedIOException{
        if(cancel.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
    }
}
JAVA
cat > "$pkg/RecoveryHarness.java" <<'JAVA'
package org.openarchive.telegram;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
final class RecoveryHarness {
  static void check(boolean ok){if(!ok)throw new AssertionError();}
  static File create(File root,String name,int marker,long time)throws Exception{File d=new File(root,name);check(d.mkdir());Files.write(new File(d,"verified").toPath(),new byte[]{(byte)marker});check(d.setLastModified(time));return d;}
  static void verify(File d,AtomicBoolean c)throws Exception{SpeechModelFiles.cancelled(c);byte[] v=Files.readAllBytes(new File(d,"verified").toPath());if(v.length!=1||v[0]!=42)throw new IOException("invalid");}
  static boolean restore(File t,AtomicBoolean c,SpeechBundleRecovery.Verifier v)throws Exception{return SpeechBundleRecovery.restoreMissing(t,"stage-","old-",c,v);}
  static void clean(Path root)throws Exception{try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  public static void main(String[] args)throws Exception{
    Random rng=new Random(272);long base=1700000000000L;int count=0;
    for(int k=0;k<256;k++){
      File root=Files.createTempDirectory("recovery-").toFile();try{
        int n=1+rng.nextInt(25);int good=rng.nextInt(n+1);boolean existing=rng.nextBoolean();File target=new File(root,"model");if(existing)create(root,"model",7,base);
        List<File> dirs=new ArrayList<>();for(int i=0;i<n;i++)dirs.add(create(root,(i%2==0?"stage-":"old-")+i,i==good?42:7,base+i*2000));
        File unrelated=create(root,"unrelated",42,base+n*2000);Files.createSymbolicLink(new File(root,"stage-link").toPath(),unrelated.toPath());
        AtomicInteger calls=new AtomicInteger();boolean result=restore(target,new AtomicBoolean(),(d,c)->{calls.incrementAndGet();verify(d,c);});
        boolean expected=!existing&&good<n&&n-good<=16;check(result==expected);check(calls.get()<=16);check(unrelated.isDirectory());check(Files.isSymbolicLink(new File(root,"stage-link").toPath()));
        if(existing)check(Files.readAllBytes(new File(target,"verified").toPath())[0]==7);else if(expected)verify(target,new AtomicBoolean());else check(!target.exists());
        for(int i=0;i<n;i++)check(dirs.get(i).exists()==!(expected&&i==good));count++;
      }finally{clean(root.toPath());}
    }
    for(int i=0;i<64;i++){File root=Files.createTempDirectory("cancel-").toFile();try{File target=new File(root,"model");File good=create(root,"stage-good",42,base);AtomicBoolean c=new AtomicBoolean();try{restore(target,c,(d,flag)->{verify(d,flag);flag.set(true);});throw new AssertionError();}catch(InterruptedIOException expected){}check(good.exists()&&!target.exists());count++;}finally{clean(root.toPath());}}
    System.out.println("PASS "+count+" actual filesystem scenarios (256 randomized, 64 cancellation)");
  }
}
JAVA
javac "$pkg/"*.java
java -cp "$work" org.openarchive.telegram.RecoveryHarness
