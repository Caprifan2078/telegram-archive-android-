#!/usr/bin/env python3
"""Measure actual APK compressed/uncompressed payloads without deleting codecs or ABIs."""
import collections
import json
import pathlib
import sys
import zipfile

apk = pathlib.Path(sys.argv[1])
groups = collections.defaultdict(lambda: {"compressed": 0, "uncompressed": 0, "files": 0})
with zipfile.ZipFile(apk) as z:
    entries = [entry for entry in z.infolist() if not entry.is_dir()]
    for entry in entries:
        parts = entry.filename.split("/")
        group = "lib/" + parts[1] if len(parts) > 2 and parts[0] == "lib" else (
            "dex" if entry.filename.endswith(".dex") else parts[0])
        g = groups[group]
        g["compressed"] += entry.compress_size
        g["uncompressed"] += entry.file_size
        g["files"] += 1
    report = {"apk_bytes": apk.stat().st_size, "groups": dict(groups),
              "largest_entries": [{"path": e.filename, "compressed": e.compress_size,
                                   "uncompressed": e.file_size}
                                  for e in sorted(entries, key=lambda x: x.compress_size, reverse=True)[:25]]}
print(json.dumps(report, ensure_ascii=False, indent=2))
