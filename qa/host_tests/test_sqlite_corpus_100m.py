#!/usr/bin/env python3
"""Independent real SQLite stress using the production schema and query shapes."""
import os, sqlite3, tempfile, time
body='archiveprobe слово 😀 '
body=(body+'alpha '*((4000-len(body))//6)).ljust(4000,'x')
if body.endswith(' '):body=body[:-1]+'x'
assert len(body)==4000
start=time.monotonic()
with tempfile.TemporaryDirectory(prefix='archive100m-') as d:
    p=os.path.join(d,'stress.sqlite')
    with sqlite3.connect(p) as c:
        c.executescript("""CREATE TABLE messages (id INTEGER PRIMARY KEY,author TEXT,date_text TEXT,body TEXT,media TEXT,media_type TEXT,body_fold TEXT,author_fold TEXT);
        CREATE VIRTUAL TABLE messages_fts USING fts4(author,body,date_text,content='messages',tokenize=unicode61);""")
        c.executemany('INSERT INTO messages(id,author,date_text,body,body_fold,author_fold) VALUES(?,?,?,?,?,?)',
            ((i+1,'Автор А' if i%2==0 else 'Author B','2026-01-01 12:00',body,body,'автор а' if i%2==0 else 'author b') for i in range(25000)))
        c.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
        c.commit()
        indexed=time.monotonic()
        assert c.execute('SELECT count(*),sum(length(body)) FROM messages').fetchone()==(25000,100000000)
        base="SELECT COUNT(*), COALESCE(SUM((LENGTH(COALESCE(body_fold,LOWER(body),'')) - LENGTH(REPLACE(COALESCE(body_fold,LOWER(body),''), ?, ''))) / NULLIF(LENGTH(?),0)),0) FROM messages"
        quick=base+' WHERE messages.id IN (SELECT docid FROM messages_fts WHERE messages_fts MATCH ?)'
        deep=base+" WHERE (COALESCE(body_fold,body) LIKE ? ESCAPE '\\' OR COALESCE(author_fold,author) LIKE ? ESCAPE '\\')"
        assert c.execute(quick,('archiveprobe','archiveprobe','archiveprobe*')).fetchone()==(25000,25000)
        assert c.execute(deep,('слово','слово','%слово%','%слово%')).fetchone()==(25000,25000)
        assert c.execute(quick,('absentneedle','absentneedle','absentneedle*')).fetchone()==(0,0)
        assert c.execute('SELECT body FROM messages WHERE id=25000').fetchone()[0]==body
        assert c.execute('PRAGMA quick_check').fetchone()==('ok',)
        print(f'PASS SQLite 100000000 Unicode code points; index={indexed-start:.3f}s; queries/integrity={time.monotonic()-indexed:.3f}s; db={os.path.getsize(p)/1048576:.1f}MiB')
