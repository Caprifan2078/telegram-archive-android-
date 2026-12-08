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
        int[] ids=new int[count],parents=new int[count];
        for(int i=0;i<count;i++){
            JSONObject layer=layers.optJSONObject(i);
            if(layer==null)throw new IOException("Некорректный слой TGS");
            ids[i]=layerInt(layer,"ind",0);parents[i]=layerInt(layer,"parent",-1);
            if(layer.optInt("ty",-1)==0){
                String ref=layer.optString("refId", "");
                if(ref.isEmpty())throw new IOException("TGS: пустая ссылка прекомпозиции");
                refs.add(ref);
            }
        }
        TgsParentBudget.validate(ids,parents);
        return new TgsExpansionBudget.Node(count,refs);
    }

    // Lottie reads these fields with nextInt. Do not silently truncate or wrap
    // invalid numbers through JSONObject.optInt before graph validation.
    private static int layerInt(JSONObject layer,String name,int fallback)throws IOException{
        if(!layer.has(name))return fallback;
        Object raw=layer.opt(name);
        if(raw instanceof Number||raw instanceof String){
            try{
                double d=Double.parseDouble(raw.toString());int value=(int)d;
                if(d==value)return value;
            }catch(NumberFormatException ignored){}
        }
        throw new IOException("Некорректный ID слоя TGS: "+name);
    }
}
