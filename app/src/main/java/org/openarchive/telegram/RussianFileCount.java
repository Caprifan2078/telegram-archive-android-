package org.openarchive.telegram;

/** Counts in Russian UI labels, independent of the device language. */
final class RussianFileCount {
    private RussianFileCount(){}
    static String label(long count){
        long hundred=Math.abs(count%100),ten=Math.abs(count%10);
        String noun=hundred>=11&&hundred<=14?"файлов":ten==1?"файл":ten>=2&&ten<=4?"файла":"файлов";
        return count+" "+noun;
    }
}
