#!/usr/bin/env python3
"""Real public-domain corpus, no network. Validate Telegram structure and FTS search.
The six questions use curated keyword expressions, not a trained QA model.
"""
import json, sqlite3, re, time
from html.parser import HTMLParser
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]/'qa/literary_fixture/war_and_peace'
manifest=json.loads((ROOT/'SOURCE.json').read_text(encoding='utf-8'))
class Reader(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True); self.current=None; self.field=None; self.rows=[]
    def handle_starttag(self,tag,attrs):
        attrs=dict(attrs)
        if tag=='div' and re.fullmatch(r'message\d+',attrs.get('id','')):
            if self.current is not None: raise ValueError('Nested message')
            self.current=[int(attrs['id'][7:]),'', '']
        if self.current is not None and tag=='div':
            if attrs.get('class')=='from_name':self.field=1
            if attrs.get('class')=='text':self.field=2
    def handle_data(self,data):
        if self.current is not None and self.field:self.current[self.field]+=data
    def handle_endtag(self,tag):
        if tag=='div' and self.field:
            if self.field==2:self.rows.append(tuple(self.current));self.current=None
            self.field=None
start=time.monotonic()
db=sqlite3.connect(':memory:')
db.executescript("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,body TEXT);CREATE VIRTUAL TABLE messages_fts USING fts4(body,content='messages',tokenize=unicode61);")
expected=1; chars=0; words=0; sources=set()
for n in range(1,manifest['parts']+1):
    p=ROOT/('messages.html' if n==1 else f'messages{n}.html')
    reader=Reader();reader.feed(p.read_text(encoding='utf-8'));reader.close()
    assert reader.current is None and reader.rows,p
    for mid,author,body in reader.rows:
        assert mid==expected and body.strip() and author, (p,mid,expected)
        expected+=1;chars+=len(body);words+=len(re.findall(r'[^\W_]+',body,re.UNICODE));sources.add(author)
    db.executemany('INSERT INTO messages VALUES(?,?,?)',reader.rows)
assert expected-1==manifest['rows'] and len(sources)==5 and words>400000
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
assert db.execute('PRAGMA quick_check').fetchone()==('ok',)
cases=[
('Анна Павловна и князь Василий','"анна павловна" AND княз* AND васили*',4,'шерер'),
('Отпуск в начале 1806 года','1806 AND отпуск*',3075,'ростов'),
('Переход границы России','границ* AND россии AND перешли',5989,'двенадцатого июня'),
('Болезнь графини','болезнь AND графин*',8793,'безухов'),
('Семь лет после 12-го года','"семь лет" AND "12 го года"',10504,'историческ'),
('Несуществующий предмет','смартфон* AND квантов* AND экран*',None,None),
]
for q,expr,expected_id,needle in cases:
    results=db.execute('SELECT m.id,m.author,m.body FROM messages m JOIN messages_fts f ON f.docid=m.id WHERE messages_fts MATCH ? ORDER BY m.id',(expr,)).fetchall()
    if expected_id is None:assert not results,(q,len(results))
    else:assert any(mid==expected_id and needle in body.lower() for mid,author,body in results),(q,len(results))
    print('PASS',q,'matches=',len(results),'expected_id=',expected_id)
print(f'PASS corpus: {expected-1} messages, {chars} code points, {words} words, {len(sources)} sources, {time.monotonic()-start:.3f}s')
