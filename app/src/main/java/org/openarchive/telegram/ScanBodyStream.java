package org.openarchive.telegram;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Decode bounded UTF-8 byte slices without losing split code points or NULs.
 * Callers own the database; no text is written to disk. */
final class ScanBodyStream {
    static final int BYTE_SLICE=32768, CHAR_SLICE=8192;
    interface Bytes {byte[] read(long offset,int count)throws IOException;}
    interface Text {void accept(String part)throws Exception;}
    /** Same semantics as String.trim().isEmpty() and codePointCount.
     * Retain a short, surrogate-safe preview only; not the entire body. */
    static final class Metrics implements Text {
        boolean nonBlank;
        long codePoints;
        private final StringBuilder preview=new StringBuilder(282);
        @Override public void accept(String part){
            codePoints+=part.codePointCount(0,part.length());
            for(int i=0;!nonBlank&&i<part.length();i++)if(part.charAt(i)>32)nonBlank=true;
            if(preview.length()<281){
                int end=Math.min(part.length(),282-preview.length());
                if(end>0&&Character.isHighSurrogate(part.charAt(end-1)))end--;
                preview.append(part,0,end);
            }
        }
        String preview(){return preview.toString();}
    }
    private ScanBodyStream(){}
    static long read(long size,Bytes bytes,Text sink)throws Exception{
        if(size<0)throw new IllegalArgumentException("Invalid body length");
        InputStream input=new InputStream(){
            long offset;
            byte[] chunk=new byte[0];
            int pos;
            private boolean fill()throws IOException{
                if(pos<chunk.length)return true;
                if(offset>=size)return false;
                int count=(int)Math.min(BYTE_SLICE,size-offset);
                chunk=bytes.read(offset,count);
                if(chunk==null||chunk.length!=count)throw new EOFException("Archive body changed or incomplete");
                offset+=count;pos=0;return true;
            }
            @Override public int read()throws IOException{return fill()?chunk[pos++]&255:-1;}
            @Override public int read(byte[] b,int off,int len)throws IOException{
                if(len==0)return 0;
                if(!fill())return -1;
                int n=Math.min(len,chunk.length-pos);
                System.arraycopy(chunk,pos,b,off,n);pos+=n;return n;
            }
        };
        long chars=0;
        try(Reader reader=new InputStreamReader(input,StandardCharsets.UTF_8)){
            char[] buffer=new char[CHAR_SLICE+1];
            int n;
            while((n=reader.read(buffer,0,CHAR_SLICE))!=-1){
                if(n==0)continue;
                if(Character.isHighSurrogate(buffer[n-1])){
                    int next=reader.read();
                    if(next<0||!Character.isLowSurrogate((char)next))throw new IOException("Incomplete Unicode pair");
                    buffer[n++]=(char)next;
                }
                String part=new String(buffer,0,n);
                chars+=part.codePointCount(0,part.length());
                if(sink!=null)sink.accept(part);
            }
        }
        return chars;
    }
}
