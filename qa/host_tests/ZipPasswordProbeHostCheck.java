package org.openarchive.telegram;
import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.zip.*;

public final class ZipPasswordProbeHostCheck {
    static final class Counting implements SeekableByteChannel {
        final SeekableByteChannel delegate;long bytes;
        Counting(Path p)throws IOException{delegate=Files.newByteChannel(p,StandardOpenOption.READ);}
        public int read(ByteBuffer b)throws IOException{int n=delegate.read(b);if(n>0)bytes+=n;return n;}
        public int write(ByteBuffer b){throw new UnsupportedOperationException();}
        public long position()throws IOException{return delegate.position();}
        public SeekableByteChannel position(long p)throws IOException{delegate.position(p);return this;}
        public long size()throws IOException{return delegate.size();}
        public SeekableByteChannel truncate(long n){throw new UnsupportedOperationException();}
        public boolean isOpen(){return delegate.isOpen();}
        public void close()throws IOException{delegate.close();}
    }
    static long verify(Path p,boolean expected)throws Exception{
        try(Counting c=new Counting(p)){
            if(ZipPasswordProbe.encrypted(c)!=expected)throw new AssertionError(p+" password hint mismatch");
            if(c.bytes>ZipPasswordProbe.MAX_DIRECTORY+65557L)throw new AssertionError("Exceeded read budget");
            return c.bytes;
        }
    }
    public static void main(String[] args)throws Exception{
        for(String arg:args)verify(Paths.get(arg),true);
        Path plain=Files.createTempFile("zip-probe",".zip");
        try{
            byte[] data=new byte[128*1024];new java.util.Random(208).nextBytes(data);
            try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(plain))){
                zip.putNextEntry(new ZipEntry("large.bin"));
                for(int i=0;i<128;i++)zip.write(data);
                zip.closeEntry();
                zip.putNextEntry(new ZipEntry("messages.html"));
                zip.write(new byte[]{1,2,3});zip.closeEntry();
            }
            long bytes=verify(plain,false);
            if(bytes>=plain.toFile().length()/100)throw new AssertionError("Read too much");
            System.out.println("Plain ZIP bytes="+Files.size(plain)+" metadata bytes="+bytes);
            // Deliberately change only metadata flags. This is a probe test,
            // not an encrypted fixture; genuine AES/ZipCrypto cases are above.
            try(RandomAccessFile f=new RandomAccessFile(plain.toFile(),"rw")){
                f.seek(f.length()-22+16);
                long dir=Integer.toUnsignedLong(Integer.reverseBytes(f.readInt()));
                f.seek(dir+28);
                int name=Short.toUnsignedInt(Short.reverseBytes(f.readShort()));
                int extra=Short.toUnsignedInt(Short.reverseBytes(f.readShort()));
                int comment=Short.toUnsignedInt(Short.reverseBytes(f.readShort()));
                long second=dir+46+name+extra+comment;
                f.seek(second+8);int flag=f.read();f.seek(second+8);f.write(flag|1);
                verify(plain,true);
                f.seek(second);f.write(0);
                verify(plain,false);
            }
            System.out.println("ZIP metadata probe: "+(args.length+3)+" checks passed");
        }finally{Files.deleteIfExists(plain);}
    }
}
