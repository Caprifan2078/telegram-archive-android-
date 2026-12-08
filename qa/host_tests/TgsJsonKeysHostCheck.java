package org.openarchive.telegram;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;
public final class TgsJsonKeysHostCheck {
    private static int checks;
    private static byte[] gzip(String s)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(GZIPOutputStream out=new GZIPOutputStream(b)){out.write(s.getBytes(StandardCharsets.UTF_8));}return b.toByteArray();
    }
    private static void good(String json)throws Exception{
        if(!json.equals(TgsPayload.decode(new ByteArrayInputStream(gzip(json)))))throw new AssertionError("changed JSON");checks++;
    }
    private static void bad(String json)throws Exception{
        try{TgsPayload.decode(new ByteArrayInputStream(gzip(json)));throw new AssertionError("Accepted duplicate/oversized object");}
        catch(IOException expected){checks++;}
    }
    private static String object(int n){
        StringBuilder s=new StringBuilder("{");
        for(int i=0;i<n;i++){if(i>0)s.append(',');s.append('"').append(i).append("\":0");}
        return s.append('}').toString();
    }
    private static String escaped(String s){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<s.length();i++)b.append(String.format(Locale.ROOT,"\\u%04x",(int)s.charAt(i)));
        return b.toString();
    }
    public static void main(String[] args)throws Exception{
        bad("{\"layers\":[],\"layers\":[]}");
        bad("{\"layers\":[],\"\\u006cayers\":[]}");
        bad("{\"assets\":[{\"layers\":[],\"layers\":[]}]}");
        bad("{\"😀\":0,\"\\ud83d\\ude00\":1}");
        bad("{\"a/b\":0,\"a\\/b\":1}");
        bad("{\"a\\t\":0,\"a\\u0009\":1}");
        good("{\"a\":0,\"b\":{\"a\":1},\"c\":[{\"a\":2},{\"a\":3}]}");
        good("{\"a\":0,\"A\":1,\"text\":\"{\\\"a\\\":1,\\\"a\\\":2}\"}");
        good(object(4096));bad(object(4097));
        Random r=new Random(335);
        for(int i=0;i<1000;i++){
            String k="field_"+Integer.toUnsignedString(r.nextInt(),36)+"_ёж😀";
            bad("{\""+k+"\":0,\""+escaped(k)+"\":1}");
            good("{\""+k+"\":0,\"nested\":{\""+escaped(k)+"\":1}}");
        }
        System.out.println("PASS "+checks+" decoded JSON key checks");
    }
}
