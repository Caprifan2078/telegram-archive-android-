#!/usr/bin/env python3
"""Host regression: actual DocumentFolder Java, filesystem and synthetic SAF provider."""
import pathlib, subprocess, tempfile, sys
root=pathlib.Path(__file__).resolve().parents[2]
source=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else root/'app/src/main/java/org/openarchive/telegram/DocumentFolder.java'
with tempfile.TemporaryDirectory() as tmp:
    d=pathlib.Path(tmp)
    files={
      'android/net/Uri.java': '''package android.net;
public class Uri {
 public final String value; public Uri(String v){value=v;}
 public static Uri fromFile(java.io.File f){return new Uri(f.getPath());}
 public static String decode(String s){return java.net.URLDecoder.decode(s.replace("+","%2B"),java.nio.charset.StandardCharsets.UTF_8);}
}''',
      'android/database/Cursor.java': '''package android.database;
public interface Cursor extends AutoCloseable {boolean moveToNext();String getString(int n);void close();}''',
      'android/content/ContentResolver.java': '''package android.content;
public abstract class ContentResolver {public abstract android.database.Cursor query(android.net.Uri u,String[] c,String s,String[] a,String o);}''',
      'android/provider/DocumentsContract.java': '''package android.provider;
import android.net.Uri;
public class DocumentsContract {
 public static class Document {public static final String MIME_TYPE_DIR="dir",COLUMN_DOCUMENT_ID="id",COLUMN_DISPLAY_NAME="name",COLUMN_MIME_TYPE="mime";}
 public static String getTreeDocumentId(Uri u){return u.value;}
 public static Uri buildChildDocumentsUriUsingTree(Uri t,String id){return new Uri(id);}
 public static Uri buildDocumentUriUsingTree(Uri t,String id){return new Uri(id);}
}''',
      'org/openarchive/telegram/FolderHost.java': '''package org.openarchive.telegram;
import java.nio.file.*;import java.util.*;import java.util.concurrent.*;
import android.net.Uri;import android.database.Cursor;import android.content.ContentResolver;
public class FolderHost {
 static void eq(boolean expected,boolean actual,String label){if(expected!=actual)throw new AssertionError(label+": expected "+expected+", got "+actual);}
 static class Provider extends ContentResolver {
  final Map<String,List<String[]>> rows=new HashMap<>();
  final CountDownLatch blocked=new CountDownLatch(1),unblock=new CountDownLatch(1);
  volatile boolean delay=false;
  public Cursor query(Uri u,String[] c,String s,String[] a,String o){
   if(delay&&u.value.equals("d0")){blocked.countDown();try{unblock.await(10,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
   Iterator<String[]> it=rows.getOrDefault(u.value,Collections.emptyList()).iterator();
   return new Cursor(){String[] row;public boolean moveToNext(){if(!it.hasNext())return false;row=it.next();return true;}public String getString(int n){return row[n];}public void close(){}};
  }
 }
 public static void main(String[] args)throws Exception{
  Path root=Files.createDirectory(Path.of(args[0],"root"));Path photos=Files.createDirectory(root.resolve("photos"));
  for(String name:new String[]{"a#b.jpg","a?b.jpg","a+b.jpg","обычное.jpg","a%b.jpg"})Files.write(photos.resolve(name),new byte[]{1});
  DocumentFolder local=new DocumentFolder(null,root.toFile());
  Provider p=new Provider();List<String[]> top=new ArrayList<>();top.add(new String[]{"photos","photos","dir"});p.rows.put("root",top);
  List<String[]> media=new ArrayList<>();for(String name:new String[]{"a#b.jpg","a?b.jpg","a+b.jpg","обычное.jpg","a%b.jpg"})media.add(new String[]{name,name,"image/jpeg"});p.rows.put("photos",media);
  for(int i=0;i<320;i++){String key="d"+i;top.add(new String[]{key,key,"dir"});p.rows.put(key,Collections.singletonList(new String[]{key+"/x", "x", "file"}));}
  DocumentFolder saf=new DocumentFolder(p,new Uri("root"));
  String[] valid={"photos/a%23b.jpg","photos/a%3Fb.jpg","photos/a+b.jpg","photos/обычное.jpg","photos/a%25b.jpg","./photos/a%23b.jpg?cache=1#x"};
  String[] invalid={"../photos/a%23b.jpg","photos/../photos/a%23b.jpg","photos/%2e%2e/photos/a%23b.jpg","/photos/a%23b.jpg","https://x/a.jpg","photos//a%23b.jpg","photos/a%23b.jpg/","photos","photos/%00.jpg","photos/missing.jpg"};
  for(DocumentFolder f:new DocumentFolder[]{local,saf}){for(String path:valid)eq(true,f.resolve(path)!=null,path);for(String path:invalid)eq(false,f.resolve(path)!=null,path);}
  // A slow cache miss must not block a previously cached unrelated folder.
  ExecutorService slow=Executors.newFixedThreadPool(2);
  p.delay=true;
  try{
   Future<Uri> waiting=slow.submit(()->saf.resolve("d0/x"));
   eq(true,p.blocked.await(5,TimeUnit.SECONDS),"slow provider entered");
   Future<Uri> cached=slow.submit(()->saf.resolve("photos/a%23b.jpg"));
   eq(true,cached.get(2,TimeUnit.SECONDS)!=null,"cached playback bypasses slow directory");
   p.unblock.countDown();eq(true,waiting.get(5,TimeUnit.SECONDS)!=null,"slow lookup completed");
  }finally{p.unblock.countDown();p.delay=false;slow.shutdownNow();}
  ExecutorService pool=Executors.newFixedThreadPool(8);List<Future<?>> work=new ArrayList<>();
  for(int i=0;i<3200;i++){int n=i%320;work.add(pool.submit(()->{Uri u=saf.resolve("d"+n+"/x");eq(true,u!=null&&u.value.equals("d"+n+"/x"),"parallel lookup");}));}
  try{for(Future<?> f:work)f.get();}finally{pool.shutdownNow();}
  java.lang.reflect.Field ids=DocumentFolder.class.getDeclaredField("folderIds");ids.setAccessible(true);
  int count=((Map<?,?>)ids.get(saf)).size();eq(true,count<=256,"folder cache bounded: "+count);
  System.out.println("PASS: 32 path checks, 3200 concurrent lookups, folder cache "+count+"/256");
 }
}'''
    }
    for path, body in files.items():
        target=d/path;target.parent.mkdir(parents=True,exist_ok=True);target.write_text(body,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(d),str(source),*[str(d/p) for p in files]],check=True)
    subprocess.run(['java','-cp',str(d),'org.openarchive.telegram.FolderHost',str(d)],check=True)
