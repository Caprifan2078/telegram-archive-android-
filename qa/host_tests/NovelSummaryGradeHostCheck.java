package org.openarchive.telegram;

import java.util.Random;
public final class NovelSummaryGradeHostCheck {
    static int checks;
    static void expect(int covered,int cited,int invalid,String answer,long id){
        String[][] units={{"1813","наташ","замуж"},{"1820","три дочер","один сын"}};
        NovelSummaryGrade.Result r=NovelSummaryGrade.grade(answer,units,id);
        if(r.covered!=covered||r.cited!=cited||r.invalid!=invalid||r.total!=2)
            throw new AssertionError(r.covered+"/"+r.cited+" invalid="+r.invalid+": "+answer);
        checks++;
    }
    public static void main(String[] args){
        expect(2,2,0,"Наташа вышла замуж в 1813. [#1]\nВ 1820 три дочери и один сын [#1]",1);
        expect(1,0,1,"Наташа вышла замуж в 1813 [#999]",1);
        expect(1,0,1,"Наташа вышла замуж в 1813 [#01]",1);
        expect(1,0,1,"Наташа вышла замуж в 1813 [#1",1);
        expect(0,0,0,"1813\nНаташа вышла замуж",1);
        expect(1,0,0,"Наташа вышла замуж в 1813\n[#1]",1);
        expect(0,0,0,"",1);
        Random r=new Random(160);
        for(int i=0;i<1000;i++){
            long id=r.nextInt(10000000)+1;
            expect(2,2,0,"Наташа вышла замуж в 1813 [#"+id+"]\nВ 1820 три дочери и один сын [#"+id+"]",id);
            expect(1,0,1,"Наташа вышла замуж в 1813 [#"+(id+1)+"]",id);
            expect(1,1,1,"Наташа вышла замуж в 1813 [#"+id+"] [#999999999999999999999999999999]",id);
        }
        System.out.println("PASS "+checks+" diagnostic grader checks");
    }
}
