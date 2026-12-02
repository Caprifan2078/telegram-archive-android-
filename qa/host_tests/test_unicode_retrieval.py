"""Exercise actual production Java queries against SQLite FTS4, with synthetic records."""
import sqlite3
import subprocess
import sys
import unicodedata

def main():
    classpath = sys.argv[1]
    terms = ["ёлка", "ёжик", "семьёй", "майский", "кофейный", "Андрей",
             "Сергей", "Наташей", "café", "Ångström", "cœur"]
    with sqlite3.connect(":memory:") as db:
        db.execute("CREATE VIRTUAL TABLE m USING fts4(body, tokenize=unicode61)")
        db.executemany("INSERT INTO m(docid,body) VALUES(?,?)", enumerate(terms, 1))
        db.executemany("INSERT INTO m(body) VALUES(?)",
                       [(f"обычная запись {i}",) for i in range(1000)])
        for expected, term in enumerate(terms, 1):
            query = subprocess.check_output(
                ["java", "-cp", classpath, "org.openarchive.telegram.UnicodeRankHostCheck",
                 unicodedata.normalize("NFD", term)], text=True).strip()
            ids = {row[0] for row in db.execute("SELECT docid FROM m WHERE m MATCH ?", (query,))}
            if expected not in ids:
                raise AssertionError(f"Missing original ID {expected}: {term!r}, query={query!r}")
        print(f"PASS {len(terms)}/{len(terms)} Unicode FTS4 retrieval cases")

if __name__ == "__main__":
    main()
