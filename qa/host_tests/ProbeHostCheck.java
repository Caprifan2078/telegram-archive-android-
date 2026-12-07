package org.openarchive.telegram;
import java.io.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
final class ProbeHostCheck {
    static int checks;
    static void check(boolean yes){if(!yes)throw new AssertionError("case "+checks);checks++;}
    static String expected(byte[] b){
        if(b.length>=6&&Arrays.equals(Arrays.copyOf(b,6),new byte[]{0x37,0x7a,(byte)0xbc,(byte)0xaf,0x27,0x1c}))return "7z";
        if(b.length>=4&&b[0]=='P'&&b[1]=='K'&&((b[2]==3&&b[3]==4)||(b[2]==5&&b[3]==6)||(b[2]==7&&b[3]==8)))return "zip";
        if(b.length>=7&&b[0]=='R'&&b[1]=='a'&&b[2]=='r'&&b[3]=='!'&&b[4]==0x1a&&b[5]==7&&(b[6]==0||b[6]==1))return "rar";
        return null;
    }
    static class Fragment extends ByteArrayInputStream {
        int calls, max, zeroAt, interruptAt;
        Fragment(byte[] b,int m,int z,int i){super(b);max=m;zeroAt=z;interruptAt=i;}
        public synchronized int read(byte[] b,int off,int len){
            calls++;if(calls==interruptAt)Thread.currentThread().interrupt();if(calls==zeroAt)return 0;
            return super.read(b,off,Math.min(max,len));
        }
    }
    static void parity(byte[] b,int max)throws Exception{
        String got=null;Fragment f=new Fragment(b,max,-1,-1);
        try{got=ArchiveMagicProbe.detect(f);}catch(IOException ok){}
        check(Objects.equals(expected(b),got));check(f.calls<=9);
    }
    static boolean eofCancel(boolean old,int length)throws Exception{
        AtomicBoolean cancelled=new AtomicBoolean();byte[] b=new byte[length];
        InputStream source=new ByteArrayInputStream(b){
            @Override public synchronized int read(byte[] a,int off,int n){int got=super.read(a,off,n);if(got<0)cancelled.set(true);return got;}
        };
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        Runnable cp=()->{if(cancelled.get())throw new CancellationException();};
        try{
            long got=old?OldTemporaryArchiveCopy.copy(source,out,()->2L*1024*1024*1024,cp,n->{},"space"):
                TemporaryArchiveCopy.copy(source,out,()->2L*1024*1024*1024,cp,n->{},"space");
            check(got==length&&out.size()==length);return false;
        }catch(CancellationException ok){check(out.size()==length);return true;}
    }
    public static void main(String[] args)throws Exception{
        byte[][] heads={{0x37,0x7a,(byte)0xbc,(byte)0xaf,0x27,0x1c,0,4},{'P','K',3,4,0,0,0,0},{'P','K',5,6,0,0,0,0},{'P','K',7,8,0,0,0,0},{'R','a','r','!',0x1a,7,0,0},{'R','a','r','!',0x1a,7,1,0}};
        for(byte[] h:heads)for(int len=0;len<=8;len++)for(int max=1;max<=8;max++)parity(Arrays.copyOf(h,len),max);
        Random r=new Random(12);
        for(int i=0;i<10000;i++){byte[] b=new byte[r.nextInt(16)];r.nextBytes(b);parity(b,1+r.nextInt(8));}
        for(byte[] h:heads)for(int z=1;z<=8;z++){
            Fragment f=new Fragment(h,1,z,-1);try{ArchiveMagicProbe.detect(f);throw new AssertionError("zero progress accepted");}catch(IOException ok){check(f.calls==z);}
            Fragment g=new Fragment(h,1,-1,z);try{ArchiveMagicProbe.detect(g);throw new AssertionError("interrupt ignored");}catch(InterruptedIOException ok){check(Thread.currentThread().isInterrupted()&&g.calls==z);}finally{Thread.interrupted();}
        }
        for(int len:new int[]{0,1,131072,131073,262145}){check(!eofCancel(true,len));check(eofCancel(false,len));}
        System.out.println("PASS "+checks+" checks; old EOF cancellation negative control reproduced in 5 cases");
    }
}
