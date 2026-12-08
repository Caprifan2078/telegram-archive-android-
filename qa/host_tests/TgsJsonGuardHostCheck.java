package org.openarchive.telegram;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
public final class TgsJsonGuardHostCheck {
    private static int checks;
    private static byte[] gzip(String s)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(GZIPOutputStream out=new GZIPOutputStream(b)){out.write(s.getBytes(StandardCharsets.UTF_8));}return b.toByteArray();
    }
    private static void good(String json)throws Exception{
        if(!json.equals(TgsPayload.decode(new ByteArrayInputStream(gzip(json)))))throw new AssertionError("changed JSON");checks++;
    }
    private static void bad(String json)throws Exception{
        try{TgsPayload.decode(new ByteArrayInputStream(gzip(json)));throw new AssertionError("Accepted unsafe JSON, length="+json.length());}
        catch(IOException expected){checks++;}
    }
    public static void main(String[] args)throws Exception{
        bad("{\"a\":"+"[".repeat(10000)+"0"+"]".repeat(10000)+"}");
        for(int depth=1;depth<=64;depth++)good("{\"a\":"+"[".repeat(depth-1)+"0"+"]".repeat(depth-1)+"}");
        for(int depth=65;depth<=1024;depth++)bad("{\"a\":"+"[".repeat(depth-1)+"0"+"]".repeat(depth-1)+"}");
        good("{\"label\":\""+"[{]}".repeat(10000)+"\\\"\\\\\\u0041 Привет 😀\",\"n\":-12.5E+2,\"t\":true,\"f\":false,\"v\":null}");
        for(String invalid:new String[]{"[]","null","{}{}","{a:1}","{'a':1}","{/* comment */\"a\":1}","{\"a\":01}","{\"a\":-}","{\"a\":1e+}","{\"a\":1.}","{\"a\":NaN}","{\"a\":true,}","{\"a\":[1,]}","{\"a\":[}","{\"a\":\"\\u00z1\"}","{\"a\":\"\\q\"}","{\"a\":\"unterminated}","{\"a\":\"\n\"}"})bad(invalid);
        Random r=new Random(332);
        for(int i=0;i<1000;i++){
            String json="{\"n\":"+r.nextInt()+",\"a\":[true,false,null,\""+"{[\\\"\\\\]}".repeat(r.nextInt(20))+"\"]}";
            good(json);
            bad(json.substring(0,json.length()-1));
        }
        String exact="{\"a\":\""+"x".repeat(TgsPayload.MAX_JSON-8)+"\"}";
        if(exact.length()!=TgsPayload.MAX_JSON)throw new AssertionError("fixture size "+exact.length());
        good(exact);bad(exact.replace("\"}","x\"}"));
        System.out.println("PASS "+checks+" TGS JSON checks");
    }
}
