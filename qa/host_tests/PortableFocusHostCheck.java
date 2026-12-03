package org.openarchive.telegram;
import java.util.*;
public final class PortableFocusHostCheck {
    static int checks;
    static void eq(Object a,Object b){checks++;if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        if(args.length>0){System.out.println(AnalystRankFocus.portableQuery(args[0]));return;}
        eq("body:наташ* body:вышл* body:замуж*",AnalystRankFocus.portableQuery("Когда Наташа вышла замуж?"));
        eq("",AnalystRankFocus.portableQuery("ёлка елка"));
        eq("",AnalystRankFocus.portableQuery("Раскольников"));
        eq("",AnalystRankFocus.portableQuery(null));
        Random r=new Random(161);
        for(int i=0;i<2000;i++){
            String anchor="target"+r.nextInt(10000000);
            eq("body:"+anchor+" body:library body:17",AnalystRankFocus.portableQuery("Старая тема\n"+anchor+" library １７ OR (\"* )"));
        }
        System.out.println("PASS "+checks+" portable-query checks");
    }
}
