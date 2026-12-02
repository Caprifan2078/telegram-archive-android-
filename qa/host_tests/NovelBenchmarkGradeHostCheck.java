package org.openarchive.telegram;
public final class NovelBenchmarkGradeHostCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] args){
        String p="Источники:\n[#901] Аня | Встречу перенесли на 17:45.\n[#902] Борис | Я вернулся домой в 10:00.";
        String answer="17:45", evidence="встречу перенесли на 17:45";
        check(NovelBenchmarkGrade.grade("17:45 [#901]",p,answer,evidence).pass(),"correct fact and source");
        check(NovelBenchmarkGrade.grade("10:00 [#901]",p,answer,evidence).status().equals("WRONG_FACT"),"incorrect fact with valid citation");
        check(NovelBenchmarkGrade.grade("17:45 [#902]",p,answer,evidence).status().equals("WRONG_SOURCE"),"correct fact unrelated source");
        check(NovelBenchmarkGrade.grade("17:45 [#999]",p,answer,evidence).status().equals("MISSING_OR_UNKNOWN_CITATION"),"fabricated source");
        check(!NovelBenchmarkGrade.grade("17:45 [#901] [#999]",p,answer,evidence).pass(),"mixed known and fabricated sources");
        check(!NovelBenchmarkGrade.grade("17:45",p,answer,evidence).pass(),"missing citation");
        check(NovelBenchmarkGrade.grade("17:45 [#901]","[#901] Аня | Привет",answer,evidence).status().equals("RETRIEVAL_MISS"),"missing supporting passage");
        check(!NovelBenchmarkGrade.exactFact("Двое детей [#412]","4|четыре"),"citation number is not answer");
        check(!NovelBenchmarkGrade.exactFact("Не в 1813, а в 1815","1813"),"negation");
        check(NovelBenchmarkGrade.exactFact("  Фёдор Долохов [#2]. ","федор долохов"),"Russian normalization");
        check(!NovelBenchmarkGrade.grade(null,p,answer,evidence).pass(),"empty output");
        check(NovelBenchmarkGrade.fold(" \tФёдор\u00a0Долохов\u2003 ").equals("федор долохов"),"portable Unicode whitespace");
        check(NovelBenchmarkGrade.fold("A\u0085B").equals("a b"),"NEL whitespace");
        check(NovelBenchmarkGrade.sources("Вопрос: [#901] Встречу перенесли на 17:45").isEmpty(),"non-header source not counted");
    }
}
