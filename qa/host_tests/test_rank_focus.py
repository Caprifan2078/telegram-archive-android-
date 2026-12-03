#!/usr/bin/env python3
"""Compare equal candidate budgets with native SQLite FTS4 and the real Java ranker.
Synthetic corpus only; does not establish semantic answer quality or Android latency.
"""
import pathlib
import sqlite3
import subprocess
import sys

root=pathlib.Path(__file__).resolve().parents[2]
out=pathlib.Path(sys.argv[1])
if len(sys.argv)>2:
    root=pathlib.Path(sys.argv[2])
else:
    src=root/"app/src/main/java/org/openarchive/telegram"
    out.mkdir(parents=True,exist_ok=True)
    subprocess.run(["javac","-encoding","UTF-8","-d",str(out),str(src/"AnalystRanker.java"),str(src/"AnalystRankFocus.java"),str(root/"qa/host_tests/RankFocusHostCheck.java")],check=True)
java=["java","-cp",str(out),"org.openarchive.telegram.RankFocusHostCheck"]
def call(mode,*args,input=None):
    return subprocess.check_output(java+[mode,*args],input=input,text=True).strip()
def query(mode,q):return call(mode,q)
def candidates(expr,cap):
    if not expr or cap<=0:return []
    sql="SELECT docid,matchinfo(messages_fts,'pcnalx') FROM messages_fts WHERE messages_fts MATCH ? ORDER BY docid "
    first=db.execute(sql+"ASC LIMIT ?",(expr,cap//2)).fetchall()
    if len(first)==cap//2:
        first+=db.execute(sql+"DESC LIMIT ?",(expr,cap-cap//2)).fetchall()
    return first
def rank(rows):
    data="".join(f"{i}\t{blob.hex()}\n" for i,blob in rows)
    return [int(x) for x in call("rank",input=data).split()]
def combine(f,b):
    return [int(x) for x in call("combine",",".join(map(str,f)),",".join(map(str,b))).split()]

db=sqlite3.connect(":memory:")
db.executescript("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,body TEXT,date_text TEXT); CREATE VIRTUAL TABLE messages_fts USING fts4(author,body,date_text,content='messages',tokenize=unicode61);")
examples=[(5000,"Когда Наташа вышла замуж?","Наташа вышла замуж в 1813 году."),(15000,"Борис подписал договор?","Борис подписал договор вчера."),(25000,"Анна согласовала бюджет?","Анна согласовала бюджет в понедельник.")]
targets={i:s for i,_,s in examples}
db.executemany("INSERT INTO messages VALUES(?,?,?,?)",((i,"QA",targets.get(i,"Наташа Борис Анна обсуждали планы"),"") for i in range(1,30001)))
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
old_hits=new_hits=0
for target,q,_ in examples:
    broad=query("broad",q);focused=query("focus",q)
    before=candidates(broad,4096);f=candidates(focused,512);b=candidates(broad,4096-len(f))
    old=rank(before);new=combine(rank(f),rank(b))
    assert len(f)+len(b)<=4096 and len(new)<=6
    assert target not in old and target in new,(q,target,old,new)
    old_hits+=target in old;new_hits+=target in new
    print(f"TARGET {target}: broad={target in old} hybrid={target in new}; candidates before={len(before)} after={len(f)+len(b)}")
assert query("focus","Раскольников")==""
assert candidates(query("broad","Раскольников"),4096)==[]
q="Наташа несуществующиймаркер"
f=candidates(query("focus",q),512);b=candidates(query("broad",q),4096-len(f))
assert not f and combine(rank(f),rank(b))==rank(candidates(query("broad",q),4096))
print(f"PASS recall@6: broad {old_hits}/3 -> hybrid {new_hits}/3; empty intersection fallback unchanged")
