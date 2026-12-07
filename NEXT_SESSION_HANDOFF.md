## 08.12.2026 — QA329 full candidate and separate preview reuse

QA327 exact run 47928393471 21/21 Android, 535/535 JVM; QA328 47929322294 22/22 Android, 535/535 JVM, 533570 host assertions. Downloaded artifacts 16107664768/16107729051, zip CRC verified, XML unique test cases all pass/no skipped, new DocumentFolderCacheRegressionTest present. QA326 47928102849 failed on repeated Maven 429 before project configuration; sibling branch cache explicitly missing. QA329 cumulative commit 957cd8cff30639126db8cb82ae64d34aaec92519 on existing PR #328 branch, run 47946582802. Same workflow path/job to reuse warmed Gradle home, separate base cache save before native warmup, 125 unique actual test classes (verified tree), all previous gates retained. Host and ordinary preparation passed; native warm-up running at checkpoint. No final APK yet.

Separate PR #329 media-preview-reuse production commit 1a6032237a1f12d9dfb25c2e4516e28c6c924be5, run 47947033440. Duration binding lease cancels obsolete queued requests before source access/decoder, including RecyclerView rebinding and recycling; thumbnail worker rechecks cache after prefetch and never recycles shared bitmap. Exact MediaPreviewWork blob e53a69d833bd0257254464dca0a11d4053571840 verified by local git hash-object, javac --release 17; 1000 controlled two-worker rounds PASS, 31000 obsolete bindings rejected, 1000 current bindings preserved. Host harness committed at qa/host_tests/PreviewLeaseHostCheck.java. Actual Activity test blocks both workers and verifies one source read + exact prefetched Bitmap identity. Android result pending. No phone latency or simultaneous decode dedup claim. Separate from QA329 full gate (PR #328). Next: inspect both runs; deliver QA329 ARM64 only if exact full gate passed, then integrate preview reuse if tested. Main untouched.

## 08.12.2026 — QA329 cumulative storage and same-branch dependency reuse

QA327 run 47928393471: 21/21 Android, JVM PASS. QA328 run 47929322294: 22/22 Android, JVM PASS; host 533570 checks repeated successfully. QA326 47928102849 failed before compilation after three Maven HTTP 429 attempts, explicit sibling cache miss. QA329 keeps PR #328 branch and original workflow file/job settings to reuse successful Gradle home cache; full 125-class suite includes new SAF cache test, focused 11 classes, all PDF/native/startup gates retained. Separate base dependency snapshot before native warm-up, no new repository source. Preview id manualqa32920261208. Next: verify actual cache restoration, preparation, full reports and APK signature/SHA. No physical phone test or main/release. Older QA274 available independently.


Verified exact committed helper and host harness blobs after push: 8bb9e82e0f13976e83565afdcad9bfac5f6dfbff / 18d7c70bbae51142887f84aa8e21e0b9fb883e41. Production commit 7051290c753bab2b7db9cff2181b28044b19f2e9, targeted run 47929322294. QA326 and QA327 still executing at last check. Downloaded prior QA274 ARM64 preview artifact 16026718186 from successful full CI 47740737752. APK 52,361,386 bytes; SHA256 300319a3246e6a9bfeb6c0cc934162e44c675e278908621a640a9ec482c178d3 exactly matches CI and SHA256SUMS.txt; ZIP integrity passed, actual libs only arm64-v8a (LiteRT LM + Sherpa), source ba6b9fbe42e907fd43d2951070e99c2a62b9ef30. CI apksigner v2 true, package org.openarchive.telegram.qa.manualqa27420261207, version 0.52-qa274-preview. User given older independently installed preview, not QA326 and not a stable update. Physical phone not tested. No new full run triggered by this documentation update.

## 08.12.2026 — QA328 SAF prefix cache

QA326 run 47928102849 and QA327 47928393471 in progress at start. Recompiled exact QA327 ArchiveMagicProbe, TemporaryArchiveCopy and committed ProbeHostCheck blobs locally, 20980 checks PASS, old EOF negative control reproduced five times. QA328 bounded FolderIdCache (2048 entries/524288 UTF-16 code units), local Java 17 host 533570 assertions PASS. New Android resolver test uses synthetic listing override with actual URI handling and 2200 directories; full real SAF pipe/ZIP/RAR/7z/import suite also selected. Separate branch, no main/release. Cold-folder eviction may cost a provider re-query, separate child-list cache is unchanged. No claim about total heap bound or actual phone speed. Keep QA326 preview independently, integrate QA327/328 only after tests. 

## 08.12.2026 — QA326 CI fixes and independent QA327 source hardening

QA324 exact run 47918016723: focused 15/15 PASS, host/prepare/PDF/v4 PASS, all four broad audits failed before tests (/usr/bin/sh split multiline if; no Android product failure recorded); v3 mergeNativeLibs failed Maven HTTP 429 on Kotlin/Gson/coroutines. QA325 exact ca79429cca643039e52fbcf1039a691477e3cb2a run 47918969614 PASS, XML 530/530 JVM (107 suites), 9/9 Android; screenshots from artifact 16103603820 visually inspected: 3 photos no rail, 80 videos rail remains. Synthetic missing file paths intentionally show no preview. QA326 includes #325, PR #326 initial 8706f21 host harness failed unlink after invalid shard; corrected 09a508deac045e0283ca40eedb83cf9c5a362f04 run 47928102849. Host PASS five CI regression groups, 62 touch sizing, 320 model recovery, 1M LRU, 20k PDF cancel/commit races, 262144 exit-gate sequences. Prepare in progress last check. One-line Bash wrapper, serialized native dependencies, strict 429-specific retry; all original Android/PDF/native/startup gates retained. No APK yet.

QA327 separate branch PR #327 production 6d6d73015053ec3d3f4c590ba127533d98333552, run 47928393471. ArchiveMagicProbe rejects zero/invalid length and checks interruption; five decoder loops reject no progress; TemporaryArchiveCopy checks cancellation at EOF. Host exact blobs a6f290e0699286a996d419a79c8d1143a5faa426 and ab1a05e4ccf0a410031aa1d1cf76b26f1421f2ec verified by git hash-object; Java 17 20,980 checks PASS (432 fragmented/truncated magic cases, 10,000 seeded random inputs, 48 zero reads and 48 interrupts, five old EOF negative controls and five new EOF cancellation checks; some scenarios count multiple assertions). Original old code incorrectly returned success at EOF cancellation in all five cases. Host harness now committed, run with bash qa/host_tests/run-archive-probe-host.sh (requires parent history). Android 21 import/cancellation suite and JVM pending. No claim to timeout a read that never returns. QA327 not in QA326. Next: verify QA326 actual full gate/preview; keep baseline; inspect QA327 test reports and integrate only if validated. Main unchanged; no release or real user data.

## 08.12.2026 — QA326 integrated gallery and CI reliability

QA324 run 47918016723 focused 15/15 passed (reading/rotation/analytics), host/prepare/PDF/v4 success. All four audit jobs failed before tests due malformed multiline shell in emulator action; v3 failed dependency resolution Maven 429, not native runtime. QA325 run 47918969614: 9/9 Android and JVM passed, includes viewport-aware rail. QA326 single Bash wrapper, serialized full native dependency warm-up, bounded Maven 429-only retry with regression checks. Full 124 classes retained and 19 PDF/native/host/JVM/startup gates, isolated ARM64 package. Next verify actual QA325 screenshots, QA326 host/prepare/focused and full exact revision, do not report APK before artifact. No physical phone claim.

## 07.12.2026 — QA324 exact integrated candidate and gallery UX follow-up

QA324 PR #324, code e37aad65722d8f6c1124c798eec63ba7bb9ba77a, run 47918016723. Host and prepare passed; focused Android still executing at last check. QA324 uses same revision focused gate before full 124-class audit, 19 PDF, native v3/v4 and cold-start; preview isolated and only after all gates. Verified static inventory: 124 unique classes, all exist, none removed from QA319 (123), added AnalyticsReadCancellationTest. QaVisibleTouch exact blob 7d6e2aab587776721242e8e963e9d7aaf339264b host javac --release 17 with minimal UI API mocks: 1007/1007 control-flow cases, no actual Android claim. Four test classes changed; no retry of actions, assertions retained. 

Actual downloaded QA319 shard 1 artifact 16100587009: 79 tests, 1 failure; XML stack Assert.failNotNull -> UiObject2.hashCode -> StaleObjectException at Qa01ReadingPositionTest.java:96. A nonnull foreign accessibility node was observed; this is not definitive evidence of wrong rendered content or saved ID. QA322 focused artifact 16104265736: 14/15, measured anchor and both cancellation tests passed, only rotation after background (Qa00RotationLifecycleTest.java:60 -> require():27 -> getVisibleBounds()) stale. All 27 real QA319 screenshots inspected (home, import, chat, gallery, analytics, chronology, notes, search, multi-chat). QA319 screenshot 08-media showed redundant seek rail for 3 files; many card outlines/padded labels, not established functional regressions. Do not interpret QA319 screenshots as QA324 screenshots.

Separate QA325 PR #325, production commit ca79429cca643039e52fbcf1039a691477e3cb2a, run 47918969614. Hide fast rail only when complete gallery has no vertical scroll; incomplete or scrollable windows retain it. Stable gutter remains. Pure production MediaGalleryState blob c0bede58cb63aef0ca67f4eee2cbe6af49dd4fc7, host Java 17 passed 707406 policy checks including extreme totals; only 99 complete-fit multi-file states changed. Actual Android fixture 3 photos/80 videos/deep seek/3 photos and real screenshots pending. QA325 not included in QA324. Do not merge into baseline until tested. No main changes/releases/user data.

Next: download exact QA324 focused XML and full reports/startup/ARM64 artifact if successful; verify package, SHA, physical manual test separately. Inspect actual QA325 screenshots before integration; keep working QA324 baseline independent if ready.

## 07.12.2026 — QA324 stable UI gate

QA322 focused run 47915695179: 14/15, only rotation test StaleObjectException; reading-anchor and analytics cancellation tests passed. QA323 run 47916610928 blocked as intended. QA324 replaces flaky node acquisition in four reading/rotation tests with QaVisibleTouch; no weakening of outcome assertions or retries of click/test. Same-commit focused job then complete 124-class Android + PDF/native/host/JVM gate, isolated ARM64 APK only on success. Production code unchanged from #322 except independent package/version. Next: inspect focused job and per-test report; full CI/startup/preview when complete. Main untouched.

## 07.12.2026 — QA323 integrated gate after reading anchor repair

Latest branch qa/qa323-integrated-reading-storage-preview-20261207 (QA323), parent #322 6421f9eb4f177c07e23bead3c780f6ef9b10aaae. QA319 run 47907507337: 408/409 core, 19/19 PDF, both native model gates passed (12/12 clips per model), sole failure stale UIAutomator node in Qa01ReadingPositionTest, APK skipped. #321 run 47908366267: 21/21 Android and JVM success. #320 run 47907906520: Maven 429 before compile, not a product failure. #322 fixes independent source-confirmed early pending anchor reset and rotation during loading, re-resolves pending ID in page read, restores at pre-draw, strengthens real-touch test and runs analytics tests. Focused run 47915695179. QA323 requires that exact gate to pass, then runs all 124 classes and separate 19 PDF/native/host/JVM, five cold-process startup samples. New isolated APK only if full checks pass. No main or release.

Verified QA319 metrics Android API35: 10k import 547.9ms, 100k 7356ms; 10k search p95 1.918ms; analytics p95 248.197ms; gallery 40k attachments first page legacy 2.641448ms -> indexed .160952ms, deep 19.718189 -> 3.367057ms; PDF unique 1556.313 ->1095.026ms, repeated 2362.741 ->450.543ms. GigaAM v3 WER 14.17%, CER 3.48%, RTF .4599, PSS 306.5 MiB; v4 WER 12.50%, CER 2.09%, RTF .8162, PSS 338 MiB; 12 clips each, v3 remains default. These are emulator/synthetic measurements, not physical-phone guarantees.

Next: verify focused and integrated exact run outcomes; inspect screenshots and startup JSON if available; do not claim final APK before artifact exists. Keep user data and installed app separate.

## 07.12.2026 — QA319 integrated gate + analytics cancellation + dynamic import space

Latest production commit `1f01d2effcef4e0a4070b3b28db657488c37d358`, branch `qa/import-dynamic-space-guard-20261207`, PR #321. This candidate stacks PR #320 (`a200051a9624beb30a1e747b2ef7a4f3e700d787`) over PR #319 (`2889e40a018d7f1e469f2b179611da996eac080b`). Main untouched. Previous #317 and #318 now confirmed green: run 47904226739 = 5 Android tests, run 47904764440 = app compile and JVM regressions on exact production `7925a40`.

- QA319 run 47907507337 is executing; host and prepare passed; 123 classes, 19 measured PDF tests, QA292 corrected native gate, actual v3/v4 recovery and inference, gated isolated ARM64 APK. No APK confirmed. QA319 does **not** include subsequent #320/#321 changes.
- #320 run 47907906520: cancellation of obsolete analytics with Android CancellationSignal in every read stage, no partial report, no writes. Real Activity cancellation and actual DB pre-cancel/fresh report tests authored; CI not yet complete.
- #321 run 47908366267: shared temporary-copy guard for four ZIP/7z/RAR paths, fixed initial reserve, around 16 MiB recheck, 60 GiB cap, cancellation and zero-progress detection. Exact local helper blob 5dee83dab30b48d43ffe7e840bc434a23bbbd12c compiled --release 17, 250 successful synthetic streams and 104 rejection cases including virtual 60 GiB. Host cached file copy A/B, 128 MiB, 12 balanced pairs: old 34.733 ms vs guarded 35.426 ms median (+1.99%); no fsync, no Android/disk-speed claim. First unbalanced 7-pair experiment had strong order effect and was not used as estimate. New CI tests actual archives, five JVM cases, pending. Guard cannot guarantee reserve against unrelated writes between checks.
- Next: read all three run results and exact job logs; repair failures rather than waive gates. If QA319 passes, retain its distinct preview APK as the tested baseline, integrate #320/#321 only after focused passes and rerun full gate on the final source. Measure physical cold start, frame timings, real multi-GiB storage, download and upgrade on a copy. Do not claim physical verification or stable release.

## 07.12.2026 — Viewer loading and model download (current candidate)

Continue from branch `qa/perf-giga4-download-resume-20261207` / PR #318. Latest production commit `7925a40f821f86a22a142ae1761319f7b040d2b7`; subsequent handoff-only commit does not modify code. Stacked on PR #317 (3abfbf5fafaafaa36f7f3e038de568fd79321c85), then #316 (f836d4943d1470991988b27450336e858a604a26). Main untouched; no release.

Verified prior GitHub CI: #314 run 47820294914 passed 12 Android tests; #315 run 47821309837 passed 8; #316 run 47822281374 succeeded compile and search/page Android regression. QA292 run 47817796593 succeeded on ancestor 133885d4a19e947d5f141a75befe2efe2afd81d1; QA288 integrated run 47755517980 failed, no certified cumulative APK.

New code: home avatar bitmap decoding uses existing HomePreviewQueue and circular cache; fixed-size initials until background result, stale generation/current preference checked. GigaAM v4 pinned assets use shared bounded Range retries and full SHA-256 with stage/old model recovery unchanged. Worker interruption and cancellation checked during transfer, hashing and before publication. Local Java 21 harness compiled exact downloader blob 30e6f84a0fd5d8a9323695506cfadd3e2a876784 (git hash-object verified), simulated HTTP: 102 success and 7 failure scenarios passed; 8,757,557 bytes avoided retransmission in synthetic Range cases; no live CDN, Android or actual model inference measured. The initial 102+6 pass was followed by interruption fix and rerun. Android instrumentation/JVM workflows authored for #317/#318 but GitHub returned no runs at check; cannot claim started. Environment lacks adb/Gradle and direct GitHub network; no workflow dispatch tool available. Verify actual CI, then integrate on separate preview branch only; test physical device, cold-start/frame timings, real v4 CDN and model installation/inference, large imports, recovery and all existing regressions. Do not remove integrity gates or overwrite an installed app.

## 06.12.2026 — QA251 PASS; следующий этап QA252 GigaAM v4

**Продолжать с ветки:** `qa/qa251-gigaam-human-quality-gate-20261206`, с её текущего latest HEAD. Код, проверенный QA251, HEAD `4db55e1ca4930352a051a65883042d42d25ebfa7`; все последующие коммиты в этой ветке меняли только документы. PR [#273](https://github.com/Caprifan2078/telegram-archive-android-/pull/273) открыт, не слит.

**QA250 подтверждён:** commit `43f772a56fab262bcc63afcf068746fbf14466e9`, PR #272 открыт; QA249 PR #271 также открыт. CI [47554968589](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47554968589): 409/409 Android API35 emulator tests (91+72+169+77), 464/464 JVM, 0 skipped/failures. ARM64 manual preview собрана, v2 signature, package/version/label/ABI проверены. APK package `org.openarchive.telegram.qa.manualqa25020261205`, versionName `0.52-qa250-preview`, SHA-256 `07a36c46ddf7462d56cea9810bd82285e46edb69f3b027a1a6f61c5d818eaaad`. Отдельный applicationId и временный CI signing key; не совместимое обновление старой установки.

**QA251 подтверждён:** CI [47601763246](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47601763246) SUCCESS. JVM XML: 464/464; целевые Android instrumentation: 2/2; 0 failures/errors/skips. GigaAM v3 на SOVA RuDevices: 12/12 completed, 0 decoder failures, 11/12 per-clip pass, micro WER 14.17%, CER 3.48%, RTF 0.5275. Long A/B: fixed 3/3, WER 15.00%, CER 4.07%, RTF 0.2365; adaptive 3/3, WER 12.78%, CER 3.19%, RTF 0.2343. Adaptive хуже на первом файле, но выигрывает в агрегате. Это пилот на 12 клипах, не универсальная ASR-сертификация. Методика: `docs/qa/QA251_GIGAAM_HUMAN_RUSSIAN_GATE_RU.md`.

**Следующая работа — QA252: GigaAM v4 side-by-side, не менять default заранее.**
- Официальный GigaAM repo сообщает GigaAM-v4 (2026-11): Zapformer, RU+EN, streaming 160/320/640 ms, native VAD; вендор заявляет около 35% улучшения WER относительно v3. Это claim производителя, проверять на нашем корпусе.
- Найден Community Sherpa-ONNX NeMo-transducer export, заявлено тестирование с Sherpa-ONNX 2.0.3 (та же версия AAR в приложении), offline RU+EN, 64 mel bins, MIT. HuggingFace repo `Dmitriy-yiu/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28`, immutable revision `c31066d47cb52bca492b1f770c087fe95cdbe913`. Files: encoder.int8.onnx 240,077,125 bytes SHA256 `fb46dc31e87e4984dae9a2505dceb2cb9bf7b45dc12992dd09425dc0a773ce9d`; decoder.onnx 4,600,143 bytes SHA256 `af4b2b18119edd8886f7f1707e425fdf6d33b04fecee10694946c097b75073d2`; joiner.onnx 2,712,927 bytes SHA256 `5dd00da87105cefba92ee239a04d6e1fdb8b22c3e8240223aa435da732828aee`; tokens.txt 9,982 bytes SHA256 `4af4f59269ff664ea6a55838b12fa0cb5e07bd5e019202b4d38b3fbc9275e923`.
- Model conversion is unofficial; source GigaAM-v4 MIT. Download only ONNX/token files, do not execute conversion code. Use immutable revision and verify every SHA256.
- Add candidate as opt-in/test-only model. Keep GigaAM v3 default until v4 passes same 12 RU clips, English FLEURS clips, long audio and decoder stability. Measure RAM/PSS, free memory floor, disk use, cold load, RTF on x86_64 emulator; physical ARM64 remains a separate required check.
- Independent long-call benchmark reports v4 can be worse than v3 on its meeting corpus; therefore no automatic upgrade based on vendor WER alone.

**Не подтверждено:** QA250 APK на физическом ARM64 телефоне; совместимость подписи со старой пользовательской APK и обновление с сохранением данных; полный пользовательский прогон реального архива. Не устанавливать QA250 preview поверх старой установки. Ручной тест архива проводить только на копии. Пользовательские Telegram-архивы в GitHub/CI не передавать.

**Документы обновлены:** README, WORK_LOG, TEST_REPORT, BUG_STATUS, PROJECT_PASSPORT, docs/STATUS_RU и QA251 gate note. Исторические записи ниже сохранены; продолжать с этого блока, не сбрасывать проект и не менять `main`.


## 19.11.2026 — QA UX-структура, безопасная корзина (продолжение)

**Рабочая ветка:** `qa/ux-structure-trash-20261118`. **Текущий код/тесты:** `c1ec5856cb2ed3ef5fefffd751894b1a49e14a59`. **`main` не трогать**, SHA `3d9c1a43842f8667b203c8b7bf62b4106cb5a79e`.

**Внесено:** компактный список чатов + предпросмотр последнего сообщения только из локальных SQLite (без создания или изменения баз); сравнение двух чатов опущено вниз в раскрываемый блок; последовательные сообщения одного отправителя объединяются визуально, без повторения аватаров/имён; один информационный лист чата с аватаром, переименованием, закреплением, скрытием и перемещением в корзину; в хронологии реальная вертикальная лента событий с датой сообщения; `MessageDb.messageDate` — только чтение.

**Корзина:** пары `archive_registry` / `archive_trash` записываются одним синхронным `SharedPreferences.commit()`, локальные SQLite/источники/аватары НЕ удаляются. Кнопки восстановления видимы через `setView`, без сочетания `setMessage` + `setItems`, которое ранее скрывало выбор. Перенос сохраняет пользовательские настройки чата; восстановление снимает скрытие, чтобы запись была найдена. Некорректный JSON корзины -> fail-closed. Старые исключённые из списка чаты из более ранних версий автоматически не восстанавливаются, так как для них уже нет исходных метаданных. `ArchiveBackup.requireEmptyChatTrash` и `FullBackup` намеренно блокируют неполный экспорт, пока в корзине остаются записи; перед переносом между устройствами восстановить их в основной список.

**Тесты:** создан `QaTrashRestoreRegressionTest` (сохранность SQLite, реальная UI-кнопка восстановления, повреждённый JSON fail-closed, запрет неполной резервной копии). [RED 44447944739](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44447944739): 24 из 25 PASS, старый тест скрытия чата проверял флаг до стабилизации нового окна; проверка усилена ожиданием и проверкой реального нажатия. **[GREEN 44448957237](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44448957237): 25/25 Android 11 PASS, 0 skipped, 0 failed; ещё один visual screenshot test PASS и 11/11 кадров сохранены.** Gradle/JVM, apksigner, package ID и отсутствие INTERNET разрешения подтверждены CI. Кодовый SHA `c1ec5856cb2ed3ef5fefffd751894b1a49e14a59`.

**Тестовый APK:** artifact GitHub `14494982223`, package `org.openarchive.telegram.qa.uistruct20261118`, versionCode 51 / versionName 0.51, SHA-256 `4156ca0d7b098cad6e8ec6f043368fb583c942957f3f85d3e21e44e253d1133a`, build date 19 Nov 2026. Пакет подписан временным CI debug-ключом и не является гарантированным обновлением ранее установленной QA. Screenshot artifact `14495575210`, 11 PNG с вымышленными переписками.

**Ограничения:** Android 11 эмулятор и синтетические чаты; интерфейс не валидирован на реальном телефоне; отдельный `uiStructureQa` package и временная подпись CI не гарантируют обновления поверх старой APK. Никакие реальные пользовательские файлы не затронуты. После успешного теста проверить 11 новых скриншотов и сохранить ровно одну verified APK, без изменения `main`.

---

## 18.11.2026 — UI polish: проверенная контрольная точка

**Активная QA-ветка:** `qa/ui-polish-20261118`, кодовый коммит `fbc2e8c983f8f07fcd5c99d64235fd42943efd64`, основана на `qa/ui-chat-navigation-20261118` (21c0d7ff). **Не изменять `main`** (проверенный SHA `3d9c1a43842f8667b203c8b7bf62b4106cb5a79e`). Версия `0.51 QA`.

**Реально исправлено:** `MainActivity.java`: уплотнены шапка/вкладки/сообщения, выбор даты перенесён из постоянной панели в меню чата, статус-подсказка скрывается в заполненном чате; для пустой медиатеки — отдельное действие повторного импорта и отсутствие бесполезного пагинатора; аналитика начинается с трёх KPI (сообщения/люди/медиа), длинная методика/подробности раскрываются отдельно; в Хронологии по умолчанию два действия, инструкция свернута, дублированный empty-state/техническая строка удалены; пузыри сообщений стали приглушёнными, а пункты меню получили разные семантические Android-иконки. `styles.xml`: единая тёмная тема для AlertDialog.

**Тесты:** [GitHub Actions 44224889929](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44224889929) — 15/15 Android и визуальный захват 11/11, CI SUCCESS для первой версии оформления. **Окончательный [GREEN 44226151954](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44226151954)** — код SHA `fbc2e8c9`, `15/15 Android PASS`, 0 skipped, 0 failed; отдельный screenshot-тест PASS и 11/11 экранов выведены через MediaStore; сборка, JVM, apksigner и package-id проверены.

**Тестовая APK:** артефакт GitHub Actions `14393118058`, package `org.openarchive.telegram.qa.uipolish20261118`, SHA-256 `e5e02d81ac25780527ca0374d5073af071c5a3e9c04fd45dd2d78c6f9eb55949`, размер 3 627 976 байт. Важное: отдельный application ID и временный CI debug-сертификат; старые APK/данные не заменять и не удалять.

**Известные ограничения:** смоделированные переписки и Android 11, **не реальный телефон**; длинная карточка Wrapped и несколько продвинутых экранов всё ещё могут быть перегружены. Поведение на маленьких экранах, больших архивах, доступность и полная визуальная доработка не подтверждены. `main` нетронута; для следующего шага — полноценная ручная проверка на телефоне и минимизация длинных аналитических карточек, затем безопасная корзина чатов (сейчас «убрать из списка» не имеет удобного восстановления). JSON-экспорт не обещать.

---

## 18.11.2026 — UI-навигация и готовая отдельная QA APK

**База:** `qa/apk-handoff-20261115` commit `60dc82ee209bdb2ab6b791b07864715608be3b43`. **Активная ветка:** `qa/ui-chat-navigation-20261118`. Main не менялся. **Реальный исходный SHA готовой UI APK:** `fcdc6fbe118f481ea803f0efce6db5a8e4806009`. Версия 0.51 QA, `versionCode=51`, отдельный application ID `org.openarchive.telegram.qa.uichat20261118` для защиты старой установленной версии.

**Реальные изменения:** MainActivity — один понятный вход импорта файла (HTML, ZIP, 7z, RAR) или папки с медиа; отдельный HTML индексируется как обычный чат. Нажатие заголовка открывает медиатеку; явная кнопка PDF в шапке. Меню чата превращено в тематический лист с прямыми зонами нажатия; левое меню использует единые тонированные Android-иконки. Хронология: основные маршруты сверху, дополнительные скрыты под раскрытием. В домашнем списке: аватар чата по касанию, переименование, закрепление, скрытие/раскрытие и убрать запись из списка без физического удаления данных. Отдельный просмотр Office/архивов не удалён — перемещён в инструменты. Скрытые чаты исключены из обычного выбора.

**Проверки:**
- [RED 44212563677](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44212563677): отсутствовал пункт выбора файла из-за `setMessage/setItems`, исправлено.
- [GREEN 44213568670](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44213568670): 5/5 Android 11 PASS.
- [44214084298](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44214084298): 3/15 FAIL — тест HTML держал мутируемый JSONArray, тесты навигации ожидали старое меню. Реальный код исправлен/тесты обновлены.
- [44215121968](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44215121968): 14/15 PASS; нажатие на текст «Анализ диалога» не срабатывало. Исправлено прямым обработчиком на строке и текстовом ярлыке.
- [GREEN 44216022009](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44216022009): **15/15 Android 11 PASS, 0 failed, 0 skipped**, build/JVM PASS.
- [UI APK 44216969150](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44216969150): **6/6 Android 11 PASS, 0 failed, 0 skipped**, APK собрана, `apksigner verify` и идентификатор пакета подтверждены, INTERNET permission нет.
- Сохранённый артефакт `Telegram_Archive_Viewer_0.51_UI_QA_2026-11-18.apk`, размер **3,626,320 байт**, SHA-256 `82d94e25394364966c04dd55c715d1046a10fb707c2f1f16ebad3f0833d13b62`. ZIP `TelegramArchiveViewer-0.51-UI-QA-2026-11-18.zip`. Файл доступен в контейнере беседы и на ограниченное время в артефактах GitHub Actions.

**Честные ограничения:** Это тестовая APK с временным debug-сертификатом, не совместимое обновление старого установленного пакета. Автоматически старые чаты не мигрируют. Протестировано на Android 11 эмуляторе, но не на реальном смартфоне. Одиночный HTML без сопутствующих медиа; JSON-экспорт не импортируется как чат. Убрать из списка — не физическое удаление данных; реализовать безопасный механизм восстановления доступа/корзины до окончательного удаления. Хронология остаётся сложной внутри отдельных инструментов; внешне не проверена на конкретном устройстве. Оставшиеся задачи: ручная UX-проверка, сохранение и восстановление статуса убранных чатов, полный QA, оригинальная QA подпись. Общая готовность не подтверждена.

---

### Дополнение 18.11.2026 — UI-правки после первых RED/Green прогонов

- **RED:** [44212563677](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44212563677) — 5 тестов, 1 FAIL: файл в диалоге импорта не отображался. Причина: неоднозначное сочетание `setMessage` / `setItems` в Android AlertDialog.
- **GREEN:** [44213568670](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44213568670) — Android 11, 5/5 PASS и JVM/build PASS после замены диалога на два явных пункта (файл/папка). [44213950319](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44213950319) — тоже 5/5 PASS после замены меню чата на единый тематический список, возврата отдельного просмотра Office/архивов и упрощённой Хронологии.
- Обновлён `chatPicker()`: скрытые чаты не должны появляться в списке выбора; боковая кнопка Хронологии ведёт в упрощённый обзор; импорт из единственного HTML проверяется отдельным `QaStandaloneHtmlImportRegressionTest`; старый `Qa00NavigationCoreTest` обновлён для нового диалога.
- **Последний SHA на момент записи:** `c9307ef1a9c1c1e4ec10144c72c636104f16ca75`. Последний запущенный CI [44214172612](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44214172612), **ещё не подтверждён на момент записи** — проверить компиляцию и результаты Android. Не выдавать APK и не заявлять общий PASS до завершения. Никакие пользовательские архивы не удалялись.

## 18.11.2026 — Навигация и чат-менеджмент, активная QA-ветка

**Ветка:** `qa/ui-chat-navigation-20261118`, основание `qa/apk-handoff-20261115` (`60dc82ee209bdb2ab6b791b07864715608be3b43`). **`main` не менять**. Gradle версия `0.51 QA` не повышалась.

**Изменения кода:** `MainActivity.java`: один вход «Импорт переписки» с системным выбором файла (HTML/ZIP/7z/RAR) либо папки; одиночный HTML копируется в отдельную локальную папку и индексируется как обычная переписка, без обещания доступности медиа из разрозненного HTML. Название переписки нажатием открывает медиатеку; в шапке чата появилась отдельная кнопка PDF, старый PDF-пункт в длинном меню удалён. На главном экране добавлены прямое действие с аватаром, переименование, скрытие и раскрытие скрытых чатов, а также **неразрушающее** «Убрать из списка» (исходник, индексированная база и заметки не стираются). В боковом меню вместо смешанных эмодзи используются тонированные стандартные Android-иконки. Экран Хронологии показывает два основных маршрута и раскрываемые дополнительные инструменты; старые инструменты и их данные сохранены.

**Автотесты:** `QaUiChatNavigationRegressionTest.java` проверяет два источника импорта, действие PDF, переход заголовка в медиа, скрытие и удаление из списка без удаления SQLite. **CI:** [44212563677](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44212563677), при первой записи ещё выполняется; не считать ни сборку, ни Android PASS до результата и анализа логов.

**Ограничения:** HTML JSON пока не поддерживается как импорт чата; отдельный HTML без медиа при отсутствии полной папки. Удаление только из списка, **не физическое удаление базы**. Новый APK из этой ветки ещё не выпущен, сертификат исходной установленной версии не подтверждён. Следующая задача: проверить CI и ручные потоки на Android, устранить ошибки компиляции/инструментальных тестов, затем более глубокая UX-регрессия и одна проверенная тестовая APK без вмешательства в пользовательские чаты.

---

## 11.11.2026 — проверенный preflight APK и тест сохранности при обновлении

**Рабочая ветка:** `qa/signed-upgrade-preflight-20261111`, создана от `qa/backup-custom-assets-20261110` commit `3c35388fba0e4ac866b7c40b4f8893b0322322fb`. `main` не менять. Версия по-прежнему `0.51 QA`. Отдельной новой APK пользователю не выпускали.

**Историческая APK проверена непосредственно:** две APK от 05.11 побайтово равны (SHA-256 `af5093da…af54d2`), внутри ZIP та же APK. Manifest подтверждает `org.openarchive.telegram.qa.workqa20261028`, `versionCode=51`. Подпись APK v2: X.509 `CN=Android Debug`, cert SHA-256 `d6b1491fb5b4a57b643cb3e8142486ec9082f145cbd539273e6b8bed55f81d48`; **RSA SHA256 подпись и content digest проверены криптографически**. Это сертификат архива файлов, а НЕ подтверждённый сертификат фактически установленной версии.

**Добавлено:** `scripts/check_apk_upgrade.py` — только чтение двух APK и отказ при несовпадающем package ID, сертификате или `versionCode`, использует Android SDK `apksigner verify` + `aapt dump badging`; `tests/test_check_apk_upgrade.py` — 12 офлайн тестов. `scripts/test_synthetic_upgrade_on_emulator.sh` и `.github/workflows/upgrade-preflight-20261111.yml` — две временные пары ключей A/B, отказ установки `-r` с B, успех с A; расширен `SignedUpgradeSentinelTest` на заметки, цитаты и байты частного синтетического изображения.

**Доказательство:** [run 43013394656](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43013394656) — CI SUCCESS, unit **12/12 PASS**, три сборки Gradle SUCCESS, эмулятор Android 11: **3 последовательных PASS (seed, verify после отказа B, verify после upgrade A)**. В логах `PASS: mismatched signature rejected, private data preserved; matching signature upgraded, private data preserved`. Неудачные [43012085958](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43012085958) и [43012404472](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43012404472) связаны с многострочным shell-синтаксисом параметра `script` emulator runner, а НЕ тестом данных; исправлено в отдельном `scripts/test_synthetic_upgrade_on_emulator.sh`.

**Открытые P0:** сертификат и package ID реально установленного на пользовательском устройстве приложения ещё не сравнивались; старый `workQa` подписан debug-ключом; `stableQa` имеет отдельный package ID; установка/миграции на реальном телефоне не проверены. Для реального обновления нельзя удалять старую APK и данные, нужен оригинальный установленный APK, совместимая подпись и предварительно проверенная полная резервная копия. Инструкция: `docs/QA_APK_UPGRADE_PREFLIGHT_RU.md`. Следующий безопасный этап — проверить реальные файлы и сценарии сохранности на физическом телефоне только с согласия владельца; продолжать независимый аудит QA-00…QA-17 на эмуляторах без опасной переустановки.

---

## 10.11.2026 — P0 полная копия и каталог изображений: проверенная точка

**Рабочая ветка:** `qa/backup-custom-assets-20261110`, основание `qa/backup-saf-readback-20261109` на SHA `54de581090e2f292852aacf611bd5624cb8a3a87`. **Не менять `main` и не удалять ранее установленную APK.** Версия Gradle — `0.51 QA`.

**Исправлено:** `FullBackup.export` больше не трактует `File.listFiles()==null` для существующей `personal_images` как пустой источник. Отсутствие каталога допустимо, повреждённый или недоступный каталог вызывает отказ от полного экспорта. Минимальный кодовый diff: `FullBackup.java` commit `1db4c1519434d7972a004b90caf439d0842e3d59`. Тесты с контекстом изолированной временной папки: `FullBackupCustomAssetSafetyRegressionTest`.

**Доказательства:** [RED 42722512993](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42722512993) — один ожидаемый FAIL из 4. [GREEN 42722616280](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42722616280) — 4/4 PASS, build/JVM PASS. [Смежная Android 11 регрессия 42724116441](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42724116441) — 43 теста завершены, CI SUCCESS, build/JVM PASS (число skipped отдельно не проверено).

**Блокеры:** настоящая сохранность пользовательских данных на телефоне, оригинальный сертификат подписи и безопасное обновление, полный 18-модульный QA. **Следующее:** исследовать источник оригинального совместимого ключа/проверить подпись реальной установленной APK без сброса пользовательских данных; параллельно продолжать синтетическое QA независимых компонентов. Не выпускать Stable и не считать обновление безопасным автоматически.

---

## 09.11.2026 — текущий этап P0: проверка прочитанного после SAF-экспорта

Ветка: `qa/backup-saf-readback-20261109`, основание `qa/zip-footer-integrity-20261109` `9b42551152e7`. **Не изменять main**, версия `0.51 QA`.

Риск: экспорт при успешной записи напрямую в `ACTION_CREATE_DOCUMENT` раньше немедленно объявлял успех, без чтения содержимого с провайдера. При потере последних 22 байт, отказе в чтении или испорченной криптографической аутентификации можно было сообщить, что копия готова, хотя файл нельзя безопасно восстановить. Не надо удалять/перезаписывать автоматически ранее сохранённые документы, особенно если SAF вернул существующий URI.

Синтетический **RED** [42615754883](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42615754883): Android 11, 7 ожидаемых FAIL на write-only логике (4 негативных случая, 3 нормальных без подтверждения read-back), compile/JVM PASS. Первая реализация [42616102201](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42616102201): 6 из 7 PASS, один FAIL из-за `EOFException` с пустым `getMessage()` на обрезанном зашифрованном архиве. Ошибка сообщения исправлена в `BackupExportGate.java` commit `a623cc3d`, обработка сохраняет первопричину.

Реализовано: `BackupExportGate.saveAndVerify`, повторно открывает именно итоговый SAF URI, читает поток с `BackupVerifier.verifyStream`, проверяет обычный и зашифрованный ZIP без отдельной гигантской копии файла; `MainActivity.backupAction` показывает успех только после read-back и явно предупреждает о возможном неполном файле при ошибке; снимок режима FULL/COMPACT фиксируется на запуск операции, пароль очищается при отмене SAF-пикера.

**Подтверждённый GREEN:** [42617337252](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42617337252), Android 11 — **7/7 PASS**, Gradle/build и JVM PASS. Предыдущий [42616102201](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42616102201) — **6/7 PASS**, один FAIL из-за пустого текста EOFException, устранён в `a623cc3d`. **Смежная проверка подтверждена:** [42618114889](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42618114889) — Android 11, **45 тестов завершены, CI SUCCESS**, Gradle/JVM PASS; тестировались SAF read-back, dry-run/ZIP/restore и базовый UI. Точное число пропусков из XML не извлекалось. Отдельная APK с новым кодом не выпускалась. Следующая P0 — сертификат обновления и проверка сохранности пользовательских данных на реальном телефоне. Следующая P0 после успешной регрессии — оригинальная подпись и обновление без потери данных. Общая готовность проекта не подтверждена. Физическое устройство/совместимая QA-подпись не проверены.

---

## 09.11.2026 — ZIP footer integrity: текущая контрольная точка

**Рабочая QA-ветка:** `qa/zip-footer-integrity-20261109`; основание: `qa/backup-unreadable-source-20261109` `466266f2`. Не изменять `main`. Версия `0.51 QA`.

**RED подтверждён** [42546181515](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42546181515): компактный и полный бэкап с обрезанным EOCD раньше принимались быстрой проверкой, 2 ожидаемых FAIL. **GREEN подтверждён** [42546892000](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42546892000): 2/2 PASS, build/JVM PASS. Изменены `BackupVerifier.java`, добавлены `ZipEndGuard.java` и синтетические Android/JVM тесты.

**Прямое восстановление проверено:** [run 42547455526](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42547455526), 6/6 Android PASS, JVM/build PASS. **Расширенный набор:** [42547506039](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42547506039), 40 Android тестов завершено, job SUCCESS, JVM/build PASS; точный skipped отдельно не разобран. Кодовая база подтверждена на синтетике Android 11, не на физическом телефоне. Следующий P0: исследовать SAF при неполной записи/отмене экспорта, без удаления предыдущей пользовательской копии. Не выпускать новый APK без совместимого ключа подписи и проверки миграции. Следующий P0 — безопасность экспорта на SAF при отмене/ошибке записи.

Подробности: `docs/qa/RECOVERY_VERIFIED_20261109_RU.md`.

---

## 09.11.2026 — текущая QA-итерация: недоступная папка медиа при полном бэкапе

**Рабочая ветка:** `qa/backup-unreadable-source-20261109`, основана на `qa/recovery-audit-20261109` (`22e4a5de`). `main` не изменять. Код фикса `8c837008` в `DocumentFolder.children`: `File.listFiles()==null` и `ContentResolver.query()==null` более не превращаются в «пустую папку», чтобы полный архив не терял медиа молча. Код и тест `FullBackupSourceAccessRegressionTest` в ветке сохранены; версия Gradle остаётся **0.51 QA**.

**Доказательство:** [RED run 42537920307](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42537920307) — Android 11, 2 ожидаемых FAIL и 1 PASS; [GREEN run 42538012659](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42538012659) — 4/4 PASS и build/JVM PASS. [Смежный регресс 42538744939](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42538744939) — Android 11, **35/35 PASS, 0 skipped/failed**, build/JVM PASS. Следующая P0: безопасный реальный update и backup/restore; оригинальный ключ подписи не подтверждён.

**Граница:** Android-эмулятор, синтетика; выпуск APK не произведён, оригинальный сертификат и сохранность обновления на реальном устройстве не подтверждены. Исторические P0 подписи и real-device backup/restore остаются. Подробности и ссылки — `docs/qa/RECOVERY_VERIFIED_20261109_RU.md`.

---
# Передача разработки следующему сеансу

## 03.11.2026 — возврат к позиции чата после справки

Синтетический чат: реальная прокрутка, меню ≡ → Все инструменты → Помощь, Back. [RED](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41617845006): прежнее сообщение QA_LIFE_013 исчезало после возврата. Причина: при открытии справки текущий якорь чата не готовился для восстановления после перерисовки. Исправление `c1067b25e9a6158dbb384764c1b91fb1cba55a06` сохраняет видимую позицию перед справкой; общий помощник применяется также к переходу в медиа и не перезаписывает ожидающий якорь, если строки чата ещё не готовы. [GREEN](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41618783622): 15/15 PASS, 0 пропусков, Android 11 360×720 dp / 100%; сборка и JVM PASS. Проверены новое возвращение из справки, соседние маршруты справки/медиа и изоляция позиций чатов.

Не проверены все разделы, ориентации, версии Android, длительные переписки и физические устройства. Работа над полной QA-матрицей продолжается. Полностью закрытых модулей 0/18; старые 27% относятся только к узкому чек-листу и не являются процентом полного аудита. APK собран в CI, но конкретный workQa не устанавливался, совместимость подписи с установленным приложением не подтверждена.


## 03.11.2026 — состояние справки при пересоздании

Реальный UI-сценарий на синтетическом чате: открыть справку → раздел → главу → пересоздать Activity. [RED](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41614343427): глава исчезла после пересоздания (тест достиг её до пересоздания; XML: Qa00HelpLifecycleTest.java:59). Причина: категория, глава и экран возврата не сохранялись в Bundle. Исправление `684349b9f636cadf1147a7296639d1cc0b2aca34` сохраняет и проверяет индексы справки и экран возврата. [GREEN](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41615555667): 13/13 Android PASS, 0 пропусков, Android 11 / 360×720 dp / 100%, сборка и JVM PASS; подтверждены открытая глава после пересоздания, три нажатия Back и возврат к исходному чату; также прошли соседние тесты навигации и медиатеки. Данные синтетические.

Не проверены все главы, исходные экраны аналитики/поиска, другие устройства, принудительная остановка и полная проверка QA-00. Старые 27% относятся только к трём узким сценариям условного чек-листа, не к доскональной проверке функций или доле всего проекта; полностью завершённых модулей 0/18, общий процент объёма неизвестен. workQa собран CI, установка именно этого APK и совместимость обновления не проверены; стабильного релиза нет.


## 03.11.2026 — возврат из справки с главной и из чата

[Android 11](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41611289585): 9/9 PASS, 0 пропусков, 360×720 dp, 100%; сборка и JVM PASS. Реальными нажатиями через drawer с главной и через меню чата проверен маршрут «СПРАВОЧНИК → РАЗДЕЛ (Первые шаги) → ИНСТРУКЦИЯ (Быстрый старт)» и последовательный системный Back на каждом шаге до исходного экрана. Синтетическая база, новых ошибок в сценариях не найдено. Код приложения не изменён, тест `d81ea33b6b8aeab5ad8eb7579617ded8e5c66a81`. Не проверены все главы, переходы другими кнопками, другие темы, размеры и версии Android.

Уточнение NAV-09: прежнее описание «три вложенных уровня» не совпадает с текущим интерфейсом, где три экрана и два перехода внутрь; выполнены все шаги указанного маршрута из обоих входов. В счётчике QA-00 это уточнённый NAV-09, а не полный аудит справки и не закрытие модуля QA-00.


## 03.11.2026 — проверка близкого перехода из медиатеки

[41610060022](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41610060022): 3/3 PASS, 0 skipped; Android 11, 360×720 dp, 100% шрифт; сборка и JVM PASS. Синтетический чат, реальная прокрутка и нажатия: сохранённый якорь находился в том же загруженном диапазоне, что сообщение с фото; после перехода из медиатеки цель показана в верхней половине окна. Также прошли предыдущие тесты пересоздания медиатеки и перехода к фото. Новых ошибок в проверенных сценариях не обнаружено. Код приложения не изменён; тест `647e8830a18515f273d360350fd13be1df104886`. Наличие реальных медиафайлов, другие размеры и версии Android, сравнение с намеренно сломанной реализацией и полный регресс не проверены.


## 03.11.2026 — пересоздание медиатеки и позиция чтения

В синтетической переписке при пересоздании Activity с открытой медиатекой терялась позиция чата: [RED](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41606986779) 1 PASS / 1 FAIL, маркер QA_LIFE_014. Переход от карточки фото к сообщению в этом прогоне PASS. Причина: ожидающий якорь восстанавливался из Bundle только на вкладке чата. Исправление `433732182b3d2f29f7662c9119becdd7d4c9645a` сохраняет отдельный ожидающий якорь чата при пересоздании других экранов. [GREEN](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41608051285): Android 11, 360×720 dp, 100%, 13/13 тестов, 0 пропусков; Gradle/JVM и сборка PASS. Сценарии включают настоящие нажатия, возврат после пересоздания, фильтры и соседние тесты навигации и позиций. Все данные синтетические.

Не подтверждены принудительная остановка, перезапуск устройства и все конфигурации. Переход к сообщению проверен, но приоритет цели над старым якорем внутри одной и той же загруженной страницы отдельно не доказан: проверить тестом с близкими ID. `workQa` APK собран в CI, но не установлен и не проверен на совместимое обновление; debug-подпись не является оригинальным ключом, существующую установку с данными не удалять. Полный регресс приложения после изменения не проводился.


## 03.11.2026 — избранное и фильтры медиатеки

На синтетическом чате воспроизведён сброс позиции при маршруте «Переписка → Медиа → Избранное → Переписка»: [RED](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41539735856), 7 PASS / 1 FAIL. Причина — избранное потребляло якорь чтения чата. Исправление `9e7416ca25a5038bd009ecf2ca7673803d0999e8`: использовать якорь только при показе чата; явный переход к сообщению сбрасывает старый якорь. [GREEN](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41540952405): 11/11 Android-тестов, 0 пропусков на Android 11, 360×720 dp / 100%; сборка и JVM PASS. Реальными нажатиями проверены фильтры фото и видео и возврат к ним через чат, а также возврат через избранное; файлы вложений синтетические и отсутствующие, сами изображения/видео не проверялись. Проверены смежные сценарии позиций разных чатов и пересоздания экрана. Конкретный переход к сообщению при существующем якоре отдельно не испытан; проверить UI-сценарием.

`workQa` APK SHA-256 `dbbb9c50b6f97e51e9ebdf07df19d315972862566f0448112dd4d9eca62e32d0`, сертификат debug SHA-256 `4c1457bdceaeb0b8629e2e0be1e528888a6ec56b444008c3e0582a5a334865a5`; подпись v2 и ZIP-целостность проверены. Этот APK не устанавливался; UI-тесты выполнялись на compactQa. Совместимое обновление с сохранением пользовательских данных не доказано; удалять установленную версию нельзя. Полный регресс после нового кода не выполнялся.


## 02.11.2026 — позиция при переходе в медиатеку

В синтетическом чате после прокрутки переход «Медиа → Переписка» возвращал к началу списка: пользовательский Android-тест воспроизвёл потерю видимого сообщения [RED](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41524819224). Причина: переключение перерисовывало сообщения без восстановления якоря. Исправление `84987a445bcdf2cc14524811bad1026b48b309b2` сохраняет видимый якорь при уходе из чата, учитывая незавершённую загрузку при быстрых нажатиях. [GREEN](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41525864799): Android 11, 360×720 dp, 100% шрифт, 7/7 тестов QA-00/QA-01, 0 ошибок; сборка и JVM PASS. Проверка включает реальную прокрутку и нажатия, синтетические данные. Фильтры медиа и длительные переписки не охвачены; NAV-08 остаётся частичным.

Собран `workQa` APK SHA-256 `bdf69e059396875afb200c8b3083f3f0bbd6be165a8d85da5281cdca64b6aec2`, подпись Android Debug, APK v2 и ZIP-целостность проверены. Сам этот APK не устанавливался и не запускался; тесты шли на compactQa. Безопасное обновление поверх существующего приложения не подтверждено; данные не удалять. Не считать полный регресс выполненным после этого исправления.


## 02.11.2026 — QA-00 быстрые вкладки

[41522912617](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41522912617): Android 11, 360dp/100%, 5/5 QA00NavigationCoreTest PASS; проверены 20 быстрых настоящих нажатий «Медиа/Переписка», последняя вкладка и заголовки. В испытанном сценарии новых ошибок нет. Фильтры и сохранение прокрутки при быстром переключении не проверены; NAV-08 частичный, строгий счётчик QA-00 2/11 ≈18% первоначальных блоков в проверенных условиях. Код приложения не изменён. Актуальный HEAD ветки `qa/work-integrated-qa02-20261102` проверить; последний APK с изменениями приложения SHA-256 `eb48fb0ad91b0b45580136c90acf3da5495eac0a1e516983f907d0c58eaf9916` установлен и запущен на чистом Android 11 в [41518904055](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41518904055); совместимое обновление не проверено.

## 02.11.2026 — прогресс QA-00 и отсутствующий якорь QA-02

HEAD `qa/work-integrated-qa02-20261102` проверить в GitHub; код приложения `0793e56f3974f714b4a04ad046bf3e9be5090fe6`. При отсутствующем ID сохранённой позиции приложение раньше вычисляло insertion position и могло уйти к концу: пользовательский синтетический RED [41516886599](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516886599), GREEN [41517699272](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41517699272) **4/4 PASS Android 11**. Исправление не меняет БД, использует запасной offset. Ранее интеграционный широкий набор 169 PASS/1 SKIPPED был на предыдущем коде; после этого исправления полный регресс не запускался. QA-00: [41516564261](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516564261) 11/11 PASS при 720dp/100%. Счётчик QA-00: 2 из 11 первоначальных крупных блоков целиком подтверждены в испытанных условиях ≈18%, остальные частично/открыты; это не процент трудозатрат и не полное покрытие устройства. См. `docs/qa/QA00_PROGRESS_BASELINE_RU.md`.

APK SHA-256 `eb48fb0ad91b0b45580136c90acf3da5495eac0a1e516983f907d0c58eaf9916`, подпись debug; установленный ранее пакет с другой подписью не обновлять удалением данных. Точная установка и запуск этого файла на чистом Android 11 PASS: [41518904055](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41518904055); четыре функциональных теста проводились на compactQa. Продолжить проверку других позиций, очистки/повреждения, длительных переписок и остальных модулей; main не изменять.

## Интеграция QA-02 и PDF, 02.11.2026

Продолжать с HEAD `qa/work-integrated-qa02-20261102` в репозитории Caprifan2078/telegram-archive-android-. Код `ea54d49716bc679cb923374ce4d09c502aef4d84` сохраняет PDF из нашей ветки и объединяет фикс из ветки `qa/qa02-reading-progress-fixed-20261102`; включён пользовательский тест из `qa/qa02-reading-position-isolation-20261102`. [41513186703](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41513186703): Android 11, **169 PASS / 1 SKIPPED / 0 FAIL**, всего 170 по XML; JVM и сборка PASS. Пропущен тест совместимого подписанного обновления. Два QA-02, QA-01 с контролируемой задержкой worker и PDF PASS. Ранее сбойный тест переключения media теперь PASS, первопричина старого сбоя не установлена. APK SHA-256 `b3adc340cf359ce95d32ae41aab62fdb48bc094d864b992ab1297b52c3a1b34b`, debug key, не обещать совместимое обновление. [41515242680](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41515242680): шаг точной установки/запуска на чистом Android 11 SUCCESS; на момент записи загрузка отчёта CI ещё выполнялась. Продолжать QA-02: длительная прокрутка, повторный запуск после kill, сохранение данных и несовместимые ссылки; тестировать реальными пользовательскими действиями, приватные методы только для подготовки. Проверить воспроизведение видео/голосовых на синтетике. main не изменять.

## Продолжение 02.11.2026 — QA-ветка с PDF

Дополнительно QA-01: [41409773827](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41409773827) Android 11, 2/2 PASS, код теста `0e0633aa2c60960302e713355ed263c18a9eb7a3`: две синтетические БД по 100 сообщений, сохранённые позиции 20/75, открытие кнопками, возврат, пересоздание экрана и изоляция видимых текстов. Быстрое переключение, закрытие процесса и недоступные источники остаются непроверенными; гипотезу гонки не объявлять дефектом. Подробности в `docs/qa/modules/QA-01_REPORT_RU.md`.

Проверка точного исправленного workQa APK на чистом Android 11: [41409334265](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41409334265) PASS, установка и запуск; обновление поверх установленной версии и физическое устройство не проверялись. Проверка PDF выполнена на compactQa с тем же кодом.

Актуальный кандидат: `qa/work-pdf-candidate-20261029`, код исправления `32276a18a7a9a76342a233dbfdedee057054da9c`, HEAD ветки проверить. Подробные результаты и ограничения: `docs/qa/modules/QA-13_PDF_CANDIDATE_20261102_RU.md`. Android 11: [41408384468](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41408384468) 3/3 PASS, 150 синтетических сообщений независимо сверены по тексту с эмодзи; ранее сквозное системное сохранение подтвердил [41406396306](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41406396306). Исправлено дублирование глифов на стыках страниц. Полный набор Android 166 PASS / 1 SKIPPED запускался на предшествующем коде без этой последней правки. APK c исправлением: SHA-256 `5b2db31c352ca11ecc1342f67af359058ce0e44392fbcbc2edb42cce62813b5a`; debug-сертификат несовместим с предшествующим QA APK. Не советовать удалять установленные приложения. Модуль QA-01 остаётся частичным; продолжать проверку по модулям и не относить неподтверждённые гонки к установленным багам. Основную ветку main не изменять.

1. Открыть https://github.com/Caprifan2078/telegram-archive-android-, ветка `qa/work-modular-audit-00-18`, её актуальный HEAD. main не изменять и force push не применять.
2. Прочитать docs/qa/modules/QA-00_REPORT_RU.md, docs/QA_MODULAR_MASTER_MATRIX_20261028_RU.md, docs/qa/WORK_MODULAR_CHECKPOINT_20261028_RU.md и исторический docs/BUG_REPORT_RECHECK_20261026_RU.md.
3. CI 40776453369: 11/11 UI PASS на тестовом коммите 27fcb4e, код приложения соответствует a4db7ce. Точечный RED/GREEN: 40772524824 / 40774441821. Сохранять результаты FAIL и не принимать дефект теста за дефект приложения.
4. Продолжить QA-00: покрыть 360/720dp, fontScale 1.3, другие темы, ориентацию, lifecycle, фактическую доступность и регрессию media/core. Состояние QA-00 неполное.
5. Перейти к QA-01 — подготовленный список функций и сценариев в docs/qa/modules/QA-01_REPORT_RU.md; затем модули QA-02—QA-18 последовательно. Обновлять матрицу и отдельные отчёты только по реальным испытаниям.
6. QA APK собирать при доступном Android SDK/Gradle 8.11.1/JDK17: gradle --no-daemon assembleWorkQa; тесты: testCompactQaUnitTest и connectedCompactQaAndroidTest на изолированном эмуляторе. Workflow qa00-narrow-font.yml задаёт 320×640 dp/160 dpi/fontScale 1.5. Использовать только синтетические данные. Build workQa имеет отдельный package и эфемерный debug-ключ, поэтому не обещать обновление/сохранность данных существующей установки. Не просить удалять приложение.
7. Учитывать diverged viewer и office ветки: выбирать нужные функции по одной, перед переносом проверить совместимость БД/backup и регрессии. Не публиковать ключи, личные медиа, базы или архивы.


## Обновление 29.10.2026

Продолжать от актуального HEAD ветки. 4efdb30: исправлен статус пустой переписки, Android RED [40783188564](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40783188564) и GREEN [40784890623](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40784890623) 4/4. QA-00 и QA-01 проверены частично, ни один из 19 этапов не закрыт целиком. QA-01: 2 чата/пересоздание, закрепление/снятие и списки 1/2/10/50 (последняя карточка); не проверены 50 реальных экспортов, медиа, SAF, перезапуск процесса и сортировка множества закрепов. Следующие шаги группировать по приоритетам: сохранность и импорт, медиаплеер, чтение/поиск; тесты смежных подсистем по необходимости. Широкий core/media после изменения текста статуса не повторялся, последняя проверка перед ним 55/55. Изменены автоматические триггеры CI для экономии повторов, ручной запуск сохранён.


## Объединённый прогон и APK, 29.10.2026

[40786330996](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40786330996), commit a916ce6: Android 11/API30, **165 тестов в XML: 164 PASS, 1 SKIPPED, 0 FAIL, 0 errors**. Пропущен SignedUpgradeSentinelTest: не задана двухфазная проверка с совместимым ключом. Набор содержит тесты импорта, архивов, резервных копий, миграций SQLite, просмотра файлов, медиа, поиска, аналитики, UI и QA-00/01; не означает полное покрытие модулей или проверку реального телефона. Лог runner ошибочно сообщает 166 после 165, поэтому считать по XML. Gradle JVM и build прошли. QA APK sha256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490, версия кода a916ce6. Установка точного APK: CI [40787653583](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40787653583), результат проверить по завершении. Продолжать по результатам широкого набора и самостоятельно исследовать неохваченные области, группируя связанные проверки. Не утверждать проверку 19 модулей и не обещать обновление с сохранением данных без совпадения сертификатов.

Результат проверки точной сборки: [40787653583](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40787653583): точный APK SHA-256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490 установлен через adb на чистом эмуляторе Android 11 (x86_64), холодный запуск MainActivity Status: ok, PID найден, UI-текст «Мои переписки» проверен и синтетический снимок просмотрен. dumpsys: package org.openarchive.telegram.qa.workqa20261028, versionCode 51, versionName 0.51, minSdk 26, targetSdk 35, primaryCpuAbi=null. Это не проверка обновления с существующих подписанных APK и не проверка физического телефона.
