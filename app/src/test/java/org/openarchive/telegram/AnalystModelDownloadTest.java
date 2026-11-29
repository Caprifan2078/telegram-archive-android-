package org.openarchive.telegram;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.Assert.*;

public class AnalystModelDownloadTest {
    @Rule public TemporaryFolder folder=new TemporaryFolder();
    private static final byte[] DATA="synthetic test weights".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private static AnalystModelCatalog.Model spec(byte[] bytes)throws Exception{
        StringBuilder digest=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))digest.append(String.format(Locale.ROOT,"%02x",b&255));
        return new AnalystModelCatalog.Model("test","Synthetic","QA","https://huggingface.co/qa/resolve/pinned/test.litertlm",bytes.length,digest.toString());
    }
    private static class Reply extends HttpURLConnection {
        final int status;final byte[] bytes;final long length;final String range;
        Reply(URI uri,int status,byte[] bytes,long length,String range)throws IOException{
            super(uri.toURL());this.status=status;this.bytes=bytes;this.length=length;this.range=range;
        }
        public int getResponseCode(){return status;}
        public long getContentLengthLong(){return length;}
        public String getHeaderField(String key){return "Content-Range".equalsIgnoreCase(key)?range:null;}
        public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public void connect(){}
    }
    @Test public void incompleteTransferResumesAtWrittenOffset()throws Exception{
        File model=new File(folder.getRoot(),"model");List<Reply> requests=new ArrayList<>();
        AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->{
            Reply reply=requests.isEmpty()?new Reply(uri,200,Arrays.copyOf(DATA,7),DATA.length,null):
                new Reply(uri,206,Arrays.copyOfRange(DATA,7,DATA.length),DATA.length-7,"bytes 7-"+(DATA.length-1)+"/"+DATA.length);
            requests.add(reply);return reply;
        });
        assertEquals(2,requests.size());
        assertEquals("bytes=7-",requests.get(1).getRequestProperty("Range"));
        assertArrayEquals(DATA,Files.readAllBytes(model.toPath()));
        assertEquals(1,folder.getRoot().list().length);
    }
    @Test public void ignoredRangeRestartsInsteadOfAppending()throws Exception{
        File model=new File(folder.getRoot(),"model");List<Reply> requests=new ArrayList<>();
        AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->{
            Reply reply=new Reply(uri,200,requests.isEmpty()?Arrays.copyOf(DATA,7):DATA,DATA.length,null);
            requests.add(reply);return reply;
        });
        assertEquals("bytes=7-",requests.get(1).getRequestProperty("Range"));
        assertArrayEquals(DATA,Files.readAllBytes(model.toPath()));
    }
    @Test public void wrongRangeCannotOverwritePreviouslyInstalledModel()throws Exception{
        File model=new File(folder.getRoot(),"model");byte[] old={1,2,3};Files.write(model.toPath(),old);
        List<Reply> requests=new ArrayList<>();
        try{
            AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->{
                Reply reply=requests.isEmpty()?new Reply(uri,200,Arrays.copyOf(DATA,7),DATA.length,null):
                    new Reply(uri,206,Arrays.copyOfRange(DATA,7,DATA.length),DATA.length-7,"bytes 8-"+(DATA.length-1)+"/"+DATA.length);
                requests.add(reply);return reply;
            });
            fail("wrong range accepted");
        }catch(IOException expected){assertTrue(expected.getMessage().contains("Content-Range"));}
        assertArrayEquals(old,Files.readAllBytes(model.toPath()));assertEquals(1,folder.getRoot().list().length);
    }
    @Test public void permanentTruncationRetriesOnlyFourTimes()throws Exception{
        File model=new File(folder.getRoot(),"model");int[] requests={0};
        try{
            AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->{
                requests[0]++;return new Reply(uri,200,new byte[]{1},DATA.length,null);
            });fail("incomplete model published");
        }catch(IOException expected){}
        assertEquals(4,requests[0]);assertFalse(model.exists());assertEquals(0,folder.getRoot().list().length);
    }
    @Test public void corruptedBytesNeverReplaceInstalledModel()throws Exception{
        File model=new File(folder.getRoot(),"model");byte[] old={1,2,3};Files.write(model.toPath(),old);
        byte[] bad=DATA.clone();bad[0]^=1;
        try{
            AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->new Reply(uri,200,bad,DATA.length,null));
            fail("corrupt model published");
        }catch(IOException expected){assertTrue(expected.getMessage().contains("Integrity"));}
        assertArrayEquals(old,Files.readAllBytes(model.toPath()));assertEquals(1,folder.getRoot().list().length);
    }
    @Test public void finalByteDoesNotRequireAnotherNetworkRead()throws Exception{
        File model=new File(folder.getRoot(),"model");
        AnalystModelDownload.fetch(spec(DATA),model,new AtomicBoolean(),n->{},uri->new Reply(uri,200,DATA,DATA.length,null){
            @Override public InputStream getInputStream(){
                return new InputStream(){int position;
                    public int read()throws IOException{
                        if(position==DATA.length)throw new SocketTimeoutException("EOF stalled");
                        return DATA[position++]&255;
                    }
                    public int read(byte[] b,int off,int len)throws IOException{
                        if(position==DATA.length)throw new SocketTimeoutException("EOF stalled");
                        int n=Math.min(len,DATA.length-position);System.arraycopy(DATA,position,b,off,n);position+=n;return n;
                    }
                };
            }
        });
        assertArrayEquals(DATA,Files.readAllBytes(model.toPath()));
    }
}
