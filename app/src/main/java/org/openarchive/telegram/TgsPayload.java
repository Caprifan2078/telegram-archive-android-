package org.openarchive.telegram;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.zip.GZIPInputStream;

/** Telegram .tgs = GZIP-compressed Lottie JSON. Fully offline; enforce input and inflation limits. */
final class TgsPayload {
    static final int MAX_COMPRESSED=256*1024;
    static final int MAX_JSON=2*1024*1024;
    private TgsPayload(){}
    private static void checkInterrupted() throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Чтение TGS прервано");
    }
    static String decode(InputStream input) throws IOException {
        if(input==null)throw new IOException("TGS не найден");
        FilterInputStream bounded=new FilterInputStream(input){
            long readBytes=0;
            @Override public int read() throws IOException {
                checkInterrupted();
                int b=super.read();checkInterrupted();if(b>=0 && ++readBytes>MAX_COMPRESSED)throw new IOException("TGS слишком велик");return b;
            }
            @Override public int read(byte[] data,int offset,int size)throws IOException {
                if(size==0)return 0;
                checkInterrupted();
                int n=in.read(data,offset,size);
                checkInterrupted();
                if(n==0||n>size||n< -1)throw new IOException("Нет прогресса чтения TGS");
                if(n>0 && (readBytes+=n)>MAX_COMPRESSED)throw new IOException("TGS слишком велик");
                return n;
            }
        };
        try(GZIPInputStream gzip=new GZIPInputStream(bounded);
            ByteArrayOutputStream result=new ByteArrayOutputStream(64*1024)){
            byte[] block=new byte[8192];int n;
            while(true){
                checkInterrupted();
                n=gzip.read(block);
                checkInterrupted();
                if(n==-1)break;
                if(n==0)throw new IOException("Нет прогресса распаковки TGS");
                if(result.size()+n>MAX_JSON)throw new IOException("TGS распаковывается слишком сильно");
                result.write(block,0,n);
            }
            checkInterrupted();
            // ByteArrayOutputStream.toString(Charset) is absent on older Android.
            String json=new String(result.toByteArray(),StandardCharsets.UTF_8);
            new JsonGuard(json).validate();
            return json;
        }
    }
    // Reject excessive nesting and non-standard JSON before Android JSONObject or
    // Lottie can recursively parse attacker-controlled shapes. No AST allocation.
    static final int MAX_JSON_DEPTH=64;
    static final int MAX_OBJECT_KEYS=4096;
    private static final class JsonGuard {
        private final String s;
        private int p;
        JsonGuard(String s){this.s=s;}
        private IOException invalid(){return new IOException("Некорректный JSON TGS");}
        private char peek(){return p<s.length()?s.charAt(p):'\0';}
        private char next()throws IOException{
            if(p>=s.length())throw invalid();
            if((p&4095)==0)checkInterrupted();
            return s.charAt(p++);
        }
        private boolean take(char c)throws IOException{if(p<s.length()&&peek()==c){next();return true;}return false;}
        private void expect(char c)throws IOException{if(!take(c))throw invalid();}
        private void space()throws IOException{while(p<s.length()&&(peek()==' '||peek()=='\t'||peek()=='\r'||peek()=='\n'))next();}
        void validate()throws IOException{
            checkInterrupted();space();
            if(peek()!='{')throw invalid();
            value(0);space();if(p!=s.length())throw invalid();checkInterrupted();
        }
        private void value(int depth)throws IOException{
            space();char c=peek();
            if(c=='{'||c=='['){
                if(depth>=MAX_JSON_DEPTH)throw new IOException("Слишком глубокий JSON TGS");
                boolean object=c=='{';char close=object?'}':']';next();space();
                if(take(close))return;
                HashSet<String> keys=object?new HashSet<>():null;
                do{
                    space();if(object){
                        String key=string(true);
                        if(keys.size()>=MAX_OBJECT_KEYS)throw new IOException("Слишком много полей объекта TGS");
                        if(!keys.add(key))throw new IOException("Повторяющийся ключ JSON TGS");
                        space();expect(':');
                    }
                    value(depth+1);space();
                    if(take(close))return;
                    expect(',');
                }while(true);
            }
            if(c=='"'){string(false);return;}
            if(c=='t'){literal("true");return;}
            if(c=='f'){literal("false");return;}
            if(c=='n'){literal("null");return;}
            number();
        }
        private void literal(String word)throws IOException{for(int i=0;i<word.length();i++)expect(word.charAt(i));}
        // Decode keys, including escapes, so "layers" and "\u006cayers" are equal.
        // Ordinary string values still need no temporary buffer.
        private String string(boolean key)throws IOException{
            StringBuilder decoded=key?new StringBuilder():null;
            expect('"');
            while(true){
                char c=next();if(c=='"')return key?decoded.toString():null;if(c<32)throw invalid();
                if(c=='\\'){
                    c=next();
                    switch(c){
                        case '"':case '\\':case '/':break;
                        case 'b':c='\b';break;
                        case 'f':c='\f';break;
                        case 'n':c='\n';break;
                        case 'r':c='\r';break;
                        case 't':c='\t';break;
                        case 'u':
                            int value=0;
                            for(int i=0;i<4;i++){
                                char h=next();int digit;
                                if(h>='0'&&h<='9')digit=h-'0';
                                else if(h>='a'&&h<='f')digit=h-'a'+10;
                                else if(h>='A'&&h<='F')digit=h-'A'+10;
                                else throw invalid();
                                value=value*16+digit;
                            }
                            c=(char)value;break;
                        default:throw invalid();
                    }
                }
                if(key)decoded.append(c);
            }
        }
        private static boolean digit(char c){return c>='0'&&c<='9';}
        private void digits()throws IOException{if(!digit(peek()))throw invalid();while(digit(peek()))next();}
        private void number()throws IOException{
            take('-');
            if(!take('0'))digits();
            if(take('.'))digits();
            if(take('e')||take('E')){if(!take('+'))take('-');digits();}
        }
    }
}
