# QA168: model laboratory

All 11 fixed production model keys and two QA-only candidates are included in the same native benchmark. No production model indices, default selections or download options change. New experimental weights must match the published SHA-256 and exact size from pinned repository metadata before inference. No token, credentials, private chat or paid runner.

- LFM2.5-350M INT4: https://huggingface.co/litert-community/LFM2.5-350M (published 247.7 MB)
- LFM2-700M INT4: https://huggingface.co/litert-community/LFM2-700M (published 480.8 MB)

Both report LiteRT-LM 0.18 compatibility on other platforms; Russian quality and our Android compatibility are unverified. If metadata or checksum differs, the job fails closed. Models are never auto-downloaded by the production app.

Each independent job runs the same four excerpts in direct and production staged mode plus a mixed archive with four distinct IDs. Preserve actual outputs, offline verification, coverage, citation counts and latency. Technical execution success does not imply semantic quality; failed model startup is NOT a zero-quality score. Emulator RAM differs by model; latency comparisons are not physical-phone benchmarks.

The 4 excerpts are 2,286 characters, not the entire novel. A larger held-out corpus is still necessary. Do not select a model by lexical recall alone; inspect errors, contradictions, attribution, repetition, and omitted facts.

Catalog keys: qwen06, qwen17, gemma4community, qwen3508, qwen352, lfm2526, huihui352, gemma4skillsafe, qwen06q4, qwen2515, gemmae2baltprobe.
