package org.openarchive.telegram;
import java.util.*;
public final class ScanPromptHostCheck {
    static int checks;
    static void check(boolean yes){checks++;if(!yes)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        String raw="[#1] Анна | Отправлено: 2026-01-01 | Встреча в 17:45\n";
        String notes="Встреча в 17:45 [#1]\n---\nБорис согласился [#2]";
        for(boolean small:new boolean[]{true,false}){
            String p=AnalystScanPrompt.build("Конспект","Что произошло?",raw,true,small,280);
            String m=AnalystScanPrompt.build("Объедини","Что произошло?",notes,false,small,280);
            check(p.contains("автор"));check(m.contains("конспект"));check(!m.contains("автор")&&!m.contains("отправки")&&!m.contains("дата"));
            check(p.contains(raw));check(m.contains(notes));check(!p.contains("[#ID]")&&!m.contains("[#ID]"));
        }
        Random r=new Random(161);
        for(int i=0;i<2000;i++){
            String q="я".repeat(1+r.nextInt(140));
            String data="а".repeat(1+r.nextInt(565));
            for(boolean rawMode:new boolean[]{true,false}){
                String p=AnalystScanPrompt.build("Объедини два конспекта по порядку. Сохрани важные факты из обоих.",q,data,rawMode,true,280);
                check(p.contains(q)&&p.contains(data));check(p.length()<=1300);check(p.endsWith("Конспект:"));
            }
        }
        System.out.println("PASS "+checks+" scan prompt checks; 2000 randomized inputs");
    }
}
