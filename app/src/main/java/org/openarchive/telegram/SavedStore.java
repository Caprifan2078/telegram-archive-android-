package org.openarchive.telegram;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/** Personal notes and attachments independent of any imported conversation. */
final class SavedStore extends SQLiteOpenHelper {
    static final class Note {
        long id,created;
        String body,fileName,fileId,mime,originArchive;
        long originMessageId;
    }
    SavedStore(Context ctx){super(ctx,"global_saved_notes.db",null,2);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE saved_notes (id INTEGER PRIMARY KEY AUTOINCREMENT,created INTEGER NOT NULL,body TEXT NOT NULL,file_name TEXT,file_id TEXT,mime TEXT,origin_archive TEXT,origin_message INTEGER)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to){
        if(from<2){
            db.execSQL("ALTER TABLE saved_notes ADD COLUMN origin_archive TEXT");
            db.execSQL("ALTER TABLE saved_notes ADD COLUMN origin_message INTEGER");
        }
    }
    long add(String body,String fileName,String fileId,String mime){
        ContentValues v=new ContentValues();
        v.put("created",System.currentTimeMillis());v.put("body",body==null?"":body);
        v.put("file_name",fileName);v.put("file_id",fileId);v.put("mime",mime);
        return getWritableDatabase().insertOrThrow("saved_notes",null,v);
    }
    long addQuote(String formatted,String archiveKey,long messageId){
        if(archiveKey==null||archiveKey.isEmpty()||messageId<=0)
            throw new IllegalArgumentException("Нет исходного сообщения");
        ContentValues v=new ContentValues();
        v.put("created",System.currentTimeMillis());v.put("body",formatted);
        v.put("origin_archive",archiveKey);v.put("origin_message",messageId);
        return getWritableDatabase().insertOrThrow("saved_notes",null,v);
    }
    /** Exact generated notes are idempotent, including across reopened screens.
     * A write transaction serializes concurrent saves from :speech and :analyst.
     * Distinct corrections, source messages and attachments remain distinct.
     */
    long addGeneratedNoteOnce(String body,String archiveKey,long messageId){
        if(body==null||body.trim().isEmpty()||archiveKey==null||archiveKey.isEmpty()||messageId<=0)
            throw new IllegalArgumentException("Invalid generated note");
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            long existing=-1;
            try(Cursor c=db.rawQuery("SELECT id FROM saved_notes WHERE origin_archive=? AND origin_message=? AND body=? AND file_id IS NULL ORDER BY id LIMIT 1",
                new String[]{archiveKey,Long.toString(messageId),body})){
                if(c.moveToFirst())existing=c.getLong(0);
            }
            long id=existing>0?existing:addQuote(body,archiveKey,messageId);
            db.setTransactionSuccessful();
            return id;
        }finally{db.endTransaction();}
    }
    /** Restore portable notes without discarding quote anchors, creation time or attachment MIME. */
    long addRestored(long created,String body,String fileName,String fileId,String mime,
                     String originArchive,long originMessageId){
        ContentValues v=new ContentValues();
        v.put("created",created>0?created:System.currentTimeMillis());
        v.put("body",body==null?"":body);v.put("file_name",fileName);
        v.put("file_id",fileId);v.put("mime",mime);
        v.put("origin_archive",originArchive);
        if(originMessageId>0)v.put("origin_message",originMessageId);
        return getWritableDatabase().insertOrThrow("saved_notes",null,v);
    }
    List<Note> recent(int limit){return page(0,limit);}
    int count(){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM saved_notes",null)){
            return c.moveToFirst()?c.getInt(0):0;
        }
    }
    /** Deterministic bounded pages; equal timestamps are ordered by unique row ID. */
    List<Note> page(int offset,int limit){
        if(offset<0)throw new IllegalArgumentException("Invalid note offset");
        ArrayList<Note> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery(
            "SELECT id,created,body,file_name,file_id,mime,origin_archive,origin_message FROM saved_notes ORDER BY created DESC,id DESC LIMIT ? OFFSET ?",
            new String[]{Integer.toString(Math.max(1,Math.min(200,limit))),Integer.toString(offset)})){
            while(c.moveToNext()){
                Note n=new Note();n.id=c.getLong(0);n.created=c.getLong(1);
                n.body=c.getString(2);n.fileName=c.getString(3);n.fileId=c.getString(4);n.mime=c.getString(5);n.originArchive=c.getString(6);n.originMessageId=c.isNull(7)?-1:c.getLong(7);out.add(n);
            }
        }return out;
    }
    static final class VisibleNotes {
        int count, offset;
        final List<Note> rows=new ArrayList<>();
    }
    // Worker only. First pass reads IDs/origins, never hidden bodies or files.
    VisibleNotes visibleNotes(java.util.Set<String> allowed,int requestedOffset,int limit) {
        int size=Math.min(200,Math.max(1,limit));
        int wanted=Math.max(0,requestedOffset)/size;
        VisibleNotes out=new VisibleNotes();
        ArrayList<Long> wantedIds=new ArrayList<>(size),lastIds=new ArrayList<>(size);
        SQLiteDatabase readable=getReadableDatabase();
        try(Cursor c=readable.rawQuery(
            "SELECT id,origin_archive FROM saved_notes ORDER BY created DESC,id DESC",null)){
            while(c.moveToNext()){
                if(!c.isNull(1)&&!allowed.contains(c.getString(1)))continue;
                int page=out.count/size;
                if(out.count%size==0)lastIds.clear();
                lastIds.add(c.getLong(0));
                if(page==wanted)wantedIds.add(c.getLong(0));
                out.count++;
            }
        }
        if(out.count==0)return out;
        out.offset=Math.min(wanted,(out.count-1)/size)*size;
        List<Long> ids=wantedIds.isEmpty()?lastIds:wantedIds;
        String[] params=new String[ids.size()];
        for(int i=0;i<ids.size();i++)params[i]=Long.toString(ids.get(i));
        String placeholders=android.text.TextUtils.join(",",java.util.Collections.nCopies(ids.size(),"?"));
        try(Cursor c=readable.rawQuery("SELECT id,created,body,file_name,file_id,mime,origin_archive,origin_message "
                +"FROM saved_notes WHERE id IN ("+placeholders+") ORDER BY created DESC,id DESC",params)){
            while(c.moveToNext()){
                if(!c.isNull(6)&&!allowed.contains(c.getString(6)))continue;
                Note n=new Note();n.id=c.getLong(0);n.created=c.getLong(1);
                n.body=c.getString(2);n.fileName=c.getString(3);n.fileId=c.getString(4);n.mime=c.getString(5);
                n.originArchive=c.getString(6);n.originMessageId=c.isNull(7)?-1:c.getLong(7);
                out.rows.add(n);
            }
        }
        return out;
    }
    void delete(long id){getWritableDatabase().delete("saved_notes","id=?",new String[]{String.valueOf(id)});}
}
