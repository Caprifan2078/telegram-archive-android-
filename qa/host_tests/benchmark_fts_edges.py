#!/usr/bin/env python3
"""Compare the exact Java-generated FTS edge SQL with the original query."""
import pathlib, sqlite3, statistics, subprocess, tempfile, time
root=pathlib.Path(__file__).resolve().parents[2]
with tempfile.TemporaryDirectory() as temp:
    tmp=pathlib.Path(temp)
    harness=tmp/"EdgeSql.java"
    harness.write_text('package org.openarchive.telegram; public class EdgeSql { public static void main(String[] a){System.out.println(AnalystFtsEdgeQuery.sql(Integer.parseInt(a[0]),Boolean.parseBoolean(a[1]),Boolean.parseBoolean(a[2])));}}')
    subprocess.run(["javac","-d",temp,str(root/"app/src/main/java/org/openarchive/telegram/AnalystFtsEdgeQuery.java"),str(harness)],check=True)
    def sql(n,recent,fast):
        return subprocess.check_output(["java","-cp",temp,"org.openarchive.telegram.EdgeSql",str(n),str(recent).lower(),str(fast).lower()],text=True).strip()
    db=sqlite3.connect(":memory:")
    db.executescript("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,body TEXT,date_text TEXT); CREATE VIRTUAL TABLE messages_fts USING fts4(author,body,date_text,content='messages',tokenize=unicode61);")
    db.executemany("INSERT INTO messages VALUES(?,?,?,?)",((i,"Автор "+str(i%3),("Общая тема ноутбук номер "+str(i)) if i%2 else ("Другая запись "+str(i) if i!=100000 else "Уникальная "+"я"*3000),"2026-01-01") for i in range(1,200001)))
    db.execute("INSERT INTO messages_fts(messages_fts) VALUES('rebuild')")
    checks=0
    for recent in (False,True):
        for limit in (1,4,18,28):
            old,new=sql(limit,recent,False),sql(limit,recent,True)
            for q in ("ноутбук*","уникальная","несуществующее","ноутбук* OR уникальная"):
                assert db.execute(old,(q,)).fetchall()==db.execute(new,(q,)).fetchall(),(q,recent,limit)
                checks+=1
        old,new=sql(4,recent,False),sql(4,recent,True)
        samples=[]
        for statement in (old,new):
            db.execute(statement,("ноутбук*",)).fetchall()
            runs=[]
            for _ in range(7):
                start=time.perf_counter()
                db.execute(statement,("ноутбук*",)).fetchall()
                runs.append((time.perf_counter()-start)*1000)
            samples.append(statistics.median(runs))
        print(f"FTS_EDGE recent={recent} before_ms={samples[0]:.3f} after_ms={samples[1]:.3f} ratio={samples[0]/samples[1]:.2f}")
    db.execute("DELETE FROM messages WHERE id=1")
    assert db.execute(sql(4,False,True),("ноутбук*",)).fetchone()[0] is None
    assert len(db.execute(sql(4,False,False),("ноутбук*",)).fetchall())==4
    print(f"FTS_EDGE exact_comparisons={checks} orphan_detection=PASS")
