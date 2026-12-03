package org.openarchive.telegram;
import java.util.Random;
public final class StrictNovelGradeHostCheck {
    private static final String[][] UNITS={{"наташ","1813","замуж"}};
    private static int checks;
    private static void check(boolean yes,String name){if(!yes)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        if(args.length>0){check(NovelSummaryGrade.grade("Наташа вышла замуж в 1813 [#1] [#2]",UNITS,1).cited==0,"old metric credits ambiguous attribution");return;}
        String fact="Наташа вышла замуж в 1813";
        Random r=new Random(169);
        for(int i=0;i<5000;i++){
            long id=r.nextInt(10000000)+1;
            String right=" [#"+id+"]",wrong=" [#"+(id+1)+"]";
            var clean=NovelSummaryGrade.grade(fact+right,UNITS,id);
            check(clean.covered==1&&clean.cited==1&&clean.exclusiveCited==1,"exclusive correct ID");
            var ambiguous=NovelSummaryGrade.grade(fact+right+wrong,UNITS,id);
            check(ambiguous.cited==1&&ambiguous.exclusiveCited==0,"ambiguous multiple IDs");
            var malformed=NovelSummaryGrade.grade(fact+right+" [#",UNITS,id);
            check(malformed.cited==1&&malformed.exclusiveCited==0,"malformed marker");
            var flagged=NovelSummaryGrade.grade(fact+right+" [неизвестный источник]",UNITS,id);
            check(flagged.cited==1&&flagged.exclusiveCited==0,"sanitized marker");
            var unrelated=NovelSummaryGrade.grade(fact+wrong+"\nДругой факт"+right,UNITS,id);
            check(unrelated.covered==1&&unrelated.exclusiveCited==0&&unrelated.cited==0,"unrelated line cannot validate fact");
            var repeated=NovelSummaryGrade.grade(fact+right+wrong+"\n"+fact+right+right,UNITS,id);
            check(repeated.exclusiveCited==1,"one unambiguous occurrence sufficient");
        }
        System.out.println("PASS "+checks+" checks; 5000 randomized citation sets");
    }
}
