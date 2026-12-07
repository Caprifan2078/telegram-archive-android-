package org.openarchive.telegram;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;

/** Bounded archive signature read; invalid providers cannot spin without progress. */
final class ArchiveMagicProbe {
    private ArchiveMagicProbe(){}
    static String detect(InputStream input)throws IOException{
        if(input==null)throw new IOException("Нет доступа к выбранному файлу");
        byte[] bytes=new byte[8];int read=0;
        while(read<bytes.length){
            checkInterrupted();
            int count=input.read(bytes,read,bytes.length-read);
            checkInterrupted();
            if(count<0)break;
            if(count==0||count>bytes.length-read)throw new IOException("Нет прогресса чтения архива. Проверь доступ к исходному файлу.");
            read+=count;
        }
        if(read>=6&&(bytes[0]&255)==0x37&&(bytes[1]&255)==0x7a
            &&(bytes[2]&255)==0xbc&&(bytes[3]&255)==0xaf
            &&(bytes[4]&255)==0x27&&(bytes[5]&255)==0x1c)return "7z";
        if(read>=4&&bytes[0]=='P'&&bytes[1]=='K'&&
            ((bytes[2]==3&&bytes[3]==4)||(bytes[2]==5&&bytes[3]==6)
              ||(bytes[2]==7&&bytes[3]==8)))return "zip";
        if(read>=7&&bytes[0]=='R'&&bytes[1]=='a'&&bytes[2]=='r'&&bytes[3]=='!'
            &&(bytes[4]&255)==0x1a&&(bytes[5]&255)==7
            &&((bytes[6]&255)==0||(bytes[6]&255)==1))return "rar";
        throw new IOException("Файл не похож на ZIP, 7z или RAR. Проверь формат архива.");
    }
    private static void checkInterrupted()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Чтение архива прервано");
    }
}
