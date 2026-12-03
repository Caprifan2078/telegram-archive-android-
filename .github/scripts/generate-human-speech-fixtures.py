#!/usr/bin/env python3
"""Select deterministic held-out Russian FLEURS rows; retain exact inputs and provenance."""
import hashlib
import json
import pathlib
import subprocess
import tempfile
import urllib.parse
import urllib.request

ROOT = pathlib.Path("app/src/androidTest/assets/qa-speech/fleurs")
ROOT.mkdir(parents=True, exist_ok=True)
API = "https://datasets-server.huggingface.co/rows?dataset=google%2Ffleurs&config=ru_ru&split=test&offset=0&length=12"
def fetch(url, limit):
    def allowed(value):
        u = urllib.parse.urlparse(value)
        return u.scheme == "https" and (u.hostname in ("huggingface.co", "datasets-server.huggingface.co", "hf.co") or (u.hostname or "").endswith((".huggingface.co", ".hf.co")))
    if not allowed(url):
        raise ValueError("Unexpected source host")
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "TelegramViewer-QA/184"}), timeout=60) as response:
        if not allowed(response.geturl()):
            raise ValueError("Unexpected redirect host")
        data = response.read(limit+1)
        if len(data) > limit:
            raise ValueError("Fixture exceeds size bound")
        return data

payload = json.loads(fetch(API, 4_000_000))
candidates = []
seen = set()
for item in payload["rows"]:
    row = item["row"]
    text = row["transcription"].strip()
    if row["id"] in seen or not 5 <= len(text.split()) <= 35:
        continue
    seen.add(row["id"])
    candidates.append((item["row_idx"], row, text))
if len(candidates) < 4:
    raise RuntimeError("Insufficient independent labeled test rows")
manifest = []
for number, (idx, row, reference) in enumerate(candidates[:4]):
    audio = row["audio"][0]
    raw = fetch(audio["src"], 8_000_000)
    stem = f"ru-{number}"
    with tempfile.TemporaryDirectory() as temp:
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
(ROOT / "manifest.json").write_text(json.dumps({"dataset":"google/fleurs","split":"ru_ru/test","license":"CC BY 4.0","source":"https://huggingface.co/datasets/google/fleurs","selection":API,"conversion":"mono PCM16 16 kHz; Opus 48 kHz","rows":manifest},ensure_ascii=False,indent=2),encoding="utf-8")
print("Prepared",len(manifest),"independent labeled FLEURS clips")
