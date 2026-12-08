package org.openarchive.telegram;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/** Real reference validation, exact output bytes and tamper rejection without Android. */
public final class PendingPickerExportHostCheck {
    private static long checks;
    private static void require(boolean good,String label){if(!good)throw new AssertionError(label);checks++;}
    private static void reject(PendingPickerExport.Text request,String changed)throws Exception{
        try{request.verifiedBytes(changed);throw new AssertionError("Changed source accepted");}
        catch(IOException expected){checks++;}
    }
    public static void main(String[] args)throws Exception{
        PendingPickerExport.Text abc=PendingPickerExport.Text.create("default",1,"abc");
        require(abc.digest.equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),"known SHA-256");
        require(PendingPickerExport.Text.restore("default",1,abc.digest)!=null,"restore");
        require(PendingPickerExport.Text.restore("../other",1,abc.digest)==null,"path traversal key");
        require(PendingPickerExport.Text.restore("a",0,abc.digest)==null,"invalid id");
        require(PendingPickerExport.Text.restore("a",1,"0".repeat(63))==null,"invalid digest");
        require(PendingPickerExport.Text.create("a",1,"")==null,"empty text");
        require(PendingPickerExport.Text.create("a".repeat(81),1,"a")==null,"key bound");
        reject(abc,null);reject(abc,"");reject(abc,"ABC");
        String root="content://test/tree/primary%3Aexport";
        PendingPickerExport.Media media=PendingPickerExport.Media.create("archive_1","photos/a%23b.jpg",root);
        require(media.matchesRoot(root),"exact tree");
        require(!media.matchesRoot(root+"/different"),"changed tree");
        require(!media.matchesRoot(null),"missing tree");
        require(!media.matchesRoot(""),"empty tree");
        require(PendingPickerExport.Media.restore(media.archive,media.path,media.rootDigest)!=null,"restore media");
        require(PendingPickerExport.Media.create("a","x".repeat(16384),root)!=null,"path limit");
        require(PendingPickerExport.Media.create("a","x".repeat(16385),root)==null,"path too long");
        require(PendingPickerExport.Media.create("a","x\0y",root)==null,"nul path");
        require(PendingPickerExport.Media.create("a","x",null)==null,"missing root");
        require(PendingPickerExport.Media.restore("a","x","Z".repeat(64))==null,"malformed hash");
        String[] parts={"A","я","😀","漢字","\r\n","\0","é","e\u0301","♬","12"," "};
        Random random=new Random(341);
        for(int i=0;i<10000;i++){
            StringBuilder builder=new StringBuilder("message ");
            int count=random.nextInt(90);
            for(int j=0;j<count;j++)builder.append(parts[random.nextInt(parts.length)]);
            String body=builder.toString();
            PendingPickerExport.Text original=PendingPickerExport.Text.create("archive_"+i,i+1,body);
            require(original!=null&&original.digest.length()==64,"fixed digest");
            PendingPickerExport.Text restored=PendingPickerExport.Text.restore(original.archive,original.messageId,original.digest);
            require(Arrays.equals(body.getBytes(StandardCharsets.UTF_8),restored.verifiedBytes(body)),"exact Unicode bytes");
            reject(restored,body+"x");
            reject(restored,"x"+body);
            String directory="local:/synthetic/archive/"+i;
            PendingPickerExport.Media selected=PendingPickerExport.Media.create("archive_"+i,"photos/"+i+".jpg",directory);
            require(selected.matchesRoot(directory)&&!selected.matchesRoot(directory+"/new"),"root binding");
        }
        String large="Б😀\r\n".repeat(200000);
        PendingPickerExport.Text big=PendingPickerExport.Text.create("default",Long.MAX_VALUE,large);
        require(big.digest.length()==64,"large message metadata remains bounded");
        require(Arrays.equals(large.getBytes(StandardCharsets.UTF_8),big.verifiedBytes(large)),"large message exact bytes");
        reject(big,large+"!");
        System.out.println("PASS "+checks+" picker reference checks; 10000 randomized Unicode roundtrips and tamper checks");
    }
}
