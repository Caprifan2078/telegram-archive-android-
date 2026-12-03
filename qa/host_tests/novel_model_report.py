#!/usr/bin/env python3
"""Summarize public-domain native benchmark artifacts without treating failures as zero scores."""
import argparse
import json
from pathlib import Path
import re

PROBES = ("lfm350q4probe", "lfm700q4probe")
SINGLE = ("completed", "direct_units", "direct_with_id", "staged_units",
          "staged_with_id", "expanded_units", "expanded_with_id", "accessible_units", "accessible_with_id")
MIXED = ("compact", "expanded", "accessible", "expanded_correct_id", "cited_sources")


def keys(catalog):
    found = re.findall(r'new Model\("([a-z0-9]+)",', catalog)
    all_keys = found + list(PROBES)
    if not found or len(set(all_keys)) != len(all_keys):
        raise ValueError("Missing or duplicate model keys")
    return all_keys


def parse_ratios(line, names):
    fields = dict(re.findall(r"\b([a-z_]+)=([^\s]+)", line))
    result = {}
    for key in names:
        match = re.fullmatch(r"(\d{1,5})/(\d{1,5})", fields.get(key, ""))
        if not match:
            raise ValueError("Missing or invalid metric: " + key)
        n, d = map(int, match.groups())
        if d == 0 or n > d:
            raise ValueError("Impossible metric: " + key)
        result[key] = [n, d]
    return result, fields


def read_tail(path, cap=2_000_000):
    with path.open("rb") as f:
        f.seek(max(0, path.stat().st_size - cap))
        return f.read(cap).decode("utf-8", errors="replace")


def result_for(root, model):
    result = {"model": model, "status": "no artifact", "single": None, "mixed": None, "offline": None, "exit": None}
    folder = root / ("qa168-summary-" + model)
    if not folder.is_dir():
        return result
    streams = list(folder.rglob("novel-summary-stream.txt"))
    exits = list(folder.rglob("benchmark-exit-code.txt"))
    if len(exits) == 1:
        value = read_tail(exits[0], 32).strip()
        if re.fullmatch(r"\d{1,3}", value) and int(value) <= 255:
            result["exit"] = int(value)
    result["status"] = "execution failed" if result["exit"] not in (None, 0) else "incomplete report"
    if len(streams) != 1:
        return result
    single, mixed = [], []
    for line in read_tail(streams[0]).splitlines():
        if "NovelSummaryQA:" not in line:
            continue
        payload = line.split("NovelSummaryQA:", 1)[1].strip()
        if payload.startswith("model=" + model + " SUMMARY "):
            single.append(payload)
        if payload.startswith("MIXED_SUMMARY "):
            mixed.append(payload)
    try:
        if single:
            result["single"], fields = parse_ratios(single[-1], SINGLE)
            result["offline"] = fields.get("offline_verified") == "true"
        if mixed:
            result["mixed"], _ = parse_ratios(mixed[-1], MIXED)
        if (result["exit"] == 0 and result["offline"] and result["single"] and result["mixed"]
                and result["single"]["completed"] == [8, 8]):
            result["status"] = "completed (lexical metrics)"
    except ValueError:
        result["status"] = "invalid report"
    return result


def cell(section, key):
    ratio = (section or {}).get(key)
    return f"{ratio[0]}/{ratio[1]}" if ratio else "—"


def markdown(results):
    lines = ["# Native novel model comparison", "", "Lexical coverage is not semantic factuality. Missing or failed executions are not zero scores.",
             "Emulator memory profiles differ; these are not physical-phone measurements.", "",
             "| Model | Execution | Offline | Direct | Compact | Expanded | All notes | Mixed expanded | Mixed correct ID |",
             "|---|---|---|---:|---:|---:|---:|---:|---:|"]
    for r in results:
        s, m = r["single"], r["mixed"]
        offline = {True: "yes", False: "no", None: "—"}[r["offline"]]
        lines.append("| " + " | ".join([r["model"], r["status"], offline, cell(s, "direct_units"),
            cell(s, "staged_units"), cell(s, "expanded_units"), cell(s, "accessible_units"),
            cell(m, "expanded"), cell(m, "expanded_correct_id")]) + " |")
    return "\n".join(lines) + "\n"


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("root", type=Path)
    p.add_argument("catalog", type=Path)
    p.add_argument("output", type=Path)
    a = p.parse_args()
    results = [result_for(a.root, k) for k in keys(a.catalog.read_text(encoding="utf-8"))]
    a.output.mkdir(parents=True, exist_ok=True)
    (a.output / "models.json").write_text(json.dumps(results, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    (a.output / "models.md").write_text(markdown(results), encoding="utf-8")
    print(markdown(results), end="")


if __name__ == "__main__":
    main()
