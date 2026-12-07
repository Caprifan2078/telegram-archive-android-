package org.openarchive.telegram;

import java.io.*;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Pinned community Sherpa-ONNX conversion of the MIT GigaAM-v4 RU+EN model.
 * Download only four data files; never execute code from the model repository.
 */
final class GigaAmV4Bundle {
    static final String REPOSITORY="Dmitriy-yiu/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28";
    static final String REVISION="c31066d47cb52bca492b1f770c087fe95cdbe913";
    static final String BASE_URL="https://huggingface.co/"+REPOSITORY+"/resolve/"+REVISION+"/";
    static final long TOTAL_BYTES=247400177L;
    static final long MIN_FREE_BYTES=600000000L;

    static void verify(File dir,AtomicBoolean cancel)throws Exception{
        File marker=new File(dir,"verified.properties");
        if(!dir.isDirectory()||!marker.isFile())throw new IOException("GigaAM v4 не установлена");
        Properties verified=new Properties();
        try(InputStream in=new FileInputStream(marker)){verified.load(in);}
        if(!REPOSITORY.equals(verified.getProperty("repository"))||
            !REVISION.equals(verified.getProperty("revision")))
            throw new IOException("Версия GigaAM v4 не совпадает");
        SpeechModelFiles.Spec spec=SpeechModelFiles.GIGA4;
        long total=0;
        for(int i=0;i<spec.names.length;i++){
            SpeechModelFiles.cancelled(cancel);
            File file=new File(dir,spec.names[i]);
            if(!file.isFile()||file.length()!=spec.limits[i]||
                !spec.hashes[i].equals(verified.getProperty(spec.names[i]))||
                !spec.hashes[i].equals(SpeechModelFiles.hash(file,cancel)))
                throw new IOException("Контрольная сумма GigaAM v4 не совпала: "+spec.names[i]);
            total+=file.length();
        }
        if(total!=TOTAL_BYTES)throw new IOException("Размер комплекта GigaAM v4 не совпадает");
    }

    static File install(File root,AtomicBoolean cancel,Consumer<String> progress)throws Exception{
        SpeechModelFiles.Spec spec=SpeechModelFiles.GIGA4;
        File dir=SpeechModelFiles.directory(root,spec);
        File parent=dir.getParentFile();
        if(parent==null||(!parent.isDirectory()&&!parent.mkdirs()))throw new IOException("Нет папки моделей");
        if(SpeechBundleRecovery.restoreMissing(dir,"gigaam-v4-stage-","gigaam-v4-old-",cancel,GigaAmV4Bundle::verify)){
            progress.accept("Проверенная модель восстановлена из прерванной установки.");
            return dir;
        }
        try{verify(dir,cancel);return dir;}
        catch(InterruptedIOException interrupted){throw interrupted;}
        catch(Exception invalid){/* Keep the old directory untouched until a verified replacement is ready. */}
        if(parent.getUsableSpace()>0&&parent.getUsableSpace()<MIN_FREE_BYTES)
            throw new IOException("Для GigaAM v4 нужно не менее 600 МБ свободного места для безопасной установки");

        File stage=Files.createTempDirectory(parent.toPath(),"gigaam-v4-stage-").toFile();
        HttpURLConnection connection=null;
        try{
            Properties verified=new Properties();
            verified.setProperty("repository",REPOSITORY);
            verified.setProperty("revision",REVISION);
            long total=0;
            for(int i=0;i<spec.names.length;i++){
                SpeechModelFiles.cancelled(cancel);
                File temporary=File.createTempFile("gigaam-v4-",".part",stage);
                long bytes=0,last=0;
                MessageDigestHolder digest=new MessageDigestHolder();
                try{
                    connection=SpeechModelFiles.connect(BASE_URL+spec.names[i],cancel);
                    try(InputStream in=new BufferedInputStream(connection.getInputStream());
                        FileOutputStream out=new FileOutputStream(temporary)){
                        byte[] buffer=new byte[65536];int n;
                        while((n=in.read(buffer))!=-1){
                            SpeechModelFiles.cancelled(cancel);
                            bytes+=n;
                            if(bytes>spec.limits[i])throw new IOException("Файл GigaAM v4 больше ожидаемого: "+spec.names[i]);
                            digest.update(buffer,0,n);out.write(buffer,0,n);
                            if(bytes-last>=4194304L){
                                last=bytes;
                                progress.accept("GigaAM v4 · "+(i+1)+"/4 · "+(total+bytes)/1048576+" / "+TOTAL_BYTES/1048576+" МиБ");
                            }
                        }
                        out.getFD().sync();
                    }
                }finally{
                    if(connection!=null){connection.disconnect();connection=null;}
                }
                String hash=digest.finish();
                if(bytes!=spec.limits[i]||!spec.hashes[i].equals(hash))
                    throw new IOException("Контрольная сумма GigaAM v4 не совпала: "+spec.names[i]);
                File destination=new File(stage,spec.names[i]);
                if(!temporary.renameTo(destination))throw new IOException("Не удалось сохранить "+spec.names[i]);
                verified.setProperty(spec.names[i],hash);
                total+=bytes;
                progress.accept("GigaAM v4 · "+(i+1)+"/4 · "+total/1048576+" / "+TOTAL_BYTES/1048576+" МиБ");
            }
            if(total!=TOTAL_BYTES)throw new IOException("Неполный комплект GigaAM v4");
            try(FileOutputStream out=new FileOutputStream(new File(stage,"verified.properties"))){
                verified.store(out,"Verified GigaAM v4 model files");
                out.getFD().sync();
            }
            verify(stage,cancel);
            SpeechModelFiles.cancelled(cancel);

            File backup=Files.createTempDirectory(parent.toPath(),"gigaam-v4-old-").toFile();
            if(!backup.delete())throw new IOException("Не удалось подготовить резервную папку модели");
            boolean moved=dir.exists();
            if(moved&&!dir.renameTo(backup))throw new IOException("Не удалось заменить старую GigaAM v4");
            if(!stage.renameTo(dir)){
                if(moved&&!backup.renameTo(dir))
                    throw new IOException("Не удалось сохранить новую GigaAM v4 и восстановить старую модель");
                throw new IOException("Не удалось сохранить проверенную GigaAM v4");
            }
            if(moved)clean(backup);
            progress.accept("GigaAM v4 · проверка завершена");
            return dir;
        }finally{
            if(connection!=null)connection.disconnect();
            if(stage.exists())clean(stage);
        }
    }

    private static final class MessageDigestHolder {
        private final java.security.MessageDigest digest;
        MessageDigestHolder()throws Exception{digest=java.security.MessageDigest.getInstance("SHA-256");}
        void update(byte[] bytes,int offset,int length){digest.update(bytes,offset,length);}
        String finish(){return SpeechModelFiles.hex(digest.digest());}
    }
    private static void clean(File dir){
        File[] children=dir.listFiles();
        if(children!=null)for(File file:children)if(file.isFile())file.delete();
        dir.delete();
    }
    private GigaAmV4Bundle(){}
}
