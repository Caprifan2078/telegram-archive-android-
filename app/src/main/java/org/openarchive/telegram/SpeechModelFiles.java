package org.openarchive.telegram;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Only public model files travel over the network. Every byte of every model is verified. */
final class SpeechModelFiles {
    static final String TOKEN_SHA="b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126";
    static final class Spec {
        final String key, revision, label;
        final String[] names, hashes;
        final long[] limits;
        Spec(String key,String revision,String label,String encoder,String decoder,long encLimit,long decLimit){
            this.key=key;this.revision=revision;this.label=label;
            names=new String[]{key+"-encoder.int8.onnx",key+"-decoder.int8.onnx",key+"-tokens.txt"};
            hashes=new String[]{encoder,decoder,TOKEN_SHA};
            limits=new long[]{encLimit,decLimit,1000000};
        }
        Spec(String key,String revision,String label,String[] names,String[] hashes,long[] limits){
            this.key=key;this.revision=revision;this.label=label;this.names=names;this.hashes=hashes;this.limits=limits;
        }
        String url(int index){return "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-"+key+"/resolve/"+revision+"/"+names[index];}
    }
    static final Spec TINY=new Spec("tiny","65176e2deb88badc814a94058666cadccc29b61c","Whisper Tiny · ~104 МБ",
        "d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434",
        "d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925",14000000L,91000000L);
    static final Spec BASE=new Spec("base","08ea75619ad84db511cd6fbf16f8c197a7d0022a","Whisper Base · ~161 МБ",
        "b90fb820e582532c33d146fecaa72177b85b910b15ab780f0b3fe4b595a24f3d",
        "9759d217388a01b3a4c7c15533201067b48ae819c4daafc8624e64b9409dc02d",30000000L,135000000L);
    static final Spec GIGA=new Spec("gigaam","d63719e3e78223a42b779a5eb84d666c188d8f46","GigaAM v3 · русский · ~170 МБ загрузка",
        new String[]{"encoder.int8.onnx","decoder.onnx","joiner.onnx","tokens.txt"},
        new String[]{"369f35a71bf288d3b8e0391fabd8dba5f2314088d440bca474056b7b4b6e66bf",
            "38fc7475443ea2a26f63211ca350f73ac50fff824ab7a3876ee2bd610c53bbc4",
            "602ff7017a93311aad34df1437c8d7f49911353c13d6eae7a6ee7b041339465c",null},
        new long[]{240000000L,6000000L,4000000L,1000000L});
    // Explicit experimental choice only; v3 remains the automatic Russian default.
    static final Spec GIGA4=new Spec("gigaam_v4","c31066d47cb52bca492b1f770c087fe95cdbe913",
        "GigaAM v4 · русский · эксперимент · ~247 МБ",
        new String[]{"encoder.int8.onnx","decoder.onnx","joiner.onnx","tokens.txt"},
        new String[]{
            "fb46dc31e87e4984dae9a2505dceb2cb9bf7b45dc12992dd09425dc0a773ce9d",
            "af4b2b18119edd8886f7f1707e425fdf6d33b04fecee10694946c097b75073d2",
            "5dd00da87105cefba92ee239a04d6e1fdb8b22c3e8240223aa435da732828aee",
            "4af4f59269ff664ea6a55838b12fa0cb5e07bd5e019202b4d38b3fbc9275e923"
        },
        new long[]{240077125L,4600143L,2712927L,9982L});
    static boolean isGigaAm(Spec spec){return spec==GIGA||spec==GIGA4;}
    static final long MIB=1024L*1024L;
    static long minimumMemoryBytes(Spec spec){
        if(spec==GIGA4)return 1400L*MIB; // provisional conservative floor; validate on physical ARM64
        if(spec==GIGA)return 1100L*MIB;
        if(spec==BASE)return 750L*MIB;
        if(spec==TINY)return 500L*MIB;
        throw new IllegalArgumentException("Unknown speech model");
    }
    static boolean hasEnoughMemory(Spec spec,long availableBytes,boolean lowMemory){
        return !lowMemory&&availableBytes>=minimumMemoryBytes(spec);
    }
    /** Respect explicit choices; otherwise select the strongest installed model that fits
     * current memory, then the best downloadable option. GigaAM led a 12-clip Russian pilot,
     * not a universal accuracy guarantee. */
    static Spec initialSelection(android.content.Context context,String preferred,String language){
        android.app.ActivityManager manager=(android.app.ActivityManager)context.getSystemService(android.content.Context.ACTIVITY_SERVICE);
        android.app.ActivityManager.MemoryInfo memory=new android.app.ActivityManager.MemoryInfo();
        if(manager!=null)manager.getMemoryInfo(memory);
        File root=context.getNoBackupFilesDir();
        long available=manager!=null&&!memory.lowMemory?memory.availMem:0L;
        return initialSelection(preferred,language,present(root,GIGA),present(root,BASE),present(root,TINY),available);
    }
    /** Compatibility helper for tests which model a device with enough memory for Base,
     * and optionally enough for GigaAM. */
    static Spec initialSelection(String preferred,String language,boolean gigaPresent,boolean basePresent,
            boolean tinyPresent,boolean enoughGigaMemory){
        return initialSelection(preferred,language,gigaPresent,basePresent,tinyPresent,
            (enoughGigaMemory?minimumMemoryBytes(GIGA):800L*MIB));
    }
    static Spec initialSelection(String preferred,String language,boolean gigaPresent,boolean basePresent,
            boolean tinyPresent,long availableBytes){
        if("gigaam".equals(preferred)||"gigaam_v4".equals(preferred)||"base".equals(preferred)||"tiny".equals(preferred))return byKey(preferred);
        boolean enoughGiga=availableBytes>=minimumMemoryBytes(GIGA);
        boolean enoughBase=availableBytes>=minimumMemoryBytes(BASE);
        boolean enoughTiny=availableBytes>=minimumMemoryBytes(TINY);
        if("ru".equals(language)&&gigaPresent&&enoughGiga)return GIGA;
        if(basePresent&&enoughBase)return BASE;
        if(tinyPresent&&enoughTiny)return TINY;
        if("ru".equals(language)&&enoughGiga)return GIGA;
        if(enoughBase)return BASE;
        if(enoughTiny)return TINY;
        // No installed/downloadable model fits the current budget. Prefer the
        // lightest installed model; if none exists, offer Tiny rather than GigaAM.
        if(tinyPresent)return TINY;
        if(basePresent)return BASE;
        if("ru".equals(language)&&gigaPresent)return GIGA;
        return TINY;
    }
    static Spec byKey(String key){
        if("gigaam".equals(key))return GIGA;
        if("gigaam_v4".equals(key))return GIGA4;
        if("tiny".equals(key))return TINY;
        if("base".equals(key))return BASE;
        throw new IllegalArgumentException("Unknown speech model");
    }
    static File directory(File root,Spec spec){return new File(new File(root,"speech-models-v1"),spec.key);}
    static boolean present(File root,Spec spec){
        File dir=directory(root,spec);
        if(isGigaAm(spec)&&!new File(dir,"verified.properties").isFile())return false;
        for(int i=0;i<spec.names.length;i++){File f=new File(dir,spec.names[i]);if(!f.isFile()||f.length()<=0||f.length()>spec.limits[i])return false;}
        return true;
    }
    static void cancelled(AtomicBoolean cancel)throws InterruptedIOException{
        if(cancel.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
    }
    static String hex(byte[] bytes){
        StringBuilder out=new StringBuilder(bytes.length*2);
        for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));
        return out.toString();
    }
    static String hash(File file,AtomicBoolean cancel)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
            byte[] data=new byte[65536];int n;
            while((n=in.read(data))!=-1){cancelled(cancel);sha.update(data,0,n);}
        }
        return hex(sha.digest());
    }
    static File verify(File root,Spec spec,AtomicBoolean cancel)throws Exception{
        if(!present(root,spec))throw new IOException("Модель не установлена");
        File dir=directory(root,spec);
        if(spec==GIGA){GigaAmBundle.verify(dir,cancel);return dir;}
        if(spec==GIGA4){GigaAmV4Bundle.verify(dir,cancel);return dir;}
        for(int i=0;i<spec.names.length;i++)
            if(!spec.hashes[i].equals(hash(new File(dir,spec.names[i]),cancel)))throw new IOException("Контрольная сумма не совпала: "+spec.names[i]);
        return dir;
    }
    /** Separate repairable local model failures from audio decoding or network errors. */
    static final class RepairRequired extends IOException {
        RepairRequired(Throwable cause){super("Файлы модели отсутствуют или повреждены. Проверь и восстанови модель.",cause);}
    }
    static File verifyForRecognition(File root,Spec spec,AtomicBoolean cancel)throws Exception{
        cancelled(cancel);
        try{return verify(root,spec,cancel);}
        catch(InterruptedIOException interrupted){throw interrupted;}
        catch(IOException|IllegalArgumentException invalid){
            cancelled(cancel);
            throw new RepairRequired(invalid);
        }
    }
    // Never auto-follow a downgrade to plaintext HTTP or send credentials.
    static HttpURLConnection connect(String address,AtomicBoolean cancel)throws Exception{
        URL url=new URL(address);
        for(int i=0;i<8;i++){
            cancelled(cancel);
            if(!"https".equals(url.getProtocol()))throw new IOException("HTTPS required");
            HttpURLConnection connection=(HttpURLConnection)url.openConnection();
            connection.setConnectTimeout(15000);connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(false);
            int code;
            try{code=connection.getResponseCode();}catch(Exception error){connection.disconnect();throw error;}
            if(code==200)return connection;
            String location=connection.getHeaderField("Location");connection.disconnect();
            if(code<300||code>=400||location==null)throw new IOException("Сервер модели: HTTP "+code);
            url=new URL(url,location);
        }
        throw new IOException("Too many redirects");
    }
    static File install(File root,Spec spec,AtomicBoolean cancel,Consumer<String> progress)throws Exception{
        if(spec==GIGA)return GigaAmBundle.install(root,cancel,progress);
        if(spec==GIGA4)return GigaAmV4Bundle.install(root,cancel,progress);
        File dir=directory(root,spec);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Нет папки модели");
        long space=dir.getUsableSpace();
        for(int i=0;i<spec.names.length;i++){
            cancelled(cancel);
            File target=new File(dir,spec.names[i]);
            if(target.isFile()&&target.length()>0&&target.length()<=spec.limits[i]&&spec.hashes[i].equals(hash(target,cancel)))continue;
            if(space>0&&dir.getUsableSpace()<spec.limits[i]+16000000L)throw new IOException("Недостаточно места");
            File tmp=File.createTempFile("download-", ".part",dir);
            HttpURLConnection connection=null;
            try{
                connection=connect(spec.url(i),cancel);
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                long bytes=0,last=0;
                try(InputStream in=new BufferedInputStream(connection.getInputStream());FileOutputStream out=new FileOutputStream(tmp)){
                    byte[] data=new byte[65536];int n;
                    while((n=in.read(data))!=-1){
                        cancelled(cancel);bytes+=n;
                        if(bytes>spec.limits[i])throw new IOException("Файл модели превышает лимит");
                        sha.update(data,0,n);out.write(data,0,n);
                        if(bytes-last>=1048576){last=bytes;progress.accept("Модель "+(i+1)+"/3 · "+bytes/1048576+" МиБ");}
                    }
                    out.getFD().sync();
                }
                if(!spec.hashes[i].equals(hex(sha.digest())))throw new IOException("Контрольная сумма не совпала: "+spec.names[i]+". Файл не установлен.");
                cancelled(cancel);
                if(!tmp.renameTo(target))throw new IOException("Не удалось сохранить модель");
            }finally{if(connection!=null)connection.disconnect();if(tmp.exists())tmp.delete();}
        }
        return verify(root,spec,cancel);
    }
    private SpeechModelFiles(){}
}
