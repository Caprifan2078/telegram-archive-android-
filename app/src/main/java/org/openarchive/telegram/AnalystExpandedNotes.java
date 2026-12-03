package org.openarchive.telegram;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Display only: append whole cited lines from retained notes, never regenerate them. */
final class AnalystExpandedNotes {
    static final int CAP=3200;
    private static final String TITLE="\n\nДополнительные заметки модели (без объединения; требуют проверки):\n";
    private static final String OMITTED="\nОстальные заметки доступны в выводах по блокам.";
    private AnalystExpandedNotes(){}
    static String extra(String aggregate,List<String> blocks){
        Set<String> seen=new LinkedHashSet<>();
        for(String line:aggregate.split("\\r\\n|\\r|\\n"))seen.add(line.trim());
        StringBuilder out=new StringBuilder();
        boolean omitted=false;
        for(String block:blocks){
            for(String raw:block.split("\\r\\n|\\r|\\n")){
                String line=raw.trim();
                if(line.isEmpty()||AnalystPartEvidence.ids(line,false).isEmpty()||AnalystPartEvidence.invalidSyntax(line)||seen.contains(line)||!AnalystPartEvidence.hasProse(line)||AnalystPartEvidence.hasSanitizedMarker(line))continue;
                if(out.length()+line.length()+1>CAP-TITLE.length()-OMITTED.length()){omitted=true;continue;}
                seen.add(line);out.append(line).append('\n');
            }
        }
        if(out.length()==0)return omitted?OMITTED:"";
        return TITLE+out+(omitted?OMITTED:"");
    }
}
