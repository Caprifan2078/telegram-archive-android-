package org.openarchive.telegram;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Local derived snapshots, never inserted into imported original messages. */
final class TranscriptStore extends SQLiteOpenHelper {
    static final class Entry {
        final String text,model,language;
        final boolean corrected;
        Entry(String text,String model,String language,boolean corrected){
            this.text=text;this.model=model;this.language=language;this.corrected=corrected;
        }
    }
    TranscriptStore(Context context){super(context,"local_transcripts_v1.db",null,1);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE transcripts (source_key TEXT PRIMARY KEY,body TEXT NOT NULL,model TEXT NOT NULL,language TEXT NOT NULL,corrected INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("Unknown transcript schema");}
    static String key(String archive,String tree,MessageDb.Attachment a){
        return identity(archive,tree,Long.toString(a.messageId),Long.toString(a.id),a.path,a.kind,a.date,a.author);
    }
    static String identity(String... parts){
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            for(String part:parts){
                if(part==null){digest.update((byte)0);continue;}
                digest.update((byte)1);byte[] bytes=part.getBytes(StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
            }
            return SpeechModelFiles.hex(digest.digest());
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    static boolean valid(String key){return key!=null&&key.matches("[0-9a-f]{64}");}
    Entry get(String key){
        if(!valid(key))return null;
        try(Cursor c=getReadableDatabase().rawQuery("SELECT body,model,language,corrected FROM transcripts WHERE source_key=?",new String[]{key})){
            return c.moveToFirst()?new Entry(c.getString(0),c.getString(1),c.getString(2),c.getInt(3)!=0):null;
        }
    }
    /** Automatic recognition may replace a manual correction only with explicit
     * approval of that exact snapshot. The transaction closes the read/write race. */
    boolean putAutomatic(String key,Entry entry,Entry approved){
        if(!valid(key)||entry==null||entry.corrected)throw new IllegalArgumentException("Invalid automatic transcript");
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            Entry existing=get(key);
            if(existing!=null&&existing.corrected&&!sameCorrection(existing,approved))return false;
            put(key,entry);
            db.setTransactionSuccessful();
            return true;
        }finally{db.endTransaction();}
    }
    /** Inline recognition is a cache fill, never an explicit replacement.
     * Return the winner even if another screen/process stored it during inference. */
    Entry putInitial(String key,Entry entry){
        if(!valid(key)||entry==null||entry.corrected)throw new IllegalArgumentException("Invalid initial transcript");
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            Entry existing=get(key);
            if(existing!=null)return existing;
            put(key,entry);
            db.setTransactionSuccessful();
            return entry;
        }finally{db.endTransaction();}
    }
    private static boolean sameCorrection(Entry a,Entry b){
        return b!=null&&b.corrected&&java.util.Objects.equals(a.text,b.text)
            &&java.util.Objects.equals(a.model,b.model)&&java.util.Objects.equals(a.language,b.language);
    }
    void put(String key,Entry entry){
        if(!valid(key)||entry==null||entry.text==null||entry.text.trim().isEmpty()||entry.text.length()>TranscriptSummary.MAX_CHARS)
            throw new IllegalArgumentException("Invalid transcript");
        ContentValues v=new ContentValues();v.put("source_key",key);v.put("body",entry.text);
        v.put("model",entry.model);v.put("language",entry.language);v.put("corrected",entry.corrected?1:0);
        if(getWritableDatabase().insertWithOnConflict("transcripts",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)
            throw new android.database.SQLException("Transcript was not saved");
    }
}
