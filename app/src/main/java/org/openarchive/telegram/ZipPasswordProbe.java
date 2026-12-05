package org.openarchive.telegram;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SeekableByteChannel;

/** Bounded, read-only ZIP password hint. Never authorizes extraction:
 * unsupported, ZIP64, split or inconsistent directories return unknown.
 * Actual decoders still validate passwords, paths, sizes and integrity. */
final class ZipPasswordProbe {
    static final int MAX_DIRECTORY=4*1024*1024;
    private static final int END=0x06054b50,ENTRY=0x02014b50;
    private ZipPasswordProbe(){}
    static boolean encrypted(SeekableByteChannel channel)throws IOException{
        long size=channel.size();
        if(size<22)return false;
        int tailSize=(int)Math.min(size,65557);
        ByteBuffer tail=read(channel,size-tailSize,tailSize);
        for(int p=tailSize-22;p>=0;p--){
            if(tail.getInt(p)!=END||p+22+u16(tail,p+20)!=tailSize)continue;
            int count=u16(tail,p+10);
            long bytes=u32(tail,p+12),offset=u32(tail,p+16);
            long end=size-tailSize+p;
            if(u16(tail,p+4)!=0||u16(tail,p+6)!=0||u16(tail,p+8)!=count||
                count==65535||bytes>MAX_DIRECTORY||offset> end||bytes!=end-offset||bytes<count*46L)return false;
            ByteBuffer dir=read(channel,offset,(int)bytes);
            int i=0;boolean encrypted=false;
            for(int n=0;n<count;n++){
                if(i>dir.limit()-46||dir.getInt(i)!=ENTRY)return false;
                int flags=u16(dir,i+8),name=u16(dir,i+28),extra=u16(dir,i+30),comment=u16(dir,i+32);
                if(u16(dir,i+34)!=0||name==0)return false;
                long next=(long)i+46+name+extra+comment;
                if(next>dir.limit())return false;
                encrypted|=(flags&1)!=0;
                i=(int)next;
            }
            return i==dir.limit()&&encrypted;
        }
        return false;
    }
    private static int u16(ByteBuffer b,int p){return b.getShort(p)&65535;}
    private static long u32(ByteBuffer b,int p){return b.getInt(p)&0xffffffffL;}
    private static ByteBuffer read(SeekableByteChannel channel,long offset,int count)throws IOException{
        ByteBuffer data=ByteBuffer.allocate(count).order(ByteOrder.LITTLE_ENDIAN);
        channel.position(offset);
        while(data.hasRemaining()){
            int n=channel.read(data);
            if(n<=0)throw new IOException("Incomplete ZIP directory");
        }
        data.flip();return data;
    }
}
