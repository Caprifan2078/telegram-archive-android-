# Паспорт Telegram Archive — QA Work

## Актуальный срез 06.12.2026

- Репозиторий: `Caprifan2078/telegram-archive-android-`.
- `main` SHA `3d9c1a43842f8667b203c8b7bf62b4106cb5a79e`, не изменён.
- QA250: commit `43f772a56fab262bcc63afcf068746fbf14466e9`, PR #272 открыт. CI [47554968589](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47554968589): 409/409 Android API35 emulator tests, 464/464 JVM, 0 skipped/failures. ARM64 manual preview package/version/signature/ABI checked; не обновление старой установки без исходного signing key.
- QA251: PR #273 открыт, branch `qa/qa251-gigaam-human-quality-gate-20261206`; CI [47601763246](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47601763246) PASS. 464/464 JVM, 2/2 targeted Android instrumentation tests. GigaAM v3 on 12 SOVA human Russian clips: 12/12 completed, 0 decoder failures, 11/12 per-clip pass, WER 14.17%, CER 3.48%, RTF 0.5275. Long A/B fixed WER 15.00%, adaptive 12.78%; 3 clips only, adaptive worse on sample 0.
- QA251 gate methodology and limitations: `docs/qa/QA251_GIGAAM_HUMAN_RUSSIAN_GATE_RU.md`. This is a limited pilot, not a universal Russian ASR certificate.
- QA252 next: compare GigaAM v4 with v3 on the same RU corpus, add English and long audio, measure RAM/PSS/RTF. Candidate ONNX model is an unofficial Sherpa-ONNX 2.0.3 conversion pinned to HF revision `c31066d47cb52bca492b1f770c087fe95cdbe913` with all four file hashes documented in `NEXT_SESSION_HANDOFF.md`. Do not switch default before tests.
- Known limitation: QA tests used x86_64 Android emulator, not a physical ARM64 phone. Original user APK signing certificate unavailable; no safe update/upgrade claim. No personal Telegram archives in repo. Stable release not issued.

Continue from QA251, preserve old QA history below, and do not reset or rewrite `main`.


Репозиторий https://github.com/Caprifan2078/telegram-archive-android-; рабочая ветка `qa/work-modular-audit-00-18`. Продолжать от актуального HEAD ветки, не от main. Основа QA-00: 9caf6ca; код исправления диалога: a4db7ce; последующий тест прокрутки: 27fcb4e. Данные Telegram в GitHub не публиковать.

Существующее локальное Android-приложение Java/SQLite для просмотра Telegram-экспортов. Gradle/Android, minSdk 26, targetSdk 35; конфигурация workQa: applicationId org.openarchive.telegram.qa.workqa20261028, versionCode 51 при значении по умолчанию, debug-подпись. Это значения конфигурации, не независимо разобранного manifest APK. Совместимость ключа пользовательской установки не подтверждена; удаление приложения запрещено.

Состояние 19 модулей: docs/QA_MODULAR_MASTER_MATRIX_20261028_RU.md; детальные результаты QA-00: docs/qa/modules/QA-00_REPORT_RU.md. Остальные разделы нельзя считать полностью проверенными.

Обновление 29.10.2026: актуальная рабочая ветка та же; код пустого чата 4efdb30, объединённый CI a916ce6. [40786330996](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40786330996), commit a916ce6: Android 11/API30, **165 тестов в XML: 164 PASS, 1 SKIPPED, 0 FAIL, 0 errors**. Пропущен SignedUpgradeSentinelTest: не задана двухфазная проверка с совместимым ключом. Набор содержит тесты импорта, архивов, резервных копий, миграций SQLite, просмотра файлов, медиа, поиска, аналитики, UI и QA-00/01; не означает полное покрытие модулей или проверку реального телефона. Лог runner ошибочно сообщает 166 после 165, поэтому считать по XML. Gradle JVM и build прошли.

Реальные метаданные APK и smoke установки: [40787653583](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40787653583): точный APK SHA-256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490 установлен через adb на чистом эмуляторе Android 11 (x86_64), холодный запуск MainActivity Status: ok, PID найден, UI-текст «Мои переписки» проверен и синтетический снимок просмотрен. dumpsys: package org.openarchive.telegram.qa.workqa20261028, versionCode 51, versionName 0.51, minSdk 26, targetSdk 35, primaryCpuAbi=null. Это не проверка обновления с существующих подписанных APK и не проверка физического телефона.
# Интеграционная ветка 02.11.2026

Продолжать с HEAD `qa/work-integrated-qa02-20261102` репозитория `Caprifan2078/telegram-archive-android-`: сохранены PDF из `qa/work-pdf-candidate-20261029` и исправление позиции чтения из `qa/qa02-reading-progress-fixed-20261102`. Код приложения на `ea54d49716bc679cb923374ce4d09c502aef4d84`; main не изменять. [41513186703](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41513186703): 169 Android PASS, 1 SKIPPED, 0 FAIL; полный охват модулей не заявляется. Точный APK SHA-256 `b3adc340cf359ce95d32ae41aab62fdb48bc094d864b992ab1297b52c3a1b34b`, отдельный QA package, debug signature. Обновление существующего приложения без потери данных не проверено.

# QA-00 / QA-02 обновление 02.11.2026

На `qa/work-integrated-qa02-20261102` код `0793e56f3974f714b4a04ad046bf3e9be5090fe6`: исправлен переход к запасной позиции при отсутствии сохранённого сообщения. RED [41516886599](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516886599), GREEN 4/4 [41517699272](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41517699272). QA-00 720dp/100% 11/11 PASS [41516564261](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516564261). 2/11 первоначальных крупных блоков QA-00 полностью проверены только в описанных условиях, не доля полной проверки проекта. Debug APK SHA-256 `eb48fb0ad91b0b45580136c90acf3da5495eac0a1e516983f907d0c58eaf9916`, совместимое обновление не подтверждено.

