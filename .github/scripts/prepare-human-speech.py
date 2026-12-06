#!/usr/bin/env python3
"""Build a small reproducible, human-speech-only Android evaluation set.

SOVA RuDevices, Egor Zubarev, Timofey Moskalets and SOVA.ai (CC BY 4.0).
https://huggingface.co/datasets/bond005/sova_rudevices
No private chat data, no training and no transcript-dependent model selection.
"""
import argparse
import hashlib
import io
import json
import random
import re
import subprocess
import tempfile
import wave
from pathlib import Path

REVISION = "2ee9531804d719cb34f44072355f57f28c22b39e"
SHARD = "data/test-00000-of-00002-e3baf0fee2116c5f.parquet"
DATASET = "bond005/sova_rudevices"
COUNT = 12
SEED = 231

def pcm(data):
    if not isinstance(data, bytes) or not 1 <= len(data) <= 2_000_000:
        return None
    proc = subprocess.run(
        ["ffmpeg", "-nostdin", "-v", "error", "-i", "pipe:0",
         "-t", "10.1", "-ac", "1", "-ar", "16000", "-c:a", "pcm_s16le",
         "-f", "wav", "pipe:1"],
        input=data, capture_output=True, timeout=15, check=False,
    )
    if proc.returncode:
        return None
    # ffmpeg streaming WAV can have an unknown data size; reserialize finite PCM.
    try:
        with wave.open(io.BytesIO(proc.stdout), "rb") as src:
            frames = src.readframes(161601)
            if src.getnchannels() != 1 or src.getframerate() != 16000 or src.getsampwidth() != 2:
                return None
        if not 16000 * 2 <= len(frames) <= 160000 * 2 or len(frames) % 2:
            return None
        result = io.BytesIO()
        with wave.open(result, "wb") as out:
            out.setparams((1, 2, 16000, 0, "NONE", "not compressed"))
            out.writeframes(frames)
        return result.getvalue(), len(frames) // 2
    except (wave.Error, EOFError):
        return None

def build(source, output, count=COUNT, seed=SEED, excluded_rows=(), excluded_hashes=(), excluded_source_hashes=()):
    import pyarrow.parquet as pq
    parquet = pq.ParquetFile(source)
    total = parquet.metadata.num_rows
    if total < count:
        raise RuntimeError("Too few rows")
    excluded_rows = set(excluded_rows)
    eligible = [i for i in range(total) if i not in excluded_rows]
    if len(eligible) < count:
        raise RuntimeError("Too few eligible rows")
    order = random.Random(seed).sample(eligible, min(len(eligible), max(96, count * 8)))
    wanted = set(order)
    selected = {}
    row_index = 0
    for batch in parquet.iter_batches(batch_size=64, columns=["audio", "transcription"]):
        for row in batch.to_pylist():
            if row_index in wanted:
                ref = row.get("transcription")
                audio = row.get("audio")
                if isinstance(ref, str) and 4 <= len(re.findall(r"\w+", ref)) <= 80 and len(ref) <= 512 and isinstance(audio, dict):
                    selected[row_index] = (ref.strip(), audio.get("bytes"))
            row_index += 1
        if row_index > max(wanted):
            break
    output.mkdir(parents=True, exist_ok=True)
    records = []
    seen_hashes = set(excluded_hashes)
    seen_source_hashes = set(excluded_source_hashes)
    for index in order:
        if index not in selected:
            continue
        reference, raw = selected[index]
        if not isinstance(raw, bytes):
            continue
        source_digest = hashlib.sha256(raw).hexdigest()
        if source_digest in seen_source_hashes:
            continue
        converted = pcm(raw)
        if converted is None:
            continue
        wav, samples = converted
        digest = hashlib.sha256(wav).hexdigest()
        if digest in seen_hashes:
            continue
        seen_hashes.add(digest)
        seen_source_hashes.add(source_digest)
        name = f"sample-{len(records):03d}.wav"
        (output / name).write_bytes(wav)
        records.append(dict(name=name, row=index, reference=reference, samples=samples,
                            sha256=digest,
                            source_sha256=source_digest))
        if len(records) == count:
            break
    if len(records) != count:
        raise RuntimeError(f"Only {len(records)} usable samples; expected {count}")
    manifest = dict(dataset=DATASET, revision=REVISION, shard=SHARD, split="test", seed=seed,
                    license="CC-BY-4.0", attribution="Egor Zubarev, Timofey Moskalets and SOVA.ai",
                    transformation="16 kHz mono PCM16 WAV", samples=records)
    (output / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False), encoding="utf-8")
    print(f"Prepared {count} human Russian clips, {sum(x['samples'] for x in records)/16000:.2f} seconds; no speech text logged.")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--parquet", type=Path, help="Use a local shard for a host smoke test")
    parser.add_argument("--output", type=Path, default=Path("app/src/androidTest/assets/qa-human-speech"))
    parser.add_argument("--count", type=int, default=COUNT)
    parser.add_argument("--seed", type=int, default=SEED)
    parser.add_argument("--exclude-manifest", type=Path)
    args = parser.parse_args()
    if not 1 <= args.count <= 64:
        parser.error("count must be 1..64")
    excluded = []
    if args.exclude_manifest:
        previous = json.loads(args.exclude_manifest.read_text(encoding="utf-8"))
        if previous["revision"] != REVISION or previous["shard"] != SHARD:
            parser.error("exclusion manifest must describe the same pinned shard")
        excluded = previous["samples"]
    options = dict(count=args.count, seed=args.seed, excluded_rows={r["row"] for r in excluded},
                   excluded_hashes={r["sha256"] for r in excluded},
                   excluded_source_hashes={r["source_sha256"] for r in excluded})
    if args.parquet is not None:
        build(args.parquet, args.output, **options)
        return
    with tempfile.TemporaryDirectory() as temp:
        file = Path(temp) / "test.parquet"
        url = f"https://huggingface.co/datasets/{DATASET}/resolve/{REVISION}/{SHARD}"
        subprocess.run(["curl", "--fail", "--silent", "--show-error", "--location",
                        "--proto", "=https", "--proto-redir", "=https", "--max-filesize", "400000000",
                        "--max-time", "300", "--retry", "2", "--output", str(file), url], check=True)
        if not 1 <= file.stat().st_size <= 400_000_000:
            raise RuntimeError("Unexpected corpus shard size")
        build(file, args.output, **options)

if __name__ == "__main__":
    main()
