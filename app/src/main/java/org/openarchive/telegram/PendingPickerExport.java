package org.openarchive.telegram;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Bounded picker state. Never persist full private message text or an arbitrary database path. */
final class PendingPickerExport {
    private PendingPickerExport(){}
    static boolean validArchive(String key){return key!=null&&key.matches("[a-zA-Z0-9_-]{1,80}");}
    private static boolean validHash(String hash){return hash!=null&&hash.matches("[0-9a-f]{64}");}
    private static String hash(byte[] bytes){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
            char[] hex=new char[digest.length*2];String alphabet="0123456789abcdef";
            for(int i=0;i<digest.length;i++){int b=digest[i]&255;hex[i*2]=alphabet.charAt(b>>>4);hex[i*2+1]=alphabet.charAt(b&15);}
            return new String(hex);
        }catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static String hash(String value){return hash(value.getBytes(StandardCharsets.UTF_8));}
    static final class Text {
        final String archive,digest;final long messageId;
        private Text(String archive,long messageId,String digest){this.archive=archive;this.messageId=messageId;this.digest=digest;}
        static Text restore(String archive,long id,String digest){
            return validArchive(archive)&&id>0&&validHash(digest)?new Text(archive,id,digest):null;
        }
        static Text create(String archive,long id,String body){
            if(body==null||body.isEmpty()||!validArchive(archive)||id<=0)return null;
            return restore(archive,id,hash(body));
        }
        byte[] verifiedBytes(String body)throws IOException{
            if(body==null||body.isEmpty())throw new IOException("Исходное сообщение не найдено");
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            if(!digest.equals(hash(bytes)))throw new IOException("Исходное сообщение изменилось; повтори экспорт");
            return bytes;
        }
    }
    static final class Media {
        final String archive,path,rootDigest;
        private Media(String archive,String path,String rootDigest){this.archive=archive;this.path=path;this.rootDigest=rootDigest;}
        static Media restore(String archive,String path,String digest){
            return validArchive(archive)&&path!=null&&!path.isEmpty()&&path.length()<=16384&&path.indexOf(0)<0&&validHash(digest)?
                new Media(archive,path,digest):null;
        }
        static Media create(String archive,String path,String root){
            if(root==null||root.isEmpty())return null;
            return restore(archive,path,hash(root));
        }
        boolean matchesRoot(String root){return root!=null&&!root.isEmpty()&&rootDigest.equals(hash(root));}
    }
}
