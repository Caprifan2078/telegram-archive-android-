#!/usr/bin/env python3
"""Download pinned public-domain Russian novel, verify Git blob hashes, create QA-only Telegram HTML and reference TSV."""
import hashlib
import html
import pathlib
import re
import sys
import unicodedata
import urllib.parse
import urllib.request

PIN = "4509680428729da225a73a22008133660f92bb7e"
VOLUMES = [
    (14, 3190, "28a9b29acbe7ba9887c9f2efb97283d7003aade2"),
    (19, 3148, "5a647c957ea4a15d53b4e27b32b8aab8e7c95210"),
    (14, 3018, "9068dae002c8d0988eb621671181e913e379b796"),
    (14, 2701, "088cb528e830cc7e74cc1a4d9f075be9c0c461de"),
]
TERMS = ["Пьер","Наташа","Андрей","Кутузов","Наполеон","Болконский","Ростов","Безухов","Каратаев","Соня","Элен","Анатоль","Долохов","Денисов","Багратион","Бородино","Аустерлиц","Москва","Петербург","дуб","небо","война","мир","любовь","семья","плен","французы","князь Андрей","Анна Павловна","Раскольников"]

def fold(s):
    return " ".join(unicodedata.normalize("NFKC", s).lower().replace("ё","е").split())

def main():
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    rows = []
    for vol, (start, end, expected_sha) in enumerate(VOLUMES, 1):
        path = urllib.parse.quote(f"prose/Tolstoy/Война и мир. Том {vol}.txt")
        url = f"https://raw.githubusercontent.com/d0rj/RusLit/{PIN}/{path}"
        with urllib.request.urlopen(url, timeout=60) as response:
            data = response.read(3_000_001)
        assert len(data) < 3_000_001, "unexpected size"
        actual = hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()
        assert actual == expected_sha, (vol, actual)
        lines = data.decode("utf-8").split("\n")
        assert len(lines) > end
        for line_no, line in enumerate(lines[start:end], start+1):
            # Decode literal HTML entities from the corpus before escaping into Telegram HTML.
            line = html.unescape(line.strip())
            if line:
                rows.append((vol, line_no, line))
    assert len(rows) == 11247, len(rows)
    with (out/"messages.html").open("w", encoding="utf-8") as f, (out/"rows.tsv").open("w", encoding="utf-8") as t:
        f.write("<html><head><meta charset='utf-8'></head><body><div class='history'>")
        for idx,(vol,line,body) in enumerate(rows,1):
            # Telegram normalizes HTML whitespace. Use the same explicit fixture convention
            # in the TSV reference; dates are synthetic import metadata, not novel chronology.
            body = " ".join(body.split())
            author = f"Том {vol}, строка {line}"
            f.write(f"<div class='message default' id='message{idx}'><div class='body'><div class='from_name'>{author}</div><div class='date details' title='2024-01-0{vol} 12:00:00'></div><div class='text'>{html.escape(body)}</div></div></div>")
            t.write(f"{idx}\t{vol}\t{line}\t{body}\n")
        f.write("</div></body></html>")
    with (out/"expected.tsv").open("w", encoding="utf-8") as f:
        for term in TERMS:
            pattern = re.compile(re.escape(fold(term)))
            counts = [len(pattern.findall(fold(body))) for _,_,body in rows]
            f.write(f"{term}\t{sum(c>0 for c in counts)}\t{sum(counts)}\n")
    print(f"Verified four volumes; rows={len(rows)}; chars={sum(len(x[2]) for x in rows)}; html_bytes={(out/'messages.html').stat().st_size}")

if __name__ == "__main__":
    main()
