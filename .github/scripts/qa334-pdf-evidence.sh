#!/usr/bin/env bash
# Independent host PDF render: synthetic colors and filenames must survive serialization.
set -euo pipefail
out=app/build/qa332-pdf
pdf="$out/qa-pdf-stickers-round.pdf"
test -s "$pdf"
if ! command -v pdftoppm >/dev/null || ! command -v pdftotext >/dev/null || ! command -v pdfinfo >/dev/null; then
  sudo apt-get update -qq
  sudo apt-get install -y --no-install-recommends poppler-utils
fi
pdfinfo "$pdf" > "$out/pdfinfo.txt"
grep -Eq '^Pages:[[:space:]]+1[[:space:]]*
pdftotext -layout "$pdf" "$out/stickers-text.txt"
pdftoppm -r 72 "$pdf" "$out/page"
python3 - "$out" <<'PY' | tee "$out/independent-pixel-audit.txt"
from pathlib import Path
import sys
out=Path(sys.argv[1])
text=(out/"stickers-text.txt").read_text()
for filename in ("static.webp","animated.tgs","motion.webm","circle.mp4","missing.tgs"):
    assert filename in text, filename
files=sorted(out.glob("page-*.ppm"))
assert files, "no rendered pages"
colors={"WebP":(0,255,0),"TGS":(255,0,0),"WebM":(255,0,255),"round":(0,255,255)}
hits=dict.fromkeys(colors,0)
rightmost=dict.fromkeys(colors,0)
for file in files:
    with file.open("rb") as f:
        assert f.readline().strip()==b"P6", file
        width,height=map(int,f.readline().split())
        assert f.readline().strip()==b"255", file
        assert 0<width<=1000 and 0<height<=1000
        pixels=f.read()
        assert len(pixels)==width*height*3
        for i in range(0,len(pixels),3):
            r,g,b=pixels[i:i+3]
            for name,(cr,cg,cb) in colors.items():
                if abs(r-cr)<35 and abs(g-cg)<35 and abs(b-cb)<35:
                    hits[name]+=1
                    rightmost[name]=max(rightmost[name],(i//3)%width)
for name,count in hits.items():
    assert count>100, (name,count)
    assert rightmost[name]<=190, (name,rightmost[name])
    print(name,count,"matching pixels; rightmost x",rightmost[name])
print("PASS: filenames, all four colored previews, independently rendered",len(files),"pages")
PY
pdftoppm -r 96 -png "$pdf" "$out/visual"
rm -f "$out"/page-*.ppm
 "$out/pdfinfo.txt"
pdftotext -layout "$pdf" "$out/stickers-text.txt"
pdftoppm -r 72 "$pdf" "$out/page"
python3 - "$out" <<'PY' | tee "$out/independent-pixel-audit.txt"
from pathlib import Path
import sys
out=Path(sys.argv[1])
text=(out/"stickers-text.txt").read_text()
for filename in ("static.webp","animated.tgs","motion.webm","circle.mp4","missing.tgs"):
    assert filename in text, filename
files=sorted(out.glob("page-*.ppm"))
assert files, "no rendered pages"
colors={"WebP":(0,255,0),"TGS":(255,0,0),"WebM":(255,0,255),"round":(0,255,255)}
hits=dict.fromkeys(colors,0)
for file in files:
    with file.open("rb") as f:
        assert f.readline().strip()==b"P6", file
        width,height=map(int,f.readline().split())
        assert f.readline().strip()==b"255", file
        assert 0<width<=1000 and 0<height<=1000
        pixels=f.read()
        assert len(pixels)==width*height*3
        for i in range(0,len(pixels),3):
            r,g,b=pixels[i:i+3]
            for name,(cr,cg,cb) in colors.items():
                if abs(r-cr)<35 and abs(g-cg)<35 and abs(b-cb)<35:
                    hits[name]+=1
for name,count in hits.items():
    assert count>100, (name,count)
    print(name,count,"matching pixels")
print("PASS: filenames, all four colored previews, independently rendered",len(files),"pages")
PY
pdftoppm -r 96 -png "$pdf" "$out/visual"
rm -f "$out"/page-*.ppm
