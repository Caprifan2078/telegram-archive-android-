package org.openarchive.telegram;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
public final class ScanBodyMetricsHostCheck {
    public static void main(String[] args)throws Exception{
        int cases=0;
        String[] parts={"", " ", "\t\n", "\u0000", "А", "😀", "ё", "\u00a0","а\u0301"};
        Random random=new Random(207);
        for(int trial=0;trial<250;trial++){
            StringBuilder body=new StringBuilder();
            int repeats=trial<8?trial:random.nextInt(30000);
            if(trial%4==0)body.append(" ".repeat(8190+trial));
            for(int i=0;i<repeats;i++)body.append(parts[random.nextInt(parts.length)]);
            String raw=body.toString();
            byte[] bytes=raw.getBytes(StandardCharsets.UTF_8);
            ScanBodyStream.Metrics metrics=new ScanBodyStream.Metrics();
            long count=ScanBodyStream.read(bytes.length,(offset,n)->Arrays.copyOfRange(bytes,(int)offset,(int)offset+n),metrics);
            if(count!=raw.codePointCount(0,raw.length())||metrics.codePoints!=count||metrics.nonBlank!=!raw.trim().isEmpty())
                throw new AssertionError("Wrong length or trim semantics: "+trial);
            String preview=metrics.preview();
            if(preview.length()>282||!raw.startsWith(preview)||(!preview.isEmpty()&&Character.isHighSurrogate(preview.charAt(preview.length()-1))))
                throw new AssertionError("Wrong preview: "+trial);
            cases++;
        }
        System.out.println("Bounded text metrics: "+cases+"/250");
    }
}
