package org.openarchive.telegram;
import java.util.*;
public final class DualSourceSearchHostCheck {
    record Row(long id,long original,String side,String text){}
    static int checks;
    static List<Row> find(List<Row> rows,String q,boolean only,Set<Long> cited){
        return AnalystSourcePages.filter(rows,q,only,cited,Row::id,Row::text,Row::side,Row::original);
    }
    static void eq(Object expected,Object actual){checks++;if(!expected.equals(actual))throw new AssertionError("expected "+expected+", actual "+actual);}
    public static void main(String[] args){
        Row a=new Row(1,123,"А","Ёлка встреча"),b=new Row(2,123,"Б","Отмена"),c=new Row(3,1,"А","Встреча"),d=new Row(4,123,"","А:#123");
        List<Row> rows=List.of(a,b,c,d);Set<Long> cited=Set.of(1L,3L);
        if(args.length>0){eq(List.of(a),AnalystSourcePages.filter(rows,"А:#123",false,cited,Row::id,Row::text));return;}
        eq(List.of(a),find(rows,"А:#123",false,cited));
        eq(List.of(b),find(rows,"Б:#123",false,cited));
        eq(List.of(b),find(rows,"B:[#１２３]",false,cited));
        eq(List.of(a),find(rows,"a:#000123 елка",false,cited));
        eq(List.of(),find(rows,"Б:#123",true,cited));
        eq(List.of(a),find(rows,"#1 А:#123",true,cited));
        eq(List.of(),find(rows,"#2 А:#123",false,cited));
        eq(List.of(),find(rows,"А:#123 Б:#123",false,cited));
        eq(List.of(),find(rows,"А:#0",false,cited));
        eq(List.of(),find(rows,"Б:#9999999999999999999999999",false,cited));
        eq(List.of(a),find(rows,"#1",false,cited));
        eq(List.of(a,c),find(rows,"встреча",false,cited));
        eq(rows,find(rows,"",false,cited));
        Random r=new Random(155);
        for(int i=0;i<5000;i++){
            long original=1+r.nextInt(10000000);
            Row left=new Row(1,original,"А","Факт"),right=new Row(2,original,"Б","Факт");
            List<Row> pair=List.of(left,right);
            eq(List.of(left),find(pair,"а:#"+original,false,Set.of(1L)));
            eq(List.of(right),find(pair,"b:[#"+original+"] факт",false,Set.of(1L)));
            eq(List.of(),find(pair,"б:#"+original,true,Set.of(1L)));
            eq(List.of(),find(pair,"а:#"+original+" #2",false,Set.of()));
            eq(List.of(right),find(pair,"#2",false,Set.of()));
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized scenarios");
    }
}
