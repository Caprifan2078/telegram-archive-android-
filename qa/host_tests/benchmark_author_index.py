#!/usr/bin/env python3
"""Measure additive SQLite author index on a synthetic, non-personal archive."""
import os, sqlite3, statistics, tempfile, time
from pathlib import Path
N=200000
QUERIES=[
    "SELECT COUNT(*) FROM messages",
    "SELECT author,COUNT(*) FROM messages GROUP BY author ORDER BY COUNT(*) DESC,author LIMIT 8",
]
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"benchmark.db"
    db=sqlite3.connect(path)
    db.execute("PRAGMA cache_size=-4096")
    db.execute("CREATE TABLE messages(id INTEGER PRIMARY KEY,author TEXT,date_text TEXT,body TEXT,media TEXT,media_type TEXT,body_fold TEXT,author_fold TEXT)")
    body="Тестовое сообщение для проверки нагрузки архива. "*6
    db.executemany("INSERT INTO messages VALUES(?,?,?,?,?,?,?,?)",((i,"Участник "+str(i%20),"2026-01-01",body,"","",body.lower(),"участник "+str(i%20)) for i in range(1,N+1)))
    db.commit()
    def measure():
        output=[]
        for query in QUERIES:
            expected=db.execute(query).fetchall()
            times=[]
            for _ in range(7):
                start=time.perf_counter()
                assert db.execute(query).fetchall()==expected
                times.append((time.perf_counter()-start)*1000)
            output.append((statistics.median(times),db.execute("EXPLAIN QUERY PLAN "+query).fetchall(),expected))
        return output
    before=measure()
    size=path.stat().st_size
    start=time.perf_counter()
    db.execute("CREATE INDEX ix_messages_author ON messages(author)")
    db.commit()
    build_ms=(time.perf_counter()-start)*1000
    after=measure()
    print(f"rows={N} db_bytes={size} index_bytes={path.stat().st_size-size} build_ms={build_ms:.2f}")
    for q,a,b in zip(QUERIES,before,after):
        assert a[2]==b[2]
        assert any("ix_messages_author" in str(row) for row in b[1])
        print(f"{q}: before_ms={a[0]:.3f} after_ms={b[0]:.3f} ratio={a[0]/max(b[0],.000001):.2f}")
        print(f"before_plan={a[1]} after_plan={b[1]}")
    assert db.execute("PRAGMA integrity_check").fetchone()==("ok",)
    db.close()
