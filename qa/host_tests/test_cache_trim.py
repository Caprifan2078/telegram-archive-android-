#!/usr/bin/env python3
"""Exercise the actual onTrimMemory method with JVM-only Android/cache stand-ins."""
import pathlib
import re
import subprocess
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
source = (ROOT / 'app/src/main/java/org/openarchive/telegram/MainActivity.java').read_text(encoding='utf-8')
match = re.search(r'@Override\s+public void onTrimMemory\(int level\)\s*\{', source)
assert match, 'onTrimMemory not found'
start = match.start()
end = match.end()
depth = 1
while depth and end < len(source):
    depth += (source[end] == '{') - (source[end] == '}')
    end += 1
assert depth == 0
method = source[start:end]
with tempfile.TemporaryDirectory(prefix='viewer-cache-') as tmp:
    path = pathlib.Path(tmp) / 'CacheTrimHost.java'
    path.write_text('''class android {
 static class content { static class ComponentCallbacks2 {
  static final int TRIM_MEMORY_RUNNING_LOW=10, TRIM_MEMORY_UI_HIDDEN=20;
 }}
}
class Base { public void onTrimMemory(int level) {} }
public class CacheTrimHost extends Base {
 static class Cache {
  int action=0, target=-1;
  int maxSize(){return 12*1024*1024;}
  void evictAll(){action=2;}
  void trimToSize(int size){action=1;target=size;}
 }
 final Cache thumbs=new Cache();
''' + method + '''
 public static void main(String[] args) {
  int[][] cases={{0,0},{5,0},{10,2},{15,2},{20,1},{40,2},{60,2},{80,2}};
  for(int[] c:cases){
   CacheTrimHost h=new CacheTrimHost();h.onTrimMemory(c[0]);
   if(h.thumbs.action!=c[1])throw new AssertionError("level "+c[0]+": expected "+c[1]+", got "+h.thumbs.action);
   if(c[1]==1 && h.thumbs.target!=6*1024*1024)throw new AssertionError("wrong cache limit");
  }
  System.out.println("PASS: 8 trim levels; UI-hidden cache target 6 MiB");
 }
}
''', encoding='utf-8')
    subprocess.run(['javac', '-encoding', 'UTF-8', str(path)], check=True)
    subprocess.run(['java', '-cp', tmp, 'CacheTrimHost'], check=True)
