package org.openarchive.telegram;

public final class RussianFileCountHostCheck {
    public static void main(String[] args){
        int checks=0;
        for(int i=0;i<10000;i++){
            int last=i%100;
            String suffix="файлов";
            if(last<11||last>14){
                switch(i%10){case 1:suffix="файл";break;case 2:case 3:case 4:suffix="файла";break;default:break;}
            }
            String expected=i+" "+suffix;
            if(!expected.equals(RussianFileCount.label(i)))throw new AssertionError(expected);
            checks++;
        }
        if(!RussianFileCount.label(Long.MAX_VALUE).equals("9223372036854775807 файлов"))throw new AssertionError("long boundary");
        if(!RussianFileCount.label(Long.MIN_VALUE).equals("-9223372036854775808 файлов"))throw new AssertionError("negative boundary");
        System.out.println("PASS "+(checks+2)+" file-count checks");
    }
}
