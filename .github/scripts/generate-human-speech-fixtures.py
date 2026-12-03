#!/usr/bin/env python3
"""Read a pinned FLEURS test Parquet, not the unreliable preview API."""
import hashlib
import json
import pathlib
import subprocess
import tempfile
import urllib.parse
import urllib.request
import pyarrow.parquet as pq

ROOT = pathlib.Path("app/src/androidTest/assets/qa-speech/fleurs")
ROOT.mkdir(parents=True, exist_ok=True)
REVISION = "8d6448449ef85cacf10301f85c215be519e08061"
URL = f"https://huggingface.co/datasets/google/fleurs/resolve/{REVISION}/ru_ru/test-00000-of-00001.parquet"
LIMIT = 600_000_000
# Exact bytes observed in QA186 and independently pinned/decoded in Remix Player run 47185257237.
# This is an observed reproducibility pin, not a verified publisher LFS digest.
EXPECTED_SIZE = 564710562
EXPECTED_SHA256 = "1e5bbee150c05a219c6c318e95d765886d34b4d179e8ab06dbecdb2791ac9a5d"

def allowed(value):
    u = urllib.parse.urlparse(value)
    return u.scheme == "https" and (u.hostname in ("huggingface.co", "hf.co") or (u.hostname or "").endswith((".huggingface.co", ".hf.co")))

def download(destination):
    digest = hashlib.sha256()
    count = 0
    with urllib.request.urlopen(urllib.request.Request(URL, headers={"User-Agent": "TelegramViewer-QA/185"}), timeout=90) as response:
        if not allowed(response.geturl()):
            raise ValueError("Unexpected redirect host")
        with destination.open("wb") as out:
            while True:
                block = response.read(1024 * 1024)
                if not block:
                    break
                count += len(block)
                if count > LIMIT:
                    raise ValueError("Parquet exceeds size bound")
                digest.update(block)
                out.write(block)
    if count != EXPECTED_SIZE:
        raise ValueError(f"Unexpected Parquet size: {count}")
    actual = digest.hexdigest()
    if actual != EXPECTED_SHA256:
        raise ValueError(f"Parquet checksum mismatch: {actual}")
    return actual

def select_rows(source):
    seen = set()
    index = 0
    for batch in pq.ParquetFile(source).iter_batches(batch_size=8, columns=["id", "audio", "transcription", "gender"]):
        for row in batch.to_pylist():
            current = index
            index += 1
            text = row["transcription"].strip()
            raw = row["audio"]["bytes"]
            if row["id"] in seen or not 5 <= len(text.split()) <= 35 or not raw or len(raw)>8_000_000:
                continue
            seen.add(row["id"])
            yield current, row, text, raw

manifest = []
with tempfile.TemporaryDirectory() as temp:
    parquet = pathlib.Path(temp) / "test.parquet"
    source_hash = download(parquet)
    for idx, row, reference, raw in select_rows(parquet):
        stem = f"ru-{len(manifest)}"
        source = pathlib.Path(temp) / "source.audio"
        source.write_bytes(raw)
        wav = ROOT / (stem + ".wav")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(source),"-ac","1","-ar","16000","-c:a","pcm_s16le",str(wav)],check=True)
        opus = ROOT / (stem + ".ogg")
        subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-ar","48000","-c:a","libopus",str(opus)],check=True)
        (ROOT / (stem + ".txt")).write_text(reference+"\n",encoding="utf-8")
        manifest.append({"row":idx,"id":row["id"],"gender":row.get("gender"),"reference":reference,
                         "source_sha256":hashlib.sha256(raw).hexdigest(),
                         "wav_sha256":hashlib.sha256(wav.read_bytes()).hexdigest(),
                         "opus_sha256":hashlib.sha256(opus.read_bytes()).hexdigest()})
        if len(manifest)==4:
            break
if len(manifest)!=4:
    raise RuntimeError("Insufficient independent labeled test rows")
(ROOT / "manifest.json").write_text(json.dumps({"dataset":"google/fleurs","split":"ru_ru/test","license":"CC BY 4.0","source":URL,"revision":REVISION,"parquet_sha256":source_hash,"conversion":"mono PCM16 16 kHz; Opus 48 kHz","rows":manifest},ensure_ascii=False,indent=2),encoding="utf-8")
print("Prepared",len(manifest),"independent labeled FLEURS clips")
