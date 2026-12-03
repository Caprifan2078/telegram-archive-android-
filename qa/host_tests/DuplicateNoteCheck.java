package org.openarchive.telegram;
import java.util.Random;
public class DuplicateNoteCheck {
 static int checks;
 static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
 public static void main(String[] args){
  AnalystMicroNotes m=new AnalystMicroNotes();String a="[#1] Первый факт",b="[#1] Второй факт";
  m.add(a);m.add(b);check(m.finish(a+"\n"+b).isEmpty());
  m.add(a);m.add(b);check(m.finish(a).contains(b));
  m.add(a);check(m.finish(a+" отрицается").contains(a));
  m.add(a+"\n"+b);check(m.finish(a+"\n"+b+"\n[#2] Третий факт").isEmpty());
  Random r=new Random(164);
  for(int i=0;i<3000;i++){
   String first="[#1] факт "+r.nextInt(10000000),last="[#2] другой факт "+i;
   AnalystMicroNotes notes=new AnalystMicroNotes();notes.add(first);notes.add(last);
   check(notes.finish(first+"\n"+last).isEmpty());
   notes.add(first);notes.add(last);String extra=notes.finish(first);
   check(extra.contains(last)&&!extra.contains(first));
   notes.add(first);check(notes.finish(first+"x").contains(first));
   check(notes.finish("").isEmpty());
  }
  System.out.println("PASS "+checks+" checks; 3000 randomized cases");
 }
}
