package org.openarchive.telegram;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only document tree helper: doesn't enumerate or copy large media folders during import. */
class DocumentFolder {
    static class Entry { String id,name,mime; Entry(String i,String n,String m){id=i;name=n;mime=m;} }
    private final ContentResolver resolver;
    private final Uri tree;
    private final java.io.File localRoot;
    private final String rootId;
    private final Map<String,String> folderIds = new LinkedHashMap<String,String>(32,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,String> e) { return size()>256; }
    };
    private final Map<String,Map<String,Entry>> lookupCache = new LinkedHashMap<String,Map<String,Entry>>(4,0.75f,true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,Map<String,DocumentFolder.Entry>> e) { return size()>3; }
    };
    static final int MAX_DIRECTORY_ENTRIES=8192;
    private final Map<String,Entry> recentEntries=new LinkedHashMap<String,Entry>(64,0.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,DocumentFolder.Entry> e){return size()>4096;}
    };
    private Entry scanFor(String parent,String name,Map<String,Entry> bounded){
        Uri uri=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        Entry result=null;
        try(Cursor c=resolver.query(uri,columns,null,null,null)){
            if(c!=null)while(c.moveToNext()){
                String display=c.getString(1);
                boolean wanted=name.equals(display);
                if(wanted||bounded!=null&&bounded.size()<MAX_DIRECTORY_ENTRIES){
                    Entry e=new Entry(c.getString(0),display,c.getString(2));
                    if(wanted)result=e;
                    if(bounded!=null&&bounded.size()<MAX_DIRECTORY_ENTRIES)bounded.put(display,e);
                }
                if(result!=null&&(bounded==null||bounded.size()>=MAX_DIRECTORY_ENTRIES))break;
            }
        }
        return result;
    }
    DocumentFolder(ContentResolver r,Uri uri) {
        resolver=r; tree=uri; localRoot=null;rootId=DocumentsContract.getTreeDocumentId(uri);
        folderIds.put("",rootId);
    }
    DocumentFolder(ContentResolver r,java.io.File root) {
        resolver=r;tree=null;localRoot=root;rootId=root.getAbsolutePath();folderIds.put("",rootId);
    }
    List<Entry> children(String parentId) {
        if(localRoot!=null){ArrayList<Entry> out=new ArrayList<>();java.io.File[] files=new java.io.File(parentId).listFiles();if(files!=null)for(java.io.File f:files)out.add(new Entry(f.getAbsolutePath(),f.getName(),f.isDirectory()?DocumentsContract.Document.MIME_TYPE_DIR:"application/octet-stream"));return out;}
        ArrayList<Entry> result=new ArrayList<>();
        Uri uri=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId);
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=resolver.query(uri,columns,null,null,null)) {
            if(c!=null)while(c.moveToNext())result.add(new Entry(c.getString(0),c.getString(1),c.getString(2)));
        }
        return result;
    }
    String rootId(){ return rootId; }
    Uri uriFor(String id) { return localRoot!=null?Uri.fromFile(new java.io.File(id)):DocumentsContract.buildDocumentUriUsingTree(tree,id); }
    List<Entry> htmlParts() {
        List<Entry> parts=new ArrayList<>();
        for(Entry e:children(rootId))if(e.name.matches("(?i)^messages\\d*\\.html$"))parts.add(e);
        Collections.sort(parts,(a,b)->Integer.compare(partNo(a.name),partNo(b.name)));
        return parts;
    }
    static int partNo(String s) {
        String n=s.replaceAll("(?i)^messages(\\d*)\\.html$","$1");
        try{return n.isEmpty()?1:Integer.parseInt(n);}catch(Exception e){return Integer.MAX_VALUE;}
    }
    /** Resolve relative export path on demand; reject directory traversal and external URLs. */
    Uri resolve(String relative) {
        if(relative==null||relative.isEmpty()||relative.length()>8192)return null;
        // Split URL decorations before decoding: %23 and %3F can belong to filenames.
        String s;
        try{s=Uri.decode(relative.split("[?#]",2)[0]).replace('\\','/');}
        catch(IllegalArgumentException e){return null;}
        while(s.startsWith("./"))s=s.substring(2);
        if(s.isEmpty()||s.startsWith("/")||s.contains(":")||s.indexOf(0)>=0)return null;
        String[] segments=s.split("/",-1);
        if(segments.length>65)return null;
        for(String part:segments)if(part.isEmpty()||part.equals(".")||part.equals(".."))return null;
        if(localRoot!=null){try{java.io.File file=new java.io.File(localRoot,s);String base=localRoot.getCanonicalPath()+java.io.File.separator;if(file.isFile()&&file.getCanonicalPath().startsWith(base))return Uri.fromFile(file);}catch(Exception ignored){}return null;}
        String parent=rootId; String prefix="";
        for(int i=0;i<segments.length;i++) {
            String part=segments[i];
            boolean folder=i<segments.length-1;
            if(folder) {
                prefix+=(prefix.isEmpty()?"":"/")+part;
                String cached;
                synchronized(folderIds){cached=folderIds.get(prefix);}
                if(cached!=null){parent=cached;continue;}
            }
            Entry match;
            synchronized(recentEntries){match=recentEntries.get(parent+"\u0000"+part);}
            if(match==null){
            // Never hold the cache lock while waiting for a provider cursor.
            Map<String,Entry> matches;
            synchronized(lookupCache){matches=lookupCache.get(parent);}
            if(matches==null) {
                // For huge directories keep only a bounded index. Stream the cursor
                // directly rather than retaining both an ArrayList and a HashMap.
                Map<String,Entry> loaded=new HashMap<>();
                match=scanFor(parent,part,loaded);
                synchronized(lookupCache){
                    matches=lookupCache.get(parent);
                    if(matches==null){matches=loaded;lookupCache.put(parent,loaded);}
                }
            }else{
                synchronized(lookupCache){match=matches.get(part);}
                if(match==null&&matches.size()>=MAX_DIRECTORY_ENTRIES){
                    match=scanFor(parent,part,null);
                }
            }
            if(match!=null){
                synchronized(recentEntries){recentEntries.put(parent+"\u0000"+part,match);}
            }
            }
            if(match==null)return null;
            if(folder) {
                if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(match.mime))return null;
                parent=match.id;synchronized(folderIds){folderIds.put(prefix,parent);}
            } else return DocumentsContract.Document.MIME_TYPE_DIR.equals(match.mime)?null:uriFor(match.id);
        }
        return null;
    }
}
