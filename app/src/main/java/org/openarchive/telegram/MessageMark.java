package org.openarchive.telegram;

/** Stable persisted identifiers, independent of palette, author color and jump highlight. */
final class MessageMark {
    static final int NONE=0;
    static final int YELLOW=1, GREEN=2, BLUE=3, RED=4;
    private static final String[] LABELS={"Без метки","Жёлтая","Зелёная","Синяя","Красная"};
    private static final int[] COLORS={0,0xffd6a52b,0xff36a66a,0xff438bdf,0xffd75a60};
    static boolean valid(int value){return value>=NONE&&value<LABELS.length;}
    static int normalize(int value){return valid(value)?value:NONE;}
    static String label(int value){return LABELS[normalize(value)];}
    static String[] labels(){return LABELS.clone();}
    static int color(int value){return COLORS[normalize(value)];}
    private MessageMark(){}
}
