package org.openarchive.telegram;

import java.io.*;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

/** Exact release archive verification; extract only four named regular files. */
final class GigaAmBundle {
    static final String NAME="sherpa-onnx-nemo-transducer-punct-giga-am-v3-russian-2025-12-16";
    static final String SHA="f9620a0099019c6afcee26525ef9ed3297fa50dd5691c1902af0c948fc1a470b";
    static final long BYTES=170197019L;
    static final String URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/"+NAME+".tar.bz2";
    static void verify(File dir,AtomicBoolean cancel)throws Exception{
        Properties p=new Properties();
        try(InputStream in=new FileInputStream(new File(dir,"verified.properties"))){p.load(in);}
        if(!SHA.equals(p.getProperty("archive")))throw new IOException("Версия модели не совпадает");
        SpeechModelFiles.Spec spec=SpeechModelFiles.GIGA;
        for(int i=0;i<spec.names.length;i++){
            File f=new File(dir,spec.names[i]);
            String expected=spec.hashes[i]==null?p.getProperty(spec.names[i]):spec.hashes[i];
            if(expected==null||!expected.matches("[0-9a-f]{64}")||!f.isFile()||f.length()<=0||f.length()>spec.limits[i]||
                !expected.equals(SpeechModelFiles.hash(f,cancel)))
                throw new IOException("Контрольная сумма не совпала: "+spec.names[i]);
        }
    }
    static File install(File root,AtomicBoolean cancel,Consumer<String> progress)throws Exception{
        SpeechModelFiles.Spec spec=SpeechModelFiles.GIGA;
        File dir=SpeechModelFiles.directory(root,spec),parent=dir.getParentFile();
        if(parent==null||(!parent.isDirectory()&&!parent.mkdirs()))throw new IOException("Нет папки модели");
        if(SpeechBundleRecovery.restoreMissing(dir,"gigaam-stage-","gigaam-old-",cancel,GigaAmBundle::verify)){
            progress.accept("Проверенная модель восстановлена из прерванной установки.");
            return dir;
        }
        try{verify(dir,cancel);return dir;}catch(InterruptedIOException interrupted){throw interrupted;}catch(Exception invalid){}
        if(parent.getUsableSpace()>0&&parent.getUsableSpace()<450000000L)throw new IOException("Для установки GigaAM нужно около 450 МБ свободного места");
        File archive=File.createTempFile("gigaam-", ".tar.bz2",parent);
        File stage=Files.createTempDirectory(parent.toPath(),"gigaam-stage-").toFile();
        HttpURLConnection connection=null;
        try{
            connection=SpeechModelFiles.connect(URL,cancel);
            long count=0,last=0;
            try(InputStream in=new BufferedInputStream(connection.getInputStream());FileOutputStream out=new FileOutputStream(archive)){
                byte[] buffer=new byte[65536];int n;
                while((n=in.read(buffer))!=-1){
                    SpeechModelFiles.cancelled(cancel);count+=n;
                    if(count>BYTES)throw new IOException("Размер архива модели не совпадает");
                    out.write(buffer,0,n);
                    if(count-last>=1048576){last=count;progress.accept("GigaAM · "+count/1048576+" / "+BYTES/1048576+" МиБ");}
                }out.getFD().sync();
            }
            if(count!=BYTES||!SHA.equals(SpeechModelFiles.hash(archive,cancel)))throw new IOException("Контрольная сумма архива GigaAM не совпала");
            progress.accept("Проверяю и распаковываю GigaAM…");
            Properties verified=new Properties();verified.setProperty("archive",SHA);
            try(TarArchiveInputStream tar=new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(archive))))){
                TarArchiveEntry e;long total=0;int entries=0;
                while((e=tar.getNextTarEntry())!=null){
                    SpeechModelFiles.cancelled(cancel);
                    if(++entries>2048||e.getSize()<0||e.getSize()>600000000L|| (total+=e.getSize())>600000000L)
                        throw new IOException("Архив модели превышает лимит распаковки");
                    int index=-1;
                    for(int i=0;i<spec.names.length;i++)if(e.getName().equals(NAME+"/"+spec.names[i])||e.getName().equals("./"+NAME+"/"+spec.names[i])||e.getName().equals(spec.names[i])){index=i;break;}
                    if(index<0)continue;
                    if(!e.isFile()||e.isSymbolicLink()||e.isLink()||e.getSize()<=0||e.getSize()>spec.limits[index])
                        throw new IOException("Недопустимый файл модели");
                    File output=new File(stage,spec.names[index]);
                    if(output.exists())throw new IOException("Повтор файла в архиве");
                    long remaining=e.getSize();
                    try(FileOutputStream out=new FileOutputStream(output)){
                        byte[] buffer=new byte[65536];
                        while(remaining>0){
                            SpeechModelFiles.cancelled(cancel);int n=tar.read(buffer,0,(int)Math.min(buffer.length,remaining));
                            if(n<0)throw new IOException("Повреждённый архив модели");
                            out.write(buffer,0,n);remaining-=n;
                        }out.getFD().sync();
                    }
                    String hash=SpeechModelFiles.hash(output,cancel);
                    if(spec.hashes[index]!=null&&!spec.hashes[index].equals(hash))throw new IOException("Контрольная сумма файла GigaAM не совпала: "+spec.names[index]);
                    verified.setProperty(spec.names[index],hash);
                }
            }
            try(FileOutputStream out=new FileOutputStream(new File(stage,"verified.properties"))){verified.store(out,null);out.getFD().sync();}
            verify(stage,cancel);SpeechModelFiles.cancelled(cancel);
            // Only the app-private model directory, never audio or archived messages.
            File backup=Files.createTempDirectory(parent.toPath(),"gigaam-old-").toFile();
            if(!backup.delete())throw new IOException("Не удалось подготовить папку");
            boolean moved=dir.exists();
            if(moved&&!dir.renameTo(backup))throw new IOException("Не удалось заменить модель");
            if(!stage.renameTo(dir)){
                if(moved)backup.renameTo(dir);
                throw new IOException("Не удалось сохранить модель");
            }
            if(moved)clean(backup);
            return dir;
        }finally{
            if(connection!=null)connection.disconnect();
            archive.delete();clean(stage);
        }
    }
    private static void clean(File dir){
        File[] children=dir.listFiles();if(children!=null)for(File file:children)if(file.isFile())file.delete();
        dir.delete();
    }
    private GigaAmBundle(){}
}
