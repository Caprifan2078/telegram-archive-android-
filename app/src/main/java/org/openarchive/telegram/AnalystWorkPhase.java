package org.openarchive.telegram;

/** Real task milestones, not estimated token or reasoning progress. */
enum AnalystWorkPhase {
    STARTING("Подготовка"), VERIFYING("Проверка модели"), RETRIEVING("Поиск источников"),
    INFERENCE("Формирование ответа"), SCANNING("Чтение блоков"), DOWNLOADING("Загрузка"),
    COMPLETE("Готово"), STOPPED("Остановлено");
    final String label;
    AnalystWorkPhase(String label){this.label=label;}
    static boolean pollAgain(boolean exists,boolean done){return pollAgain(exists,done,done);}
    static boolean pollAgain(boolean exists,boolean done,boolean rendered){return exists&&(!done||!rendered);}
    static String elapsed(long start,long end){
        long seconds=Math.max(0,(end-start)/1000);
        return String.format(java.util.Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
    }
}
