package org.openarchive.telegram;
import java.io.IOException;
import java.util.*;

/** Independent direct-tree oracle for small DAGs plus bounded pathological cases. */
public final class TgsExpansionHostCheck {
    private static int checked;
    private static TgsExpansionBudget.Node node(int n,String...refs){return new TgsExpansionBudget.Node(n,Arrays.asList(refs));}
    private static void eq(int actual,int expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);checked++;}
    private static void reject(Map<String,TgsExpansionBudget.Node> graph,TgsExpansionBudget.Node root)throws Exception{
        try{TgsExpansionBudget.validate(graph,root);throw new AssertionError("unsafe graph accepted");}catch(IOException expected){checked++;}
    }
    private static int expand(Map<String,TgsExpansionBudget.Node> graph,TgsExpansionBudget.Node node){
        int n=node.layers;
        for(String ref:node.refs)if(graph.containsKey(ref))n+=expand(graph,graph.get(ref));
        return n;
    }
    public static void main(String[] args)throws Exception{
        Random rng=new Random(331);
        for(int i=0;i<10000;i++){
            Map<String,TgsExpansionBudget.Node> graph=new LinkedHashMap<>();
            for(int j=0;j<8;j++){
                List<String> refs=new ArrayList<>();
                for(int k=0;k<rng.nextInt(4);k++)if(j>0)refs.add("n"+rng.nextInt(j));
                graph.put("n"+j,new TgsExpansionBudget.Node(refs.size()+rng.nextInt(4),refs));
            }
            TgsExpansionBudget.Node root=node(3,"n7","n5","n7");
            eq(TgsExpansionBudget.validate(graph,root),expand(graph,root));
        }
        Map<String,TgsExpansionBudget.Node> graph=new LinkedHashMap<>();
        graph.put("leaf",node(4095));
        eq(TgsExpansionBudget.validate(graph,node(2,"leaf","leaf")),8192);
        reject(graph,node(3,"leaf","leaf"));
        eq(TgsExpansionBudget.validate(Collections.emptyMap(),node(8192)),8192);
        reject(Collections.emptyMap(),node(8193));
        graph.clear();graph.put("n0",node(1));
        for(int j=1;j<=16;j++)graph.put("n"+j,node(2,"n"+(j-1),"n"+(j-1)));
        reject(graph,node(1,"n16"));
        graph.clear();graph.put("n0",node(1));
        for(int j=1;j<48;j++)graph.put("n"+j,node(1,"n"+(j-1)));
        eq(TgsExpansionBudget.validate(graph,node(1,"n47")),49);
        graph.put("n48",node(1,"n47"));reject(graph,node(1,"n48"));
        List<Map.Entry<String,TgsExpansionBudget.Node>> reversed=new ArrayList<>(graph.entrySet());Collections.reverse(reversed);
        Map<String,TgsExpansionBudget.Node> reverse=new LinkedHashMap<>();for(Map.Entry<String,TgsExpansionBudget.Node> e:reversed)reverse.put(e.getKey(),e.getValue());
        reject(reverse,node(1,"n48"));
        graph.clear();graph.put("a",node(1,"b"));graph.put("b",node(1,"a"));reject(graph,node(1,"a"));
        graph.clear();graph.put("unused",node(1,"unused"));reject(graph,node(1));
        eq(TgsExpansionBudget.validate(Collections.emptyMap(),node(1,"missing")),1);
        System.out.println("PASS "+checked+" checks (10000 direct-expansion comparisons plus limits, depth, cycles)");
    }
}
