package org.openarchive.telegram;

/** Uses the actual ranker and excerpt selector. No model or Android required. */
public final class AnalystCompactExcerptHostCheck {
    public static void main(String[] args) {
        int cases=0;
        for(String[] pair:new String[][]{
            {"пьер","Пье́р"},{"платон","Пла́тон"},{"наташа","Ната́ша"},
            {"каратаев","Карата́ев"},{"пьер","Пьер"},{"елка","Ёлка"},
            {"йод","йод"},{"мир","мир"}
        }){
            for(int budget:new int[]{32,64,140}){
                String raw="Вступление без подходящих сведений. ".repeat(5)
                    +"Вот "+pair[1]+" — подтверждение факта. "+"Конец абзаца. ".repeat(8);
                String result=new AnalystCompactExcerpt(pair[0]).select(raw,budget);
                if(!result.contains(pair[1])||result.length()>budget)
                    throw new AssertionError(pair[0]+" / "+budget+": "+result);
                cases++;
            }
        }
        AnalystCompactExcerpt numeric=new AnalystCompactExcerpt("За кого вышла замуж княжна Марья в 1814 году?");
        java.util.List<String> candidates=java.util.Arrays.asList(
            "Китти вышла замуж за старика, княжна Марья прочла письмо.",
            "В 1814 году был сильный мороз.",
            "Княжна Марья вышла замуж в 18140 году.",
            "Другие обстоятельства.",
            "Осенью 1814-го года Николай женился на княжне Марье.");
        if(numeric.numericPriority(candidates,140)!=4)throw new AssertionError("Exact year and topic omitted");
        if(numeric.numericPriority(candidates.subList(0,4),140)!=-1)throw new AssertionError("Numeric-only or partial number promoted");
        if(new AnalystCompactExcerpt("Княжна Марья").numericPriority(candidates,140)!=-1)throw new AssertionError("Non-numeric question reordered");
        if(new AnalystCompactExcerpt("1814").numericPriority(candidates,140)!=-1)throw new AssertionError("Numeric-only question reordered");
        if(numeric.numericPriority(java.util.Arrays.asList(candidates.get(4),candidates.get(4)),140)!=0)throw new AssertionError("Unstable tie");
        String raw="Пьер Андрей Наташа. "+"Отступление. ".repeat(20)+"Пьер в 1814 году вернулся.";
        String result=new AnalystCompactExcerpt("Пьер Андрей Наташа 1814").select(raw,100);
        if(!result.contains("1814")||!result.contains("Пьер")||result.length()>100)throw new AssertionError("Numeric window lost: "+result);
        cases+=6;
        System.out.println("Compact excerpt regressions passed: "+cases);
    }
}
