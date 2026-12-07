# QA292 — состояние PDF и голосовых, 7 декабря 2026

## Готовая сборка
QA274 0.52-qa274-preview, ARM64, source ba6b9fbe42e907fd43d2951070e99c2a62b9ef30.
https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47740737752/artifacts/16026718186
9/9 jobs success; 412/412 основного аудита, 5/5 native UI/IPC, 4/4 восстановления, 24/24 декодирований. Независимый пакет. Не удалять предыдущую установку. QA275+ не входит.

## QA288, source d4833b2b1499aef51d6730ce8533361b16361e7e
Run 47755517980, rerun failed jobs accepted after initial Maven HTTP 429; host and prepare passed.
Job 146618088664: 14/14 PDF/vision Android tests, 18 paired exports.
Unique legacy/direct/optimized total median 1264.83231/1223.243457/894.187572 ms (-29.30% vs legacy).
Repeated legacy/direct/optimized 1264.894863/1649.150652/227.822985 ms (5.55x vs legacy).
Synthetic 24 messages/30 previews, no general physical phone speed claim.
Job 146618088744: v4 restoration 2/2, 12/12 decode, 11/12 quality pass, WER15/120=12.50%, CER12/574=2.09%, RTF .6609.
Job 146618088795: picker 1/1 passed; other UI 5/6. InlineTranscriptRegressionTest.cacheSurvivesReopeningAndDoesNotNeedSource failed assertion "Editor must return only with the durable correction" after retry and immediate hardware Back. Native v3 recovery/inline benchmark not reached. Root cause of Back failure unproven; possible dialog/IME dispatch. Do not waive gate or claim QA288 APK. Audit shard1 passed; others still running/queued at checkpoint.

## QA289 — PDF readback
Source a06588ee384e1ce49fe29938d50e98d227d8617a, PR310, run 47816268301, job146619133493 success, 8/8 Android, JVM and compilation passed.
Explicit wt mode + bounded byte-for-byte comparison of written destination with private staged file. Reject corrupt, truncated, stale suffix, inaccessible readback. Real FileProvider test replaces 4 MiB synthetic file and reopens PDF. Does not provide rollback after destination writing starts or guarantee against future provider mutation.
Local exact blobs 933fd9c360277c93946a26c0b3788ac4a6fdcb6b / aa43c7925aaa0776c669eae9e40da2fc58795447 compiled with javac. 2801 local fault/cancel scenarios passed. Warm local filesystem 64 MiB median Files.copy 10.80ms vs checked copy 65.26ms, five paired measurements, different copy implementations; not Android/SAF performance.

## QA290 — source changes during export
Source 46735e7c2f98aed0505063e5ecf72cdec5d4597d, PR311, run 47816583519, job146620194185 success, 2/2 Android, JVM/compile passed.
Count messages + attachments before/after cursor consumption; append-only reimport changes abort before serialization, retry works. No long write transaction, no migration. Counts cannot detect same-count external modifications, DB replacement or media-file mutation; not a universal snapshot.

## QA291 — Activity lifecycle
Source 6d283b662d1723de95dec05fcbe50d365de061ae, PR312, run 47817283744 pending.
Process-wide identity-safe lease prevents overlap after recreation; missing source DB rejected before opening MessageDb; old operation can complete across Activity recreation. New screen offers busy/cancel dialog rather than live progress. No process-death persistence. Exact lease blob 8ff92ffe333f14049c788223623c6778203cd1ca passed local 20,000 competing acquisition races and 20,000 stale-owner release checks. Actual recreate/queued worker and missing archive tests awaiting CI.

## QA292 — explicit durable save and return
Source 133885d4a19e947d5f141a75befe2efe2afd81d1, PR313, run 47817796593 pending.
Adds explicit "Сохранить и вернуться" action to correction dialog, deferred exit only on durable success; preserves Apply and system Back guard. Actual SQLite fault test checks Apply failure, Back discard confirmation, save-and-return failure stays open, then successful retry updates inline cache. Original immediate hardware Back UI sequence replaced by new explicit user action; deterministic exit-gate tests still exercise pending-write Back. Do not misrepresent as proof of original key-event fix. Native workflow repeats picker+6 UI/IPC/repair tests with extra diagnostics. No model downloads in this focused test.

## Next
Check exact QA291/292 CI. Inspect logs if fail. Finish remaining QA288 audits for regression evidence; do not rerun known failing old native job without source fix. Next integrated preview must include QA289–292 and full native/renderer/cancellation/source/lifecycle gates on exact candidate. Keep main unchanged; no release or paid runners. Physical ARM64 device still untested; no personal archive data in public fixtures.
