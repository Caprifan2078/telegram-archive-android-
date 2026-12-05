#!/usr/bin/env python3
"""Compose long recordings from the pinned SOVA human-speech pilot.
The individual utterances are unchanged; pauses and order are controlled.
This is a repeated-corpus A/B test, not an independent accuracy benchmark.
"""
import hashlib
import json
import wave
from pathlib import Path

def build(source, output):
    m = json.loads((source / "manifest.json").read_text(encoding="utf-8"))
    rows = m["samples"]
    if len(rows) != 12:
        raise ValueError("Expected 12 source clips")
    pcm = []
    for row in rows:
        path = source / row["name"]
        if hashlib.sha256(path.read_bytes()).hexdigest() != row["sha256"]:
            raise ValueError("Source checksum mismatch")
        with wave.open(str(path), "rb") as f:
            if (f.getnchannels(), f.getsampwidth(), f.getframerate(), f.getnframes()) != (1, 2, 16000, row["samples"]):
                raise ValueError("Unexpected audio geometry")
            pcm.append(f.readframes(f.getnframes()))
    output.mkdir(parents=True, exist_ok=True)
    records = []
    for idx, (gap, order) in enumerate([
        (250, list(range(12))),
        (650, list(range(4,12)) + list(range(4))),
        (1200, list(reversed(range(12)))),
    ]):
        silence = bytes(gap * 16 * 2)
        audio = silence.join(pcm[i] for i in order)
        name = f"long-{idx}.wav"
        path = output / name
        with wave.open(str(path), "wb") as f:
            f.setparams((1,2,16000,0,"NONE","not compressed"))
            f.writeframes(audio)
        records.append(dict(name=name, samples=len(audio)//2, gap_ms=gap, order=order,
                            reference=" ".join(rows[i]["reference"] for i in order),
                            sha256=hashlib.sha256(path.read_bytes()).hexdigest()))
    (output / "manifest.json").write_text(json.dumps(dict(dataset=m["dataset"], revision=m["revision"],
        license=m["license"], attribution=m["attribution"], transformation="Concatenated source PCM with digital silence; reordered only",
        samples=records), ensure_ascii=False), encoding="utf-8")
    print("Prepared 3 long A/B recordings: "+", ".join(f"{r['samples']/16000:.2f}s" for r in records))

if __name__ == "__main__":
    base=Path("app/src/androidTest/assets")
    build(base/"qa-human-speech",base/"qa-human-long")
