package org.openarchive.telegram;
import java.util.Random;
public final class ScanLayoutHostCheck {
    static int checks;
    static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        String first="А".repeat(270)+". ",second="Наташа вышла замуж в 1813 году. ",body=first+second.repeat(10);
        if(args.length>0){check(body.charAt(279)==' ',"old hard cut splits a word");return;}
        int end=AnalystScanLayout.end(body,0,460,460);
        check(body.charAt(end-1)=='.',"sentence boundary");
        check(end<=460&&end>=230,"bounded substantial fragment");
        check(AnalystScanLayout.end("😀а",0,1,460)==2,"one code point");
        check(AnalystScanLayout.end("я".repeat(1000),0,460,460)==460,"no boundary fallback");
        String question="я".repeat(140);
        String merge="[#1] "+"а".repeat(395)+"\n---\n[#2] "+"б".repeat(395);
        String p=AnalystScanPrompt.build("Объедини два конспекта по порядку. Сохрани важные факты из обоих.",question,merge,false,true,400);
        check(p.length()<=1300,"maximum merge budget: "+p.length());
        p=AnalystScanPrompt.build("Кратко ответь по этим сообщениям.",question,"я".repeat(640),true,true,400);
        check(p.length()<=1300,"maximum raw budget: "+p.length());
        Random r=new Random(162);
        for(int i=0;i<3000;i++){
            StringBuilder raw=new StringBuilder();
            for(int j=0;j<20+r.nextInt(150);j++)raw.append(new String[]{"😀","Наташа ","1813. ","б","\n","договор! ","\u00a0"}[r.nextInt(7)]);
            String s=raw.toString();StringBuilder joined=new StringBuilder();int count=0;
            for(int from=0;from<s.length();){
                int limit=1+r.nextInt(460),to=AnalystScanLayout.end(s,from,limit,460);
                check(to>from&&to<=s.length()&&to-from<=460,"forward and UTF16 bound");
                check(s.codePointCount(from,to)<=limit,"code point bound");
                check(to==s.length()||!Character.isLowSurrogate(s.charAt(to)),"surrogate boundary");
                joined.append(s,from,to);count+=s.codePointCount(from,to);from=to;
            }
            check(joined.toString().equals(s)&&count==s.codePointCount(0,s.length()),"exact coverage");
        }
        System.out.println("PASS "+checks+" layout checks; 3000 randomized texts");
    }
}
