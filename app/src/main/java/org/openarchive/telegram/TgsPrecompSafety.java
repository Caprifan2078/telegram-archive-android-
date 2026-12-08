package org.openarchive.telegram;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Validate the renderer expansion budget before passing untrusted TGS to Lottie. */
final class TgsPrecompSafety {
    private TgsPrecompSafety() {}

    static void requireAcyclic(JSONObject root) throws IOException {
        if(root==null)throw new IOException("TGS: отсутствует JSON-анимация");
        TgsExpansionBudget.Node rootNode=readLayers(root.optJSONArray("layers"));
        JSONArray assets=root.optJSONArray("assets");
        Map<String,TgsExpansionBudget.Node> graph=new HashMap<>();
        long declared=rootNode.layers;
        if(assets!=null)for(int i=0;i<assets.length();i++){
            JSONObject asset=assets.optJSONObject(i);
            if(asset==null)continue;
            JSONArray layers=asset.optJSONArray("layers");
            if(layers==null)continue;
            String id=asset.optString("id", "");
            if(id.isEmpty()||graph.containsKey(id))
                throw new IOException("TGS: отсутствует или повторяется ID прекомпозиции");
            if(graph.size()>=TgsExpansionBudget.MAX_PRECOMPS)
                throw new IOException("TGS: слишком много прекомпозиций");
            declared+=layers.length();
            if(declared>TgsExpansionBudget.MAX_LAYERS)
                throw new IOException("TGS: слишком много объявленных слоёв");
            graph.put(id,readLayers(layers));
        }
        TgsExpansionBudget.validate(graph,rootNode);
    }
    private static TgsExpansionBudget.Node readLayers(JSONArray layers)throws IOException{
        int count=layers==null?0:layers.length();
        if(count>TgsExpansionBudget.MAX_LAYERS)throw new IOException("TGS: слишком много объявленных слоёв");
        List<String> refs=new ArrayList<>();
        for(int i=0;i<count;i++){
            JSONObject layer=layers.optJSONObject(i);
            if(layer!=null&&layer.optInt("ty",-1)==0){
                String ref=layer.optString("refId", "");
                if(ref.isEmpty())throw new IOException("TGS: пустая ссылка прекомпозиции");
                refs.add(ref);
            }
        }
        return new TgsExpansionBudget.Node(count,refs);
    }
}
