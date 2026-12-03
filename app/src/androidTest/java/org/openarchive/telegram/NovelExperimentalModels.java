package org.openarchive.telegram;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Instrumentation-only experiments. No production picker entries, no user data or tokens.
 * The published SHA is fixed here; metadata may supply only size and immutable revision. */
final class NovelExperimentalModels {
    private static final int MAX_METADATA=262144;
    private NovelExperimentalModels(){}
    static AnalystModelCatalog.Model resolve(String key)throws Exception{
        switch(key){
            case "lfm350q4probe": return pinned(key,"LFM2.5-350M","LFM2.5-350M_int4.litertlm","272b0a1ca55f8b39fe636927deffe4049feb93b5eda7c05a5dbbb3141d6d53f8",240000000L,260000000L);
            case "lfm700q4probe": return pinned(key,"LFM2-700M","LFM2-700M_int4.litertlm","4ecfc71299a304e97e8f0ef5134085ecc4b5d414755b8c1709f6b552d20250b9",470000000L,490000000L);
            default:return null;
        }
    }
    private static AnalystModelCatalog.Model pinned(String key,String repo,String filename,String digest,long low,long high)throws Exception{
        String identity="litert-community/"+repo;
        URI uri=URI.create("https://huggingface.co/api/models/"+identity+"?blobs=true");
        if(!AnalystModelDownload.allowed(uri))throw new IOException("Unexpected metadata host");
        HttpURLConnection conn=(HttpURLConnection)uri.toURL().openConnection();
        JSONObject meta;
        try{
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(20000);conn.setReadTimeout(30000);
            conn.setRequestProperty("Accept","application/json");
            if(conn.getResponseCode()!=200)throw new IOException("Model metadata HTTP "+conn.getResponseCode());
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){
                    if(n==0||out.size()+n>MAX_METADATA)throw new IOException("Metadata size limit");
                    out.write(buf,0,n);
                }
                meta=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        }finally{conn.disconnect();}
        String revision=meta.getString("sha");
        if(!identity.equals(meta.getString("id"))||!revision.matches("[0-9a-f]{40}"))throw new IOException("Unexpected repository identity");
        JSONArray siblings=meta.getJSONArray("siblings");
        long size=-1;
        for(int i=0;i<siblings.length();i++){
            JSONObject row=siblings.getJSONObject(i);
            if(!filename.equals(row.getString("rfilename")))continue;
            if(size!=-1)throw new IOException("Duplicate model filename");
            JSONObject lfs=row.getJSONObject("lfs");
            size=lfs.getLong("size");
            if(!digest.equals(lfs.getString("sha256"))||row.getLong("size")!=size||size<low||size>high)
                throw new IOException("Experimental artifact differs from pinned digest or size range");
        }
        if(size<low||size>high)throw new IOException("Pinned file absent");
        android.util.Log.i("NovelSummaryQA","experimental_model="+key+" revision="+revision+" bytes="+size+" sha256="+digest);
        return new AnalystModelCatalog.Model(key,repo,"QA only; experimental","https://huggingface.co/"+identity+"/resolve/"+revision+"/"+filename,size,digest);
    }
}
