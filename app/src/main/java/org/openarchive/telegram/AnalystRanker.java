package org.openarchive.telegram;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.util.regex.Pattern;

/** Bounded lexical ranking using the existing FTS4 index. No model or new database. */
final class AnalystRanker {
    static final int MAX_TERMS=7, MAX_ROWS=4096, MAX_RESULTS=6;
    private static final Set<String> STOP=new HashSet<>(Arrays.asList(
        "кто","что","как","какой","какая","какие","какого","каком","когда","где","почему",
        "сколько","кого","кому","кем","который","которая","которые","которого","такой","такая",
        "такое","был","была","были","было","есть","это","этот","эта","эти","году","год",
        "звали","имя","найди","найти","покажи","пожалуйста","скажи","расскажи","объясни",
        "сообщений","сообщения","переписке","романе","романа","роман","the","what","who","when",
        "where","which","why","how","was","were","about","does","did","and","for","with"));
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern RU=Pattern.compile("[а-яё]+");
    private static final String[] ENDINGS={"иями","ями","ами","ого","ему","ому","ыми","ими","ую","юю",
        "ая","яя","ой","ей","ий","ый","ом","ем","ым","им","ах","ях","ов","ев","ам","ям",
        "а","я","у","ю","е","и","ы","о","ь","й"};
    private AnalystRanker(){}
    static List<String> terms(String question){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(question==null)return new ArrayList<>();
        String normalized=java.text.Normalizer.normalize(question,java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        // Literary excerpts often contain combining stress marks. Removing only
        // Russian acute marks preserves the word instead of splitting it into
        // two lexical tokens; do not strip the distinct letters й or ё.
        normalized=normalized.replaceAll("(?<=[а-яё])\\u0301","");
        int end=normalized.length();
        while(end>0&&(Character.isWhitespace(normalized.charAt(end-1))||Character.isSpaceChar(normalized.charAt(end-1))))end--;
        int split=Math.max(normalized.lastIndexOf('\n',end-1),normalized.lastIndexOf('\r',end-1));
        if(split>=0){
            // Reserve room for the latest clarification and its earlier topic.
            String latest=normalized.substring(split+1,end);
            collectTerms(latest,out,4);
            collectTerms(normalized.substring(0,split),out,MAX_TERMS);
            collectTerms(latest,out,MAX_TERMS);
        }else collectTerms(normalized,out,MAX_TERMS);
        return new ArrayList<>(out);
    }
    private static void collectTerms(String text,Set<String> out,int limit){
        java.util.regex.Matcher m=WORD.matcher(text);
        while(out.size()<limit&&m.find()){
            String word=m.group();
            if(word.length()>40||(word.length()<3&&!word.matches("[0-9]+"))||STOP.contains(word))continue;
            out.add(word);
        }
    }
    static String root(String word){
        if(!RU.matcher(word).matches()||word.length()<5)return word;
        for(String suffix:ENDINGS){
            // Preserve surname endings; a declined form such as Каратаева loses only а.
            if(suffix.equals("ов")||suffix.equals("ев"))continue;
            if(word.endsWith(suffix)&&word.length()-suffix.length()>=4)
                return word.substring(0,word.length()-suffix.length());
        }
        return word;
    }
    static String query(String question){
        LinkedHashSet<String> clauses=new LinkedHashSet<>();
        for(String word:terms(question)){
            String base=root(word);
            boolean prefix=RU.matcher(word).matches()&&base.length()>=4;
            String tail=prefix?"*":"";
            clauses.add("body:"+base+tail);
            // Unicode61 distinguishes е and ё; include bounded spelling variants.
            int[] positions=new int[2];
            int count=0;
            for(int i=0;i<base.length()&&count<positions.length;i++)
                if(base.charAt(i)=='е'||base.charAt(i)=='ё')positions[count++]=i;
            // Include the combined substitution as well, but keep <=4 clauses per term.
            for(int mask=1;mask<(1<<count);mask++){
                char[] spelling=base.toCharArray();
                for(int bit=0;bit<count;bit++)if((mask&(1<<bit))!=0){
                    int i=positions[bit];
                    spelling[i]=spelling[i]=='е'?'ё':'е';
                }
                clauses.add("body:"+new String(spelling)+tail);
            }
        }
        return String.join(" OR ",clauses);
    }
    /** Decode SQLite FTS4 matchinfo(pcnalx), unsigned native-endian integers. */
    static double score(byte[] blob,int bodyColumn){
        if(blob==null||blob.length<12||blob.length%4!=0)return 0;
        ByteBuffer b=ByteBuffer.wrap(blob).order(ByteOrder.nativeOrder());
        long phrases=u(b,0),cols=u(b,1),docs=u(b,2);
        if(phrases<1||phrases>64||cols<1||cols>16||bodyColumn<0||bodyColumn>=cols||docs<1)return 0;
        long required=3+2*cols+3*phrases*cols;
        if(required!=blob.length/4)return 0;
        int c=(int)cols, column=bodyColumn;
        double avg=Math.max(1,u(b,3+column)),len=u(b,3+c+column);
        double norm=1.2*(0.25+0.75*len/avg),sum=0;
        for(int p=0;p<phrases;p++){
            int i=3+2*c+3*(p*c+column);
            long tf=u(b,i),df=u(b,i+2);
            if(tf==0||df==0||df>docs)continue;
            double idf=Math.log1p((docs-df+0.5)/(df+0.5));
            sum+=idf*tf*2.2/(tf+norm);
        }
        return sum;
    }
    /** Group spelling alternatives (е/ё) so a document matching both cannot
     * gain two independent question-term votes. Only use on our flat OR query. */
    static int[] presenceGroups(String query){
        if(query==null||query.isEmpty())return new int[0];
        String[] clauses=query.split(" OR ");
        Map<String,Integer> ids=new LinkedHashMap<>();
        int[] groups=new int[clauses.length];
        for(int i=0;i<clauses.length;i++){
            String key=clauses[i].replace('ё','е');
            Integer index=ids.get(key);
            if(index==null){index=ids.size();ids.put(key,index);}
            groups[i]=index;
        }
        return groups;
    }
    /** Distinct rare-term presence plus small BM25 tie-breaker. Long passages
     * with several relevant clues should not lose to a one-word short message.
     * Same FTS candidate budget; no additional storage or semantic inference. */
    static double presenceScore(byte[] blob,int bodyColumn,int[] groups){
        if(groups==null||groups.length<1||groups.length>64||blob==null||blob.length<12||blob.length%4!=0)return 0;
        ByteBuffer b=ByteBuffer.wrap(blob).order(ByteOrder.nativeOrder());
        long phrases=u(b,0),cols=u(b,1),docs=u(b,2);
        if(phrases!=groups.length||cols<1||cols>16||bodyColumn<0||bodyColumn>=cols||docs<1||
            3+2*cols+3*phrases*cols!=blob.length/4)return 0;
        int c=(int)cols,column=bodyColumn;
        double avg=Math.max(1,u(b,3+column)),len=u(b,3+c+column);
        double norm=1.2*(0.25+0.75*len/avg);
        double[] best=new double[groups.length];
        for(int p=0;p<groups.length;p++){
            int group=groups[p];
            if(group<0||group>=best.length)return 0;
            int i=3+2*c+3*(p*c+column);
            long tf=u(b,i),df=u(b,i+2);
            if(tf==0||df==0||df>docs)continue;
            double idf=Math.log1p((docs-df+0.5)/(df+0.5));
            double value=idf+.1*idf*tf*2.2/(tf+norm);
            best[group]=Math.max(best[group],value);
        }
        double sum=0;for(double value:best)sum+=value;
        return sum;
    }
    /** Alternate classic BM25 and length-tolerant rankings at the same cap.
     * Keep the classic first hit; avoid discarding short, precise evidence. */
    static List<Long> fuse(List<Long> classic,List<Long> presence){
        Set<Long> out=new LinkedHashSet<>();
        for(int i=0;i<Math.max(classic.size(),presence.size())&&out.size()<MAX_RESULTS;i++){
            if(i<classic.size()&&classic.get(i)!=null&&classic.get(i)>0)out.add(classic.get(i));
            if(out.size()>=MAX_RESULTS)break;
            if(i<presence.size()&&presence.get(i)!=null&&presence.get(i)>0)out.add(presence.get(i));
        }
        return new ArrayList<>(out);
    }
    private static long u(ByteBuffer b,int i){return Integer.toUnsignedLong(b.getInt(i*4));}
    static final class Hit{
        final long id;final double score;
        Hit(long id,double score){this.id=id;this.score=score;}
    }
    /** Keeps at most six IDs; deterministic ties, no unbounded result list. */
    static final class Top{
        private final PriorityQueue<Hit> heap=new PriorityQueue<>(MAX_RESULTS,
            Comparator.comparingDouble((Hit h)->h.score).thenComparing((a,b)->Long.compare(b.id,a.id)));
        void add(long id,double score){
            if(id<=0||!Double.isFinite(score)||score<=0)return;
            for(Hit existing:heap)if(existing.id==id)return;
            Hit h=new Hit(id,score);
            if(heap.size()<MAX_RESULTS){heap.add(h);return;}
            Hit worst=heap.peek();
            if(score>worst.score||score==worst.score&&id<worst.id){heap.poll();heap.add(h);}
        }
        List<Long> ids(){
            List<Hit> sorted=new ArrayList<>(heap);
            sorted.sort(Comparator.comparingDouble((Hit h)->h.score).reversed().thenComparingLong(h->h.id));
            List<Long> out=new ArrayList<>();for(Hit h:sorted)out.add(h.id);return out;
        }
    }
}
