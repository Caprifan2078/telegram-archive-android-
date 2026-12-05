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
        System.out.println("Compact excerpt regressions passed: "+cases);
    }
}
