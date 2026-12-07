package org.openarchive.telegram;

import java.io.*;

/** Verify a SAF destination against the private staged PDF before announcing success.
 * All reads are bounded. Never delete or attempt to repair a provider-owned document.
 */
final class PdfExportGate {
    interface Target {
        OutputStream openWrite() throws IOException;
        InputStream openRead() throws IOException;
    }
    interface Progress {void update(String phase);}
    static final int BUFFER=64*1024;
    private PdfExportGate(){}

    static void saveAndVerify(File staged,Target target,PdfExportControl control,Progress progress)throws IOException{
        if(!staged.isFile()||staged.length()<=0)throw new IOException("Подготовленный PDF пуст или недоступен");
        if(!control.beginCommit())throw new InterruptedIOException("Экспорт PDF отменён");
        if(progress!=null)progress.update("Сохранение готового файла…");
        try(InputStream in=new FileInputStream(staged);OutputStream out=target.openWrite()){
            if(out==null)throw new IOException("Нет доступа к файлу");
            byte[] buf=new byte[BUFFER];int n;
            while((n=read(in,buf,0,buf.length))!=-1)out.write(buf,0,n);
            out.flush();
        }
        if(progress!=null)progress.update("Проверка записанного PDF…");
        try(InputStream expected=new FileInputStream(staged);InputStream actual=target.openRead()){
            if(actual==null)throw new IOException("Файл недоступен для чтения");
            byte[] left=new byte[BUFFER],right=new byte[BUFFER];int n;
            while((n=read(expected,left,0,left.length))!=-1){
                int filled=0;
                while(filled<n){
                    int count=read(actual,right,filled,n-filled);
                    if(count<0)throw new EOFException("PDF обрезан");
                    filled+=count;
                }
                for(int i=0;i<n;i++)if(left[i]!=right[i])throw new IOException("Содержимое PDF изменилось");
            }
            if(actual.read()!=-1)throw new IOException("Лишние байты в PDF");
        }catch(IOException|RuntimeException failure){
            throw new IOException("Не удалось подтвердить целостность записанного PDF. Файл может быть неполным или недоступным для чтения.",failure);
        }
    }

    private static int read(InputStream in,byte[] buf,int offset,int length)throws IOException{
        int n=in.read(buf,offset,length);
        if(n!=0)return n;
        // A nonstandard provider may return zero despite a nonempty request.
        // Fall back to a single byte instead of spinning indefinitely.
        int b=in.read();
        if(b<0)return -1;
        buf[offset]=(byte)b;return 1;
    }
}
