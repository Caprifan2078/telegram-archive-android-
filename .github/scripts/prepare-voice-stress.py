#!/usr/bin/env python3
"""Generate a deterministic, paired synthetic noise + Ogg/Opus voice stress set.
Only public SOVA pilot audio is used; not an independent corpus or real Telegram capture.
"""
import array
import hashlib
import json
import math
import random
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

SNR_DB = 10
SEED = 258
BITRATE = "16k"

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def read_pcm(path):
    with wave.open(str(path), "rb") as f:
        assert (f.getnchannels(), f.getsampwidth(), f.getframerate()) == (1, 2, 16000)
        data = array.array("h", f.readframes(f.getnframes()))
    if sys.byteorder != "little":
        data.byteswap()
    assert 16000 <= len(data) <= 160000
    return data

def mix(samples, seed):
    rng = random.Random(seed)
    noise = [rng.gauss(0, 1) for _ in samples]
    signal_power = sum(x*x for x in samples)
    noise_power = sum(x*x for x in noise)
    if not signal_power or not noise_power:
        raise ValueError("Silent stress fixture")
    factor = math.sqrt(signal_power/noise_power/10**(SNR_DB/10))
    combined = [x+factor*y for x,y in zip(samples, noise)]
    peak = max(abs(x) for x in combined)
    scale = min(1.0, 30000/max(1,peak))
    output = array.array("h", (round(scale*x) for x in combined))
    if sys.byteorder != "little":
        output.byteswap()
    return output.tobytes()

def encode(raw, output):
    subprocess.run(["ffmpeg","-nostdin","-v","error","-y","-f","s16le","-ar","16000","-ac","1",
                    "-i","pipe:0","-c:a","libopus","-b:a",BITRATE,"-application","voip",
                    "-vbr","off","-f","ogg",str(output)],input=raw,check=True,timeout=30)
    assert 0 < output.stat().st_size <= 400000
    assert output.read_bytes().startswith(b"OggS")

def build(source, output):
    manifest = json.loads((source/"manifest.json").read_text(encoding="utf-8"))
    assert manifest["seed"] == 231 and len(manifest["samples"]) == 12
    output.mkdir(parents=True, exist_ok=True)
    records = []
    for i, row in enumerate(manifest["samples"]):
        src = source/row["name"]
        assert digest(src) == row["sha256"]
        samples = read_pcm(src)
        assert len(samples) == row["samples"]
        name = f"sample-{i:03d}.ogg"
        out = output/name
        encode(mix(samples,SEED+i),out)
        records.append(dict(row, name=name, sha256=digest(out), clean_sha256=row["sha256"]))
    assert len({r["sha256"] for r in records}) == 12
    manifest.update(samples=records, stress_seed=SEED, snr_db=SNR_DB,
                    bitrate=BITRATE, transformation="Gaussian noise at 10 dB pre-encode SNR; Ogg/Opus 16 kbps CBR")
    (output/"manifest.json").write_text(json.dumps(manifest,ensure_ascii=False),encoding="utf-8")
    print("Prepared 12 paired noisy Ogg/Opus voice fixtures; no speech text logged.")

def self_test():
    data = array.array("h",(round(5000*math.sin(2*math.pi*220*i/16000)) for i in range(16000)))
    raw = mix(data,SEED)
    assert raw == mix(data,SEED) and raw != mix(data,SEED+1)
    assert len(raw) == 32000
    try:
        mix([0]*16000,SEED)
    except ValueError:
        pass
    else:
        raise AssertionError("Silent input accepted")
    with tempfile.TemporaryDirectory() as tmp:
        path=Path(tmp)/"test.ogg"
        encode(raw,path)
        decoded=subprocess.run(["ffmpeg","-nostdin","-v","error","-i",str(path),"-ar","16000",
                                "-ac","1","-f","s16le","pipe:1"],capture_output=True,check=True,timeout=30)
        assert abs(len(decoded.stdout)-len(raw)) <= 640
    print("Synthetic host checks passed (determinism, length, silence, Opus round-trip).")

if __name__ == "__main__":
    if sys.argv[1:] == ["--self-test"]:
        self_test()
    elif not sys.argv[1:]:
        base=Path("app/src/androidTest/assets")
        build(base/"qa-human-speech",base/"qa-human-opus-noise")
    else:
        raise SystemExit("Usage: prepare-voice-stress.py [--self-test]")
