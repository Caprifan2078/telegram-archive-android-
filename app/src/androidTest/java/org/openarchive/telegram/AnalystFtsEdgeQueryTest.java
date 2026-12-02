package org.openarchive.telegram;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class AnalystFtsEdgeQueryTest {
    private static List<String> read(SQLiteDatabase db,String q,int limit,boolean recent,boolean bounded){
        List<String> result=new ArrayList<>();
        try(Cursor c=db.rawQuery(AnalystFtsEdgeQuery.sql(limit,recent,bounded),new String[]{q})){
            while(c.moveToNext()){
                if(c.isNull(0)){result.add("ORPHAN");continue;}
                result.add(c.getLong(0)+"|"+c.getString(1)+"|"+c.getString(2)+"|"+c.getString(3));
            }
        }
        return result;
    }
    @Test public void boundedEdgesPreserveOriginalRows(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,body TEXT,date_text TEXT)");
            db.execSQL("CREATE VIRTUAL TABLE messages_fts USING fts4(author,body,date_text,content='messages',tokenize=unicode61)");
            db.beginTransaction();
            try{
                for(int i=1;i<=2000;i++){
                    String body=i%2==0?"Ноутбук "+i:"Другое "+i;
                    if(i==1001)body="Уникальная запись "+String.join("",Collections.nCopies(700,"я"));
                    db.execSQL("INSERT INTO messages VALUES(?,?,?,?)",new Object[]{i,"Автор "+(i%3),body,"2026-01-01"});
                }
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            db.execSQL("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')");
            for(String q:new String[]{"ноутбук*","уникальная","неизвестно","ноутбук* OR уникальная"})
                for(boolean recent:new boolean[]{false,true})for(int limit:new int[]{1,4,18,28})
                    assertEquals(q,read(db,q,limit,recent,false),read(db,q,limit,recent,true));
            db.execSQL("DELETE FROM messages WHERE id=2");
            assertEquals("ORPHAN",read(db,"ноутбук*",4,false,true).get(0));
            assertEquals(4,read(db,"ноутбук*",4,false,false).size());
        }
    }
}
