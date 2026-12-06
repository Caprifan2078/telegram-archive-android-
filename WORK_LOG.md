## 06.12.2026 — QA250 green, QA251 human-speech gate

- QA250 commit `43f772a56fab262bcc63afcf068746fbf14466e9`, PR #272 (open; base QA249). Полный CI run [47554968589](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47554968589): четыре Android API35 emulator shard завершены **91/91 + 72/72 + 169/169 + 77/77 = 409/409**, без пропусков и ошибок; JVM XML независимо пересчитаны: **464/464**, 0 failures/errors/skips. Host stress и prepare также PASS.
- QA250 исправляет заголовок чата на «История сообщений», синхронизирует связанные UI-ожидания и делает клик в NotesPaginationAuditTest устойчивым к transient StaleObjectException. Централизует минимальную RAM-модель: Tiny 500 MiB, Base 750 MiB, GigaAM 1100 MiB; автоматический выбор и оба runtime пути используют общий policy.
- Собрана отдельная ARM64 preview APK из commit `43f772a56fab262bcc63afcf068746fbf14466e9`: package `org.openarchive.telegram.qa.manualqa25020261205`, versionCode 52, versionName `0.52-qa250-preview`, label `Telegram Archive 0.52 QA`, ABI arm64-v8a; v2 signature проверена CI. APK SHA-256 `07a36c46ddf7462d56cea9810bd82285e46edb69f3b027a1a6f61c5d818eaaad`. Это отдельный пакет с временной CI-подписью, не обновление существующей установки.
- Диагностический SOVA RuDevices run [47518408866](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47518408866): GigaAM 12/12 completed, 11/12 per-clip quality pass, micro WER 14.17%, CER 3.48%, RTF 0.5683; Base WER 44.17%, Tiny WER 61.67%. Не называть диагностический тест release certificate.
- Long-speech A/B [47532650280](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47532650280): на трёх составных записях fixed WER 15.00%, adaptive 12.78%; обе ветки 3/3 без decoder failure, RTF ~0.22. Выборка мала и использует повторно упорядоченные сегменты того же корпуса.
- Выявлено различие: старый eSpeak NG synthetic fixture дал слабые/пустые результаты для GigaAM/Base/Tiny; это не надо скрывать и не надо путать с человеческой речью. Оставить синтетический codec/runtime стресс как отдельную диагностику.
- QA251 branch `qa/qa251-gigaam-human-quality-gate-20261206` создан от QA250. Добавлен отдельный строгий пилотный метод GigaAM на закреплённых 12 человеческих русских клипах: 12/12 без decoder failure, >=10/12 per-clip WER<=35% и CER<=25%, aggregate WER<=20%, CER<=8%, RTF<=2.0. Добавлен повторный fixed/adaptive long-speech A/B и независимая проверка XML/лог-метрик. Workflow run [47601214407](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47601214407) запущен; итог ещё не подтверждён на момент этой записи.
- `main` проверена: SHA `3d9c1a43842f8667b203c8b7bf62b4106cb5a79e`, не изменена. PR #271 и #272 открыты; ничего не слито в main.
- Осталось: дождаться QA251; вручную проверить APK на физическом ARM64 Android; не обещать безопасное обновление без совпадения исходного сертификата; провести отдельный тест на реальном архиве-копии и расширить ASR корпус до независимой выборки.

---

# Рабочий журнал

28.10.2026: создана ветка от QA-00 9caf6ca. Проверено расхождение viewer/office и более новой базы. Выполнены UI-тесты Android 11 320dp/150%; исправлен поиск тестами скрытых элементов. Найдена и воспроизведена обрезанная кнопка диалога производительности (25dp), первая попытка не сработала, вторая реализация a4db7ce прошла точечную проверку и визуальный осмотр. Общий тест 40774441637 — 10/11, упал другой тест прокрутки; его поиск улучшен в 27fcb4e, повтор [40776453369](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40776453369). Фактическое состояние повтора проверять в GitHub Actions. Журнал подробностей и неуспешных тестов: docs/qa/modules/QA-00_REPORT_RU.md.

Повтор UI [40776453369](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40776453369) завершился 11/11 PASS на Android 11 320dp/150%; поиск «Навигатор пауз» после правки теста доступен.

29.10.2026: RED подтвердил неправильный текст пустой переписки в четырёх сценариях; 4efdb30 изменил только статус чата, GREEN 40784890623 4/4. Сокращены автозапуски широкого CI для мелких правок; при существенных изменениях навигации/медиа выполнять широкий набор вручную. Фокус продолжения: сохранность данных, импорт, медиаплеер, чтение и поиск.

29.10.2026: [40786330996](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40786330996), commit a916ce6: Android 11/API30, **165 тестов в XML: 164 PASS, 1 SKIPPED, 0 FAIL, 0 errors**. Пропущен SignedUpgradeSentinelTest: не задана двухфазная проверка с совместимым ключом. Набор содержит тесты импорта, архивов, резервных копий, миграций SQLite, просмотра файлов, медиа, поиска, аналитики, UI и QA-00/01; не означает полное покрытие модулей или проверку реального телефона. Лог runner ошибочно сообщает 166 после 165, поэтому считать по XML. Gradle JVM и build прошли. Вместо множества отдельных прогонов выполнен один широкий набор. Подготовлен отдельный WorkQa APK, запуск конкретного APK проверяется в CI 40787653583.

[40787653583](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40787653583): точный APK SHA-256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490 установлен через adb на чистом эмуляторе Android 11 (x86_64), холодный запуск MainActivity Status: ok, PID найден, UI-текст «Мои переписки» проверен и синтетический снимок просмотрен. dumpsys: package org.openarchive.telegram.qa.workqa20261028, versionCode 51, versionName 0.51, minSdk 26, targetSdk 35, primaryCpuAbi=null. Это не проверка обновления с существующих подписанных APK и не проверка физического телефона.
# 02.11.2026 — интеграция QA-02

Сравнены разошедшиеся ветки QA-02 и ветка PDF; исправление якорей и два QA-02 теста перенесены выборочно, существующий экспорт PDF сохранён. Добавлен тест быстрых UI-переходов при искусственной задержке worker и уточнён неоднозначный селектор теста анимации. Android 11 общий прогон [41513186703](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41513186703) SUCCESS, 169 PASS / 1 SKIPPED. Причина прежнего падения теста вкладки медиа не установлена. Ветка `qa/work-integrated-qa02-20261102`, код `ea54d49716bc679cb923374ce4d09c502aef4d84`. main не менялся.

# 02.11.2026 — QA-00 широкий экран и QA-02 восстановление

Проверен 720dp/100% UI: 11/11 PASS, [41516564261](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516564261); просмотрены синтетические снимки. Проверена и исправлена обработка отсутствующего сохранённого ID (RED [41516886599](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516886599), GREEN 4/4 [41517699272](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41517699272)). Исходники продолжать от ветки `qa/work-integrated-qa02-20261102`.

# 02.11.2026 — продолжение QA-00

Добавлен сценарий быстрой смены вкладок реальными нажатиями; [41522912617](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41522912617) 5/5 PASS на Android 11/360dp. Новых подтверждённых багов нет. Подробности и ограничения — `docs/qa/modules/QA-00_REPORT_RU.md`.

