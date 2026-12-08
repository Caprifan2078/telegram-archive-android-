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
    private final FolderIdCache folderIds = new FolderIdCache();
    private final Map<String,Map<String,Entry>> lookupCache = new LinkedHashMap<String,Map<String,Entry>>(4,0.75f,true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,Map<String,DocumentFolder.Entry>> e) { return size()>3; }
    };
    DocumentFolder(ContentResolver r,Uri uri) {
        resolver=r; tree=uri; localRoot=null;rootId=DocumentsContract.getTreeDocumentId(uri);
    }
    DocumentFolder(ContentResolver r,java.io.File root) {
        resolver=r;tree=null;localRoot=root;rootId=root.getAbsolutePath();
    }
    List<Entry> children(String parentId) {
        if(localRoot!=null){
            java.io.File[] files=new java.io.File(parentId).listFiles();
            // A missing or unreadable source is NOT an empty folder. In particular,
            // full backups must never silently omit its media tree.
            if(files==null)throw new IllegalStateException("Не удалось прочитать исходную папку архива");
            ArrayList<Entry> out=new ArrayList<>();
            for(java.io.File f:files)
                out.add(new Entry(f.getAbsolutePath(),f.getName(),
                        f.isDirectory()?DocumentsContract.Document.MIME_TYPE_DIR:"application/octet-stream"));
            return out;
        }
        ArrayList<Entry> result=new ArrayList<>();
        Uri uri=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId);
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=resolver.query(uri,columns,null,null,null)) {
            if(c==null)throw new IllegalStateException("Не удалось прочитать исходную папку архива через Android");
            while(c.moveToNext())
                result.add(new Entry(c.getString(0),c.getString(1),c.getString(2)));
        }
        return result;
    }
    String rootId(){ return rootId; }
    String sourceToken(){return localRoot!=null?"local:"+localRoot.getAbsolutePath():tree.toString();}
    Uri uriFor(String id) { return localRoot!=null?Uri.fromFile(new java.io.File(id)):DocumentsContract.buildDocumentUriUsingTree(tree,id); }
    List<Entry> htmlParts() {
        List<Entry> parts=new ArrayList<>();
        List<Entry> entries=children(rootId);
        for(Entry e:entries)if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(e.mime)&&TelegramExportHtml.canonical(e.name))parts.add(e);
        if(!parts.isEmpty()){
            Collections.sort(parts,(a,b)->Integer.compare(partNo(a.name),partNo(b.name)));
            return parts;
        }
        int candidates=0;
        for(Entry e:entries){
            if(DocumentsContract.Document.MIME_TYPE_DIR.equals(e.mime)||!TelegramExportHtml.candidate(e.name))continue;
            if(++candidates>256)throw new IllegalStateException("Слишком много HTML с нестандартными именами.");
            try(java.io.InputStream in=resolver.openInputStream(uriFor(e.id))){
                if(TelegramExportHtml.recognized(in))parts.add(e);
            }catch(java.io.IOException failure){throw new IllegalStateException("Не удалось проверить HTML переписки",failure);}
        }
        if(parts.size()>1)throw new IllegalStateException("Найдено несколько HTML переписок с нестандартными именами. Выбери нужный HTML.");
        return parts;
    }
    static int partNo(String s) {
        String n=s.replaceAll("(?i)^messages(\\d*)\\.html$","$1");
        try{return n.isEmpty()?1:Integer.parseInt(n);}catch(Exception e){return Integer.MAX_VALUE;}
    }
    /** Resolve relative export path on demand; reject directory traversal and external URLs. */
    synchronized Uri resolve(String relative) {
        if(relative==null||relative.isEmpty())return null;
        // Remove raw URL query and fragment delimiters BEFORE percent decoding.
        // Encoded filename characters %23 and %3F are not delimiters.
        String raw=relative.replace('\\','/');
        int query=raw.indexOf('?'),fragment=raw.indexOf('#'),end=raw.length();
        if(query>=0)end=Math.min(end,query);
        if(fragment>=0)end=Math.min(end,fragment);
        String s=Uri.decode(raw.substring(0,end));
        while(s.startsWith("./"))s=s.substring(2);
        if(s.startsWith("/") || s.contains(":") || s.startsWith("//")||s.indexOf('\0')>=0)return null;
        String[] segments=s.split("/",-1);
        for(String part:segments)if(part.isEmpty()||part.equals(".")||part.equals(".."))return null;
        if(localRoot!=null){try{java.io.File file=new java.io.File(localRoot,s);String base=localRoot.getCanonicalPath()+java.io.File.separator;if(file.isFile()&&file.getCanonicalPath().startsWith(base))return Uri.fromFile(file);}catch(Exception ignored){}return null;}
        String parent=rootId; String prefix="";
        for(int i=0;i<segments.length;i++) {
            String part=segments[i];
            if(part.isEmpty() || part.equals(".") || part.equals(".."))return null;
            boolean folder=i<segments.length-1;
            if(folder) {
                prefix+=(prefix.isEmpty()?"":"/")+part;
                String cached=folderIds.get(prefix);
                if(cached!=null){parent=cached;continue;}
            }
            Entry match;
            Map<String,Entry> matches=lookupCache.get(parent);
            if(matches==null) {
                matches=new HashMap<>();
                for(Entry e:children(parent))matches.put(e.name,e);
                lookupCache.put(parent,matches);
            }
            match=matches.get(part);
            if(match==null)return null;
            if(folder) {
                if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(match.mime))return null;
                parent=match.id;folderIds.put(prefix,parent);
            } else return uriFor(match.id);
        }
        return null;
    }
}
