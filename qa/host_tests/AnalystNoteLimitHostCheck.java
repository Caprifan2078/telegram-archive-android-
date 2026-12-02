package org.openarchive.telegram;
import java.util.Random;
public final class AnalystNoteLimitHostCheck {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        check(AnalystNoteLimit.clip("abc [#12345] tail",9).equals("abc …"),"no truncated reference");
        check(AnalystNoteLimit.clip("abc [#12345] tail",13).equals("abc [#12345]…"),"complete reference survives");
        check(AnalystNoteLimit.clip("abc [#12345] tail",5).equals("abc …"),"no partial prefix");
        check(AnalystNoteLimit.clip("abc😀tail",5).equals("abc…"),"no split emoji");
        check(AnalystNoteLimit.clip("abc",3).equals("abc"),"unchanged exact fit");
        check(AnalystNoteLimit.clip("abc",1).equals("…"),"smallest budget");
        Random rng=new Random(150);
        for(int i=0;i<10000;i++){
            String raw="я".repeat(rng.nextInt(50))+"😀 [#"+(1+rng.nextInt(1000000000))+"] текст 😀 [#7] конец";
            int budget=1+rng.nextInt(raw.length());
            String clipped=AnalystNoteLimit.clip(raw,budget);
            check(clipped.length()<=budget,"strict budget");
            int pos=0;
            while((pos=clipped.indexOf("[#",pos))>=0){int end=clipped.indexOf(']',pos);check(end>=0,"complete citation");pos=end+1;}
            for(int j=0;j<clipped.length();j++){
                char ch=clipped.charAt(j);
                if(Character.isHighSurrogate(ch))check(j+1<clipped.length()&&Character.isLowSurrogate(clipped.charAt(++j)),"surrogate pair");
                else if(Character.isLowSurrogate(ch))throw new AssertionError("orphan low surrogate");
            }
        }
        System.out.println("PASS "+checks+" assertions; 10000 random scenarios");
    }
}
