package org.openarchive.telegram;

import java.util.*;
/** Balanced read-only evidence for comparing two distinct archives. IDs are prompt-local. */
final class DualAnalystContext {
    static final class Link {
        final long promptId, messageId;
        final String archive, side;
        Link(long p,long m,String a,String s){promptId=p;messageId=m;archive=a;side=s;}
    }
    final DeepChatContext context;
    final Map<Long,Link> links;
    private DualAnalystContext(DeepChatContext context,Map<Long,Link> links){
        this.context=context;this.links=Collections.unmodifiableMap(new LinkedHashMap<>(links));
    }
    static DualAnalystContext combine(String aKey,DeepChatContext a,String bKey,DeepChatContext b){
        if(aKey==null||bKey==null||aKey.equals(bKey))throw new IllegalArgumentException("Two distinct archives required");
        List<DeepChatContext.Source> rows=new ArrayList<>();
        Map<Long,Link> links=new LinkedHashMap<>();
        List<DeepChatContext.Source> left=select(a),right=select(b);
        for(int i=0;i<Math.max(left.size(),right.size());i++){
            if(i<left.size())append(rows,links,aKey,"А",left.get(i));
            if(i<right.size())append(rows,links,bKey,"Б",right.get(i));
        }
        String facts="Переписка А: "+DeepChatContext.clip(a.facts,380)+"; Переписка Б: "+DeepChatContext.clip(b.facts,380);
        return new DualAnalystContext(new DeepChatContext(rows,a.total+b.total,facts,
            "Отдельные выборки А и Б; максимум восемь цитат из каждой, не полный проход",Collections.emptyList(),a.hasTopicEvidence&&b.hasTopicEvidence),links);
    }
    private static List<DeepChatContext.Source> select(DeepChatContext context){
        List<DeepChatContext.Source> unique=context.compactSources();
        int size=unique.size(),count=Math.min(size,8);
        List<DeepChatContext.Source> selected=new ArrayList<>(count);
        for(int i=0;i<count;i++){
            int at=context.priority.isEmpty()&&count>1?i*(size-1)/(count-1):i;
            selected.add(unique.get(at));
        }
        return selected;
    }
    private static void append(List<DeepChatContext.Source> rows,Map<Long,Link> links,String key,String side,DeepChatContext.Source src){
        long id=rows.size()+1;
        rows.add(new DeepChatContext.Source(id,side+": "+src.author,src.date,src.body));
        links.put(id,new Link(id,src.id,key,side));
    }
    boolean citesBoth(String answer,String prompt){
        if(!AnalystPartEvidence.unknownIds(answer,prompt).isEmpty())return false;
        boolean a=false,b=false;
        for(long id:AnalystPartEvidence.ids(answer,false)){
            Link link=links.get(id);
            if(link==null||!DeepChatContext.sentSource(prompt,id))return false;
            if("А".equals(link.side))a=true;else if("Б".equals(link.side))b=true;
        }
        return a&&b;
    }
    String prompt(String question){
        return context.prompt("Не объединяй одинаковые имена. "+AnalystFollowup.compactQuestion(question,250),true);
    }
}
