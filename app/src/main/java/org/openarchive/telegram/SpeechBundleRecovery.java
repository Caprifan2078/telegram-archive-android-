package org.openarchive.telegram;

import java.io.*;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicBoolean;

/** Recover only a fully verified, app-private bundle left by an interrupted install.
 * Called under the existing speech engine lock; never scans user archives.
 */
final class SpeechBundleRecovery {
    interface Verifier { void verify(File dir,AtomicBoolean cancel)throws Exception; }

    static boolean restoreMissing(File target,String stagePrefix,String backupPrefix,
            AtomicBoolean cancel,Verifier verifier)throws Exception{
        SpeechModelFiles.cancelled(cancel);
        if(target.exists())return false;
        File parent=target.getParentFile();
        if(parent==null)return false;
        File[] candidates=parent.listFiles(file->{
            String name=file.getName();
            return file.isDirectory()&&!java.nio.file.Files.isSymbolicLink(file.toPath())&&
                (name.startsWith(stagePrefix)||name.startsWith(backupPrefix));
        });
        if(candidates==null)return false;
        // Prefer most recently modified candidate; bound potentially expensive verification.
        Arrays.sort(candidates,Comparator.comparingLong(File::lastModified).reversed().thenComparing(File::getName));
        for(int i=0;i<Math.min(candidates.length,16);i++){
            SpeechModelFiles.cancelled(cancel);
            File candidate=candidates[i];
            try{verifier.verify(candidate,cancel);}
            catch(InterruptedIOException interrupted){throw interrupted;}
            catch(IOException|IllegalArgumentException invalid){continue;}
            SpeechModelFiles.cancelled(cancel);
            if(target.exists())return false;
            if(!candidate.renameTo(target))throw new IOException("Не удалось восстановить проверенную модель");
            return true;
        }
        return false;
    }
    private SpeechBundleRecovery(){}
}
