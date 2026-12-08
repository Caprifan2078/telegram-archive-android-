package org.openarchive.telegram;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Bound the expanded renderer tree, not just distinct precomposition IDs. */
final class TgsExpansionBudget {
    static final int MAX_PRECOMPS=512, MAX_REFERENCES=8192, MAX_DEPTH=48, MAX_LAYERS=8192;
    static final class Node {
        final int layers;
        final List<String> refs;
        Node(int layers,List<String> refs){this.layers=layers;this.refs=refs;}
    }
    private static final class Cost {
        final int layers,depth;
        Cost(int layers,int depth){this.layers=layers;this.depth=depth;}
    }
    private TgsExpansionBudget(){}
    static int validate(Map<String,Node> graph,Node root)throws IOException{
        if(graph.size()>MAX_PRECOMPS)throw new IOException("TGS: слишком много прекомпозиций");
        long declared=root.layers,references=root.refs.size();
        for(Node node:graph.values()){
            declared+=node.layers;references+=node.refs.size();
        }
        if(declared>MAX_LAYERS||references>MAX_REFERENCES)throw limit();
        Map<String,Cost> memo=new HashMap<>();
        Set<String> visiting=new HashSet<>();
        // Validate even unused assets; root is counted separately and cannot alias a user ID.
        for(String id:graph.keySet())visit(id,graph,memo,visiting,0);
        return measure(root,graph,memo,visiting,0).layers;
    }
    private static Cost visit(String id,Map<String,Node> graph,Map<String,Cost> memo,
            Set<String> visiting,int depth)throws IOException{
        if(depth>MAX_DEPTH)throw tooDeep();
        Cost cached=memo.get(id);
        if(cached!=null){
            if(depth+cached.depth>MAX_DEPTH)throw tooDeep();
            return cached;
        }
        if(!visiting.add(id))throw new IOException("TGS: циклическая ссылка между прекомпозициями");
        Cost cost=measure(graph.get(id),graph,memo,visiting,depth);
        visiting.remove(id);memo.put(id,cost);return cost;
    }
    private static Cost measure(Node node,Map<String,Node> graph,Map<String,Cost> memo,
            Set<String> visiting,int depth)throws IOException{
        int layers=node.layers,maxDepth=0;
        if(layers>MAX_LAYERS)throw limit();
        for(String ref:node.refs){
            if(!graph.containsKey(ref))continue;
            Cost child=visit(ref,graph,memo,visiting,depth+1);
            // Every occurrence creates its own renderer subtree, even when memoized.
            if(child.layers>MAX_LAYERS-layers)throw limit();
            layers+=child.layers;maxDepth=Math.max(maxDepth,1+child.depth);
        }
        if(depth+maxDepth>MAX_DEPTH)throw tooDeep();
        return new Cost(layers,maxDepth);
    }
    private static IOException limit(){return new IOException("TGS: превышен безопасный предел слоёв прекомпозиции");}
    private static IOException tooDeep(){return new IOException("TGS: превышена безопасная глубина прекомпозиций");}
}
