package org.openarchive.telegram;
import java.util.*;
public final class ExpandedNotesHostCheck {
    static int checks;
    static void check(boolean yes,String name){if(!yes)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        String first="[#1] Наташа вышла замуж в 1813",last="[#1] Наташа оставила пение";
        if(args.length>0){check(first.contains(last),"old final display loses late fact");return;}
        String extra=AnalystExpandedNotes.extra(first,List.of("Блок 1\n"+first+"\n"+last+"\n"+last));
        check(extra.contains(last)&&!extra.contains(first),"new whole cited line only");
        check(extra.indexOf(last)==extra.lastIndexOf(last),"dedup");
        check(AnalystExpandedNotes.extra(first,List.of(first,"[#999 incomplete","uncited prose")).isEmpty(),"skip malformed and uncited lines");
        check(AnalystExpandedNotes.extra(first,List.of()).isEmpty(),"empty");
        Random r=new Random(167);
        for(int i=0;i<3000;i++){
            List<String> blocks=new ArrayList<>();Set<String> originals=new HashSet<>();
            for(int j=0;j<20;j++){
                String line="[#"+(j+1)+"] факт "+i+" "+"😀я".repeat(r.nextInt(300));
                originals.add(line.trim());blocks.add("Блок "+j+"\n"+line+"\n"+line);
            }
            String result=AnalystExpandedNotes.extra(first,blocks);
            check(result.length()<=AnalystExpandedNotes.CAP,"bounded display");
            Set<String> seen=new HashSet<>();
            for(String line:result.split("\n"))if(!AnalystPartEvidence.ids(line,false).isEmpty()){
                check(originals.contains(line),"no invented or clipped line");
                check(seen.add(line),"unique line");
            }
            check(!seen.isEmpty(),"some notes visible");
        }
        System.out.println("PASS "+checks+" checks; 3000 randomized archives");
    }
}
