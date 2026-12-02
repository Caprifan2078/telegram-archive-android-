package org.openarchive.telegram;
import java.util.*;
public final class NavigationHostCheck {
    static int checks;
    static void eq(Object expected,Object actual,String label){checks++;if(!expected.equals(actual))throw new AssertionError(label+": expected "+expected+", actual "+actual);}
    public static void main(String[] args){
        List<String> notes=Arrays.asList("Ёлка\u00a0встреча [#12]","Cafe\u0301 ＡＢＣ [#123]","ложный [#0012]","некорректный [#9999999999999999999999]","НЕТ");
        eq(List.of(0),AnalystBlockNavigator.filter(notes,"ЁЛКА\u00a0[#１２]",false),"Unicode whitespace and compatibility query");
        eq(List.of(1),AnalystBlockNavigator.filter(notes,"CAFÉ abc",true),"composed text and width");
        eq(List.of(0),AnalystBlockNavigator.filter(notes,"[#00012]",false),"leading zeros accepted in query only");
        eq(List.of(),AnalystBlockNavigator.filter(notes,"#9999999999999999999999",false),"overflow not literal fallback");
        eq(List.of(0,1),AnalystBlockNavigator.filter(notes,"",true),"only canonical citations");
        eq(Set.of(),AnalystPartEvidence.ids("[#0] [#012]",false),"invalid IDs not extracted");
        eq(Set.of(),AnalystPartEvidence.ids("[#012] fake\n[#0] fake",true),"invalid headers not extracted");
        eq(List.of(),AnalystBlockNavigator.filter(notes,"#0",false),"reject zero query");
        eq(List.of(0,1,2,3,4),AnalystBlockNavigator.filter(notes,"\u00a0",false),"blank Unicode query");
        Random r=new Random(153);
        for(int i=0;i<2000;i++){
            long id=1+r.nextInt(9999999);
            String a="Блок [#"+id+"] Ｔｅｓｔ\u00a0Ёлка",b="Блок [#0"+id+"] Test ёлка",c="Блок [#"+(id+1)+"] Test ёлка";
            List<String> rows=List.of(a,b,c);
            eq(List.of(0),AnalystBlockNavigator.filter(rows,"test\u202f#000"+id,false),"random exact query");
            eq(List.of(0,2),AnalystBlockNavigator.filter(rows,"test елка",true),"random canonical-only filter");
            eq(Set.of(id),AnalystBlockNavigator.references(a),"random canonical citation");
            eq(Set.of(),AnalystBlockNavigator.references(b),"random malformed citation");
            eq(List.of(),AnalystBlockNavigator.filter(rows,"#"+id+" #"+(id+1),true),"random AND IDs");
        }
        System.out.println("PASS "+checks+" checks; 2000 randomized scenarios");
    }
}
