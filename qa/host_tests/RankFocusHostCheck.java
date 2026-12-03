package org.openarchive.telegram;

import java.util.*;

public final class RankFocusHostCheck {
    private static int checks;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
    public static void main(String[] args){
        if(args.length>0){
            switch(args[0]){
                case "focus":System.out.println(AnalystRankFocus.query(args[1]));return;
                case "broad":System.out.println(AnalystRanker.query(args[1]));return;
                case "rank":
                    AnalystRanker.Top top=new AnalystRanker.Top();
                    Scanner sc=new Scanner(System.in);
                    while(sc.hasNextLine()){String[] row=sc.nextLine().split("\\t");top.add(Long.parseLong(row[0]),AnalystRanker.score(hex(row[1]),1));}
                    for(long id:top.ids())System.out.println(id);
                    return;
                case "combine":
                    List<Long> left=new ArrayList<>(),right=new ArrayList<>();
                    for(String x:args[1].split(","))if(!x.isEmpty())left.add(Long.parseLong(x));
                    for(String x:args[2].split(","))if(!x.isEmpty())right.add(Long.parseLong(x));
                    for(long id:AnalystRankFocus.combine(left,right))System.out.println(id);
                    return;
                default:throw new IllegalArgumentException(args[0]);
            }
        }
        check(AnalystRankFocus.query(null).isEmpty(),"null");
        check(AnalystRankFocus.query("кто такой Раскольников?").isEmpty(),"single term unchanged");
        check(AnalystRankFocus.query("ёлка елка").isEmpty(),"same spelling group not independent");
        check(AnalystRankFocus.query("Когда Наташа вышла замуж?").contains(" AND "),"intersection");
        check(AnalystRankFocus.query("Наташа вышла замуж \" OR *)").equals(AnalystRankFocus.query("Наташа вышла замуж")),"syntax constrained");
        check(AnalystRankFocus.combine(List.of(9L,9L,8L,7L),List.of(8L,1L,2L,3L,4L,5L)).equals(List.of(9L,8L,1L,2L,3L,4L)),"dedup and quotas");
        check(AnalystRankFocus.combine(List.of(),List.of(4L,5L)).equals(List.of(4L,5L)),"broad fallback");
        Random r=new Random(158);
        for(int i=0;i<5000;i++){
            String anchor="target"+r.nextInt(10000000);
            String q=AnalystRankFocus.query("Старая тема Анна Борис Виктор\n"+anchor+" library １７");
            check(q.contains("body:"+anchor)&&q.contains("body:library")&&q.contains("body:17"),"latest anchors");
            check(q.split(" AND ",-1).length<=3,"bounded groups");
            List<Long> f=new ArrayList<>(),b=new ArrayList<>();
            for(int j=0;j<20;j++){f.add((long)r.nextInt(12));b.add((long)r.nextInt(12));}
            List<Long> result=AnalystRankFocus.combine(f,b);
            check(result.size()<=6&&new HashSet<>(result).size()==result.size(),"unique bounded");
            check(result.stream().allMatch(id->id>0&&(f.contains(id)||b.contains(id))),"no invented id");
            List<Long> expected=new ArrayList<>(new LinkedHashSet<>(f));expected.removeIf(id->id<=0);
            check(result.subList(0,Math.min(2,expected.size())).equals(expected.subList(0,Math.min(2,expected.size()))),"focused priority");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized scenarios");
    }
}
