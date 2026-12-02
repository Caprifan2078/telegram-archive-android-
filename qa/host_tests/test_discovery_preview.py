#!/usr/bin/env python3
"""Real SQLite FTS: bounded previews must not change full-text search results."""
import sqlite3
c=sqlite3.connect(':memory:')
c.executescript("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,date_text TEXT,body TEXT);CREATE VIRTUAL TABLE messages_fts USING fts4(body,content='messages',tokenize=unicode61);")
c.executemany('INSERT INTO messages VALUES(?,?,?,?)',[(i,'Автор','2026-01-01','начало '+('разные слова '*1000)+('искомый' if i%2==0 else 'другой')) for i in range(1,201)])
c.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
where=' WHERE messages.id IN (SELECT docid FROM messages_fts WHERE messages_fts MATCH ?) ORDER BY id DESC LIMIT 36'
old=c.execute('SELECT id,author,date_text,body FROM messages'+where,('искомый',)).fetchall()
new=c.execute('SELECT id,author,date_text,substr(body,1,4096),length(body) FROM messages'+where,('искомый',)).fetchall()
assert [x[0] for x in old]==[x[0] for x in new]
assert len(new)==36 and all(len(x[3])==4096 and x[4]>4096 and 'искомый' not in x[3] for x in new)
print(f'PASS discovery preview: IDs unchanged; {sum(len(x[3]) for x in old)} -> {sum(len(x[3]) for x in new)} Unicode chars')
