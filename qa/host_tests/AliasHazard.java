package org.openarchive.telegram;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class AliasHazard {
 public static void main(String[] args)throws Exception {
  Path d=Files.createTempDirectory("qa339-synthetic-"); Path src=d.resolve("original"),alias=d.resolve("alias");
  try {byte[] bytes=new byte[512*1024+17];new Random(339).nextBytes(bytes);Files.write(src,bytes);Files.createLink(alias,src);
   if(!Files.isSameFile(src,alias))throw new AssertionError("not aliases");
   long n;try(InputStream in=Files.newInputStream(src)){n=MediaCopyStream.copy(in,()->Files.newOutputStream(alias,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING),new byte[128*1024],null);}
   if(n!=128*1024||Files.size(src)!=n||!Arrays.equals(Arrays.copyOf(bytes,(int)n),Files.readAllBytes(src)))throw new AssertionError("unexpected negative control");
   System.out.println("Reproduced underlying alias truncation (guard intentionally bypassed): "+bytes.length+" -> "+Files.size(src)+" bytes. Android provider test remains separate.");
  }finally{Files.deleteIfExists(alias);Files.deleteIfExists(src);Files.deleteIfExists(d);}
 }
}
