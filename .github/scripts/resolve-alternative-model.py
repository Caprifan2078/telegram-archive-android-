#!/usr/bin/env python3
"""Resolve only allowlisted public QA artifacts. Fail closed before downloading."""
import json
import os
import pathlib
import re
import sys
import urllib.request

CANDIDATES = {
    "lfm350int4probe": ("litert-community/LFM2.5-350M", "LFM2.5-350M_int4.litertlm"),
    "lfm12int4probe": ("litert-community/LFM2.5-1.2B-Instruct", "LFM2.5-1.2B-Instruct_int4.litertlm"),
    "lfm12int8probe": ("litert-community/LFM2.5-1.2B-Instruct", "LFM2.5-1.2B-Instruct_int8.litertlm"),
    "qwen205probe": ("litert-community/Qwen2-0.5B-Instruct", "Qwen2_0.5B_Instruct.litertlm"),
    "smol360probe": ("litert-community/SmolLM2-360M-Instruct", "SmolLM2_360M_instruct.litertlm"),
}

def resolve(model, getter):
    repo, filename = CANDIDATES[model]
    data = getter("https://huggingface.co/api/models/" + repo + "?blobs=true")
    revision = data.get("sha", "")
    if data.get("id") != repo or data.get("private") or data.get("gated") or not re.fullmatch("[a-f0-9]{40}", revision):
        raise ValueError("Candidate is not a public fixed revision")
    files = [f for f in data.get("siblings", []) if f.get("rfilename") == filename]
    if len(files) != 1:
        raise ValueError("Exact candidate artifact not found")
    f = files[0]
    lfs = f.get("lfs") or {}
    digest = lfs.get("sha256", "")
    size = f.get("size", lfs.get("size", 0))
    if not isinstance(size, int) or not 0 < size <= 2_000_000_000 or lfs.get("size", size) != size or not re.fullmatch("[a-f0-9]{64}", digest):
        raise ValueError("Missing or inconsistent model integrity metadata")
    return dict(repo=repo, revision=revision, file=filename, sha256=digest, size=size)

def fetch(url):
    with urllib.request.urlopen(url, timeout=40) as response:
        return json.load(response)

if __name__ == "__main__":
    spec = resolve(sys.argv[1], fetch)
    out = pathlib.Path("app/build/ui-audit")
    out.mkdir(parents=True, exist_ok=True)
    (out / "candidate-identity.json").write_text(json.dumps(spec, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(spec))
    with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as f:
        for key, field in (("PROBE_REVISION", "revision"), ("PROBE_SHA", "sha256"), ("PROBE_FILE", "file"), ("PROBE_SIZE", "size")):
            f.write(key + "=" + str(spec[field]) + "\n")
