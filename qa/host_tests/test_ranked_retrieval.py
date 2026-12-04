#!/usr/bin/env python3
"""Exercise real Java ranking against native SQLite FTS4 and pinned full novel.
Equal-budget comparison of ranking strategies, not LLM answers or the whole Android pipeline."""
import pathlib
import sqlite3
import subprocess
import sys
import time

root=pathlib.Path(__file__).resolve().parents[2]
src=root/"app/src/main/java/org/openarchive/telegram/AnalystRanker.java"
harness=root/"qa/host_tests/AnalystRankerHostCheck.java"
out=pathlib.Path(sys.argv[1])
out.mkdir(parents=True,exist_ok=True)
subprocess.run(["javac","-encoding","UTF-8","-d",str(out),str(src),str(src.with_name("AnalystRankFocus.java")),str(harness)],check=True)
java=["java","-cp",str(out),"org.openarchive.telegram.AnalystRankerHostCheck"]
subprocess.run(java,check=True)
db=sqlite3.connect(":memory:")
db.executescript("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,body TEXT,date_text TEXT); CREATE VIRTUAL TABLE messages_fts USING fts4(author,body,date_text,content='messages',tokenize=unicode61);")
db.executemany("INSERT INTO messages VALUES(?,?,?,?)",[(1,"A","Наташа беседовала с подругой",""),(2,"A","Наташа вышла замуж в 1813 году",""),(3,"B","Они вышли из дома","")])
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
def query(q):
    return subprocess.check_output(java+["query",q],text=True).strip()
def rows(expr):
    if not expr:return []
    sql="SELECT docid,matchinfo(messages_fts,'pcnalx') FROM messages_fts WHERE messages_fts MATCH ? ORDER BY docid "
    first=db.execute(sql+"ASC LIMIT 2048",(expr,)).fetchall()
    if len(first)==2048:
        first+=db.execute(sql+"DESC LIMIT 2048",(expr,)).fetchall()
    return first
def rank(candidates,expr=None,mode='presence'):
    data="".join(f"{i}\t{blob.hex()}\n" for i,blob in candidates)
    return [int(x) for x in subprocess.check_output(java+([mode,expr] if expr is not None else ["rank"]),input=data,text=True).split()]
assert rank(rows(query("Когда Наташа вышла замуж?")))[0]==2
assert not rows(query("Кто такой Раскольников?"))
print("PASS native SQLite matchinfo -> actual Java ranker; irrelevant entity absent")
# Verify accent-bearing queries through the actual FTS tokenizer, not only Java.
db.execute("INSERT INTO messages VALUES(?,?,?,?)",(4,"B","Пье́р встретил Андрея",""))
db.execute("INSERT INTO messages VALUES(?,?,?,?)",(5,"B","Пьер встретил Наташу",""))
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
assert {i for i,_ in rows(query("Пье́р"))}=={4,5}
assert query("Пье́р")==query("Пьер")
assert rank(rows(query("Ната́ша вышла замуж?")))[0]==2
print("PASS accented and unaccented Russian names match real SQLite FTS4")
# Follow-up regression: the latest clarification must still produce candidates.
db.execute("DELETE FROM messages")
db.executemany("INSERT INTO messages VALUES(?,?,?,?)",[(1,"A","Анна Борис Виктор",""),(2,"B","Встреча в библиотеке 17",""),(3,"B","Договорились о встрече в музее 19",""),(4,"A","Галина Дмитрий Елена","")])
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
topic="Анна Борис Виктор Галина Дмитрий Елена Жанна Константин"
for target,tail in [(2,"Когда состоялась встреча в библиотеке 17?"),(3,"Когда состоялась встреча в музее 19?")]:
    assert target in [i for i,_ in rows(query(topic+"\n"+tail))]
print("PASS follow-up target retrieval: 2/2; not semantic answer verification")
if len(sys.argv)<3:sys.exit(0)
fixture=pathlib.Path(sys.argv[2])
db.execute("DELETE FROM messages")
locations={}
with (fixture/"rows.tsv").open(encoding="utf-8") as f:
    for row in f:
        mid,vol,line,body=row.rstrip("\n").split("\t",3)
        mid=int(mid);locations[(int(vol),int(line))]=mid
        db.execute("INSERT INTO messages VALUES(?,?,?,?)",(mid,"Том "+vol,body,""))
db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
assert len(locations)==11247
cases=[
    ("За кого вышла замуж княжна Марья в 1814 году?",4,2015),
    ("В каком году Наташа вышла замуж?",4,2116),
    ("Сколько детей было у Наташи в 1820 году?",4,2116),
    ("Как звали солдата Каратаева?",4,332),
    ("С кем Пьер стрелялся на дуэли?",2,743),
    ("Какой город Каратаев назвал городам матью?",4,332),
    ("Что произошло со старым дубом, который увидел князь Андрей?",2,1327),
    ("Почему Пьер вызвал Долохова на дуэль?",2,199),
]
def unique(ids):
    return list(dict.fromkeys(ids))
def chrono(ids,k):
    if len(ids)<=k:return ids
    return unique([ids[round(i*(len(ids)-1)/(k-1))] for i in range(k)])
base=hybrid=focused=focused4=hybrid4=presence12=presence4=presence6=fused6=fused12=fused4=0
for q,vol,line in cases:
    start=time.monotonic();expr=query(q)
    ids=[x[0] for x in db.execute("SELECT docid FROM messages_fts WHERE messages_fts MATCH ? ORDER BY docid",(expr,))]
    ranked=rank(rows(expr));baseline=chrono(ids,12)
    combined=unique(ranked+chrono(ids,6)+baseline)[:12]
    target=locations[(vol,line)]
    # Reproduce the portable intersection pass already present on Android.
    # This host mirror excludes Android reply edges, excerpt and prompt packing.
    focus_expr=subprocess.check_output(java+["focus",q],text=True).strip()
    exact=[x[0] for x in db.execute("SELECT docid FROM messages_fts WHERE messages_fts MATCH ? ORDER BY docid",(focus_expr,))] if focus_expr else []
    edges=unique(exact[:1]+exact[-1:])
    focus_combined=unique(edges+ranked)[:6]
    focus_combined=unique(focus_combined+chrono(ids,6)+baseline)[:12]
    alternate=rank(rows(expr),expr)
    alt=unique(edges+alternate)[:6]
    alt_combined=unique(alt+chrono(ids,6)+baseline)[:12]
    presence6+=target in alternate
    presence12+=target in alt_combined
    presence4+=target in alt_combined[:4]
    print(f"PRESENCE expected={target} top6={target in alternate} focus_top12={target in alt_combined} focus_top4={target in alt_combined[:4]}")
    fused=rank(rows(expr),expr,"fused")
    fused_combined=unique(unique(edges+fused)[:6]+chrono(ids,6)+baseline)[:12]
    fused6+=target in fused
    fused12+=target in fused_combined
    fused4+=target in fused_combined[:4]
    print(f"FUSED expected={target} top6={target in fused} focus_top12={target in fused_combined} focus_top4={target in fused_combined[:4]}")
    focused+=target in focus_combined
    focused4+=target in focus_combined[:4]
    hybrid4+=target in combined[:4]
    print(f"FOCUS expected={target} intersection_hits={len(exact)} selected={edges} in_top12={target in focus_combined} in_top4={target in focus_combined[:4]}")
    old=target in baseline;new=target in combined
    base+=old;hybrid+=new
    print(f"QUESTION {q} expected={target} chrono={old} hybrid={new} candidates={len(ids)} budget=12 elapsed_ms={(time.monotonic()-start)*1000:.1f}")
for q in ("Кто такой Раскольников?","Кто такой Шерлок Холмс?"):
    count=len(rows(query(q)))
    print(f"ABSENT {q} candidates={count}")
    assert count==0
print(f"RECALL reference snippets: chrono={base}/8 hybrid={hybrid}/8; equal maximum 12; not model answers")

print(f"FOCUS_AB equal budget: broad12={hybrid}/8 intersection12={focused}/8 broad4={hybrid4}/8 intersection4={focused4}/8; host only")

print(f"PRESENCE_AB presence6={presence6}/8 previous_focus12={focused}/8 new_focus12={presence12}/8 previous_focus4={focused4}/8 new_focus4={presence4}/8; exploratory known questions")

print(f"FUSED_AB fused6={fused6}/8 previous_focus12={focused}/8 fused_focus12={fused12}/8 previous_focus4={focused4}/8 fused_focus4={fused4}/8")
# Separate reference locations/questions fixed before local exploratory scoring.
# Not a statistically independent corpus; keep their results distinct.
heldout=[
 ("Сколько лет было Наташе в 1809 году?",4432),
 ("Какое происшествие привело к высылке Пьера из Петербурга?",553),
 ("Какой генерал заменил Шмита?",1874),
 ("В каком селе жил Тихон Щербатый?",9644),
 ("Как выглядел Денисов?",1366),
 ("Когда произошло Аустерлицкое сражение?",2694),
 ("Как звали управляющего делами графа?",619),
 ("Сколько лет было Соне в начале романа?",393),
 ("Когда произошло Бородинское сражение по тексту?",7200),
 ("Куда приехали князь Андрей и Пьер в коляске вечером?",3904),
 ("В каком году Борис уехал из Москвы в армию?",4433),
 ("Что произошло во сне князя Андрея перед смертью?",9217),
]
held_counts={mode:[0,0] for mode in ("classic","presence","fused")}
for q,target in heldout:
    expr=query(q);candidates=rows(expr)
    assert db.execute("SELECT id FROM messages WHERE id=?",(target,)).fetchone()
    results={"classic":rank(candidates),"presence":rank(candidates,expr),"fused":rank(candidates,expr,"fused")}
    for mode,ids in results.items():
        held_counts[mode][0]+=target in ids[:4];held_counts[mode][1]+=target in ids[:6]
    print("HELD",target,{k:[target in v[:4],target in v[:6]] for k,v in results.items()})
print("HELD_AB top4/top6",held_counts,"12 additional questions; host only")
