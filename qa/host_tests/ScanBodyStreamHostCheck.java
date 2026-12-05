package org.openarchive.telegram;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class ScanBodyStreamHostCheck {
    public static void main(String[] args)throws Exception{
        int cases=0;
        for(int offset:new int[]{0,1,8190,8191,8192,32765,32766,32767,32768,65535}){
            String expected="a".repeat(offset)+"😀\u0000Карата́евёж"+"я".repeat(40000);
            byte[] data=expected.getBytes(StandardCharsets.UTF_8);
            StringBuilder actual=new StringBuilder();
            long count=ScanBodyStream.read(data.length,(start,size)->{
                if(size>32768)throw new AssertionError("Oversized byte slice");
                return Arrays.copyOfRange(data,(int)start,(int)start+size);
            },part->{
                if(part.length()>8193||Character.isLowSurrogate(part.charAt(0))||
                    Character.isHighSurrogate(part.charAt(part.length()-1)))
                    throw new AssertionError("Split surrogate");
                actual.append(part);
            });
            if(!expected.contentEquals(actual)||count!=expected.codePointCount(0,expected.length()))
                throw new AssertionError("Body changed at offset "+offset);
            cases++;
        }
        if(ScanBodyStream.read(0,(a,b)->{throw new AssertionError("Empty body read");},null)!=0)
            throw new AssertionError("Empty count");
        cases++;
        try{
            ScanBodyStream.read(1024,(a,b)->new byte[b-1],null);
            throw new AssertionError("Accepted short read");
        }catch(EOFException expected){cases++;}
        try{
            ScanBodyStream.read(1024,(a,b)->null,null);
            throw new AssertionError("Accepted missing read");
        }catch(EOFException expected){cases++;}
        System.out.println("UTF-8 stream regressions passed: "+cases+"/13");
    }
}
