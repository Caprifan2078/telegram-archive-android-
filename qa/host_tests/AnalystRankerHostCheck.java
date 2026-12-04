package org.openarchive.telegram;
import java.nio.*;
import java.util.*;

public final class AnalystRankerHostCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("PASS "+name);}
    private static byte[] blob(int... ints){ByteBuffer b=ByteBuffer.allocate(ints.length*4).order(ByteOrder.nativeOrder());for(int i:ints)b.putInt(i);return b.array();}
    private static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
    public static void main(String[] args){
        if(args.length>0&&args[0].equals("query")){System.out.println(AnalystRanker.query(args[1]));return;}
        if(args.length>0&&args[0].equals("focus")){System.out.println(AnalystRankFocus.portableQuery(args[1]));return;}
        if(args.length>0&&(args[0].equals("rank")||args[0].equals("presence")||args[0].equals("fused"))){
            boolean fused=args[0].equals("fused"),presence=fused||args[0].equals("presence");
            int[] groups=presence?AnalystRanker.presenceGroups(args[1]):null;
            AnalystRanker.Top top=new AnalystRanker.Top(),alternate=new AnalystRanker.Top();
            Scanner sc=new Scanner(System.in);
            while(sc.hasNextLine()){String[] row=sc.nextLine().split("\\t");byte[] info=hex(row[1]);long id=Long.parseLong(row[0]);top.add(id,AnalystRanker.score(info,1));if(presence)alternate.add(id,AnalystRanker.presenceScore(info,1,groups));}
            for(long id:fused?AnalystRanker.fuse(top.ids(),alternate.ids()):presence?alternate.ids():top.ids())System.out.println(id);
            return;
        }
        check(AnalystRanker.root("наташи").equals("наташ"),"Russian case form");
        for(String[] pair:new String[][]{{"Пье́р","Пьер"},{"Ната́ша","Наташа"},{"Карата́ев","Каратаев"},{"е\u0308лка","ёлка"},{"и\u0306од","йод"},{"Како́й город?","Какой город?"}}){
            check(AnalystRanker.query(pair[0]).equals(AnalystRanker.query(pair[1])),"stress or canonical equivalent: "+pair[0]);
        }
        check(AnalystRanker.root("каратаева").equals("каратаев"),"surname case");
        check(AnalystRanker.root("каратаев").equals("каратаев"),"surname preserved");
        check(AnalystRanker.root("дуб").equals("дуб"),"short word preserved");
        check(AnalystRanker.query("Кто такой Раскольников?").equals("body:раскольников*"),"question filler removed");
        check(AnalystRanker.query("Во сколько в 17 часов?").contains("body:17"),"numeric anchor");
        check(AnalystRanker.query("ёлка").contains("body:елка*"),"Cyrillic spelling");
        for(String word:new String[]{"трехмерный","трёхмерный","трехмёрный","трёхмёрный"}){
            String q=AnalystRanker.query(word);
            check(new HashSet<>(Arrays.asList(q.split(" OR "))).equals(new HashSet<>(Arrays.asList("body:трехмерн*","body:трёхмерн*","body:трехмёрн*","body:трёхмёрн*"))),"complete bounded spelling alternatives: "+word);
            check(Arrays.equals(AnalystRanker.presenceGroups(q),new int[]{0,0,0,0}),"combined spellings remain one evidence group");
        }

        check(AnalystRanker.query("foo \" ) OR *").equals("body:foo"),"FTS syntax constrained");
        check(AnalystRanker.query("Кто такой?").isEmpty(),"empty query");
        check(AnalystRanker.score(new byte[8],1)==0,"malformed blob");
        // p=1,c=3,n=100, average sizes, current sizes, x triples by column
        double rare=AnalystRanker.score(blob(1,3,100,1,10,1,1,10,1,0,0,0,1,2,2,0,0,0),1);
        double common=AnalystRanker.score(blob(1,3,100,1,10,1,1,10,1,0,0,0,1,90,90,0,0,0),1);
        double shorter=AnalystRanker.score(blob(1,3,100,1,10,1,1,3,1,0,0,0,1,2,2,0,0,0),1);
        check(rare>common&&common>0,"rare word higher IDF");
        check(shorter>rare,"length normalization");
        check(AnalystRanker.fuse(Arrays.asList(1L,2L,3L,4L,5L,6L),Arrays.asList(3L,7L,8L,9L)).equals(Arrays.asList(1L,3L,2L,7L,8L,4L)),"same-cap classic-first interleave");
        check(AnalystRanker.fuse(Arrays.asList(1L,2L),Collections.emptyList()).equals(Arrays.asList(1L,2L)),"classic fallback");
        check(Arrays.equals(AnalystRanker.presenceGroups("body:елка* OR body:ёлка* OR body:дом"),new int[]{0,0,1}),"spelling groups");
        check(AnalystRanker.presenceScore(new byte[8],1,new int[]{0})==0,"presence malformed");
        byte[] doubleHit=blob(2,1,100,10,200,1,2,2,1,2,2);
        byte[] singleHit=blob(2,1,100,10,200,1,2,2,0,2,2);
        check(Math.abs(AnalystRanker.presenceScore(doubleHit,0,new int[]{0,0})-AnalystRanker.presenceScore(singleHit,0,new int[]{0,0}))<1e-12,"spelling alternatives do not double count");
        check(AnalystRanker.presenceScore(doubleHit,0,new int[]{0,1})>AnalystRanker.presenceScore(singleHit,0,new int[]{0,1}),"independent terms add evidence");
        AnalystRanker.Top top=new AnalystRanker.Top();
        for(int i=100;i>=1;i--)top.add(i,1);
        top.add(1,1);top.add(200,2);top.add(300,Double.NaN);
        check(top.ids().equals(Arrays.asList(200L,1L,2L,3L,4L,5L)),"bounded top six, stable ties, no duplicate");
    }
}
