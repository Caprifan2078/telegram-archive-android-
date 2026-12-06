## 06.12.2026 — QA250 integrated regression and ARM64 preview

**CI:** [run 47554968589](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47554968589), commit `43f772a56fab262bcc63afcf068746fbf14466e9`, QA250 PR #272.
- Android API35 x86_64 emulator shards: 91/91, 72/72, 169/169, 77/77 — **409/409 PASS**, 0 skipped, 0 failed.
- JVM XML: **464/464 PASS**, 0 failures, 0 errors, 0 skipped; 96 XML files counted independently.
- Host visual stress and prepare/build jobs PASS.
- ARM64 manual preview: separate package `org.openarchive.telegram.qa.manualqa25020261205`, versionCode 52, versionName `0.52-qa250-preview`, app label `Telegram Archive 0.52 QA`, minSdk 26, targetSdk 35, ABI `arm64-v8a`; CI verified APK Signature Scheme v2 and metadata.
- APK SHA-256: `07a36c46ddf7462d56cea9810bd82285e46edb69f3b027a1a6f61c5d818eaaad`. Artifact is a manual preview with a temporary CI signing key and isolated applicationId; it is not a compatible update for a pre-existing installation.

**Changes covered:** chat subtitle now says «История сообщений»; linked UI navigation assertions updated; notes pagination click helper re-finds stale Accessibility nodes with a bounded retry; speech-model minimum RAM thresholds are centralized and shared by automatic selection, transcript activity and inline service. JVM boundary tests cover exact threshold inclusion/exclusion and low-memory rejection.

## 06.12.2026 — QA251 human Russian speech quality gate PASS

**CI:** [run 47601763246](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47601763246), branch `qa/qa251-gigaam-human-quality-gate-20261206`, tested code HEAD `4db55e1ca4930352a051a65883042d42d25ebfa7`. PR #273 remains open; subsequent commits on the branch only refresh documentation.

- JVM XML independently counted: **464/464 PASS**, 0 failures, 0 errors, 0 skipped across 93 result XML files.
- Android instrumentation: **2/2 PASS**, 0 failures/errors/skips: `SovaHumanSpeechBenchmarkTest#gigaAmHumanRussianQualityGate` and `LongSpeechBoundaryBenchmarkTest#compareFixedAndAdaptiveGigaAm`.
- GigaAM v3 on pinned SOVA RuDevices human Russian test split: attempted 12, completed 12, decoder failures 0, per-clip pass 11/12, micro WER **14.17%** (17/120), micro CER **3.48%** (20/574), RTF **0.5275**. All pilot gate conditions met: 12/12, 0 decoder failures, >=10/12 per-clip WER<=35% and CER<=25%, aggregate WER<=20%, CER<=8%, RTF<=2.0.
- Long-speech fixed: 3/3, WER **15.00%**, CER **4.07%**, RTF **0.2365**.
- Long-speech adaptive: 3/3, WER **12.78%**, CER **3.19%**, RTF **0.2343**. Adaptive loses on sample 0 (15.00% vs fixed 11.67%) but wins in aggregate; only three composite clips, so no universal claim.
- Artifact [qa251-gigaam-human-quality-evidence](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47601763246) downloaded and XML/metrics independently checked. Raw audio and hypotheses are not included.
- This is a reproducible 12-clip pilot, not a universal Russian ASR certificate and not physical ARM64 certification. eSpeak NG synthetic diagnostic failures remain separate and visible.

**Next:** QA252 side-by-side GigaAM v4 vs v3 on the same human Russian clips, plus English and long audio; measure memory/RTF before any default model change.

## Historical speech diagnostics (not release certification)

- [QA231 run 47518408866](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47518408866): GigaAM 12/12 completed, 11/12 per-clip pass, micro WER 14.17%, CER 3.48%, RTF 0.5683; Base WER 44.17%; Tiny WER 61.67%. Fixed 12-clip SOVA RuDevices pilot.
- [QA236 run 47532650280](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47532650280): 3 paired long recordings, fixed WER 15.00%, adaptive WER 12.78%; 3/3 inferences completed per mode. Small diagnostic set; no universal accuracy claim.
- QA229 native diagnostic [47517436773](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/47517436773) failed: GigaAM and Base performed poorly on the generated eSpeak NG TTS sample, and Tiny showed decoder loops. Keep this synthetic speech/codec stress as a separate robustness signal; do not silently discard the failure or conflate it with human-speech results.

---

## 18.11.2026 — UI чат/импорт и изолированная сборка APK

[CI 44216022009](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44216022009): Android 11 emulator, 15 тестов, **0 skipped/failed**, compile/JVM PASS. Классы: `QaUiChatNavigationRegressionTest`, `QaStandaloneHtmlImportRegressionTest`, `UiSmokeTest`, `Qa00NavigationCoreTest`. Воспроизведённые RED и их исправления задокументированы в `NEXT_SESSION_HANDOFF.md` и логе CI.

[CI 44216969150](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/44216969150): собран отдельный variant `uiReviewQa`, пакет `org.openarchive.telegram.qa.uichat20261118`. Установлен на Android 11, **6/6 тестов PASS** (QaUiChatNavigationRegressionTest, QaStandaloneHtmlImportRegressionTest, UiSmokeTest), 0 skipped/failed. APK signature validated via `apksigner verify`, пакет/версия через `aapt`, INTERNET permission отсутствует. Контрольная сумма APK `82d94e25394364966c04dd55c715d1046a10fb707c2f1f16ebad3f0833d13b62`, байт 3626320.

**Что не проверено:** установка на реальном смартфоне, визуальная полировка и доступность на разных ширинах, полное покрытие импорта всех нестандартных Telegram форматов/медиа, совместимое обновление старой установленной QA подписи, полное безопасное физическое удаление чата. Релиз Stable не произведён.

---

# Результаты тестирования

## 11.11.2026 — signed upgrade preflight и сохранение частных данных

**Фактический успешный CI:** [43013394656](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43013394656), Android 11 google_apis emulator, SUCCESS. `python3 -m unittest discover ...` — **12/12 PASS**. Три последовательные подписанные синтетическими ключами A/B сборки Gradle — SUCCESS. Отдельная read-only утилита `check_apk_upgrade.py` допускает A (versionCode 301) → A (302), блокирует A (301) → B (302) и равный versionCode. `apksigner verify` и `aapt dump badging` реально использованы при сравнении собранных APK.

**Реальное поведение Android Package Manager на эмуляторе:** установлен A/301; `SignedUpgradeSentinelTest` в фазе seed — `OK (1 test)`; `adb install -r` B/302 отклонён как `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; verify старой A/301 — `OK (1 test)` и сохранены сообщения, избранное, локальный профиль, настройки, личная заметка, цитата и байты частного синтетического изображения; затем `adb install -r` A/302 прошёл, повторный verify — `OK (1 test)`. Итого **3/3 PASS** инструмента `SignedUpgradeSentinelTest` в одном непрерывном пользовательском профиле эмулятора.

**Неудачные ранние прогоны:** [43012085958](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43012085958) и [43012404472](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43012404472) — ошибка исполнения многострочного `if` в action runner (`Syntax error: end of file unexpected`), не продуктовая ошибка. Исправлено выделенным `scripts/test_synthetic_upgrade_on_emulator.sh`; при успешном повторе [43013394656](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/43013394656) эта проблема отсутствует.

**Ограничения:** всё на синтетических данных и одноразовых CI keystore. Нет полного 18-модульного аудита, проверки установленной пользовательской APK, реального устройства, доступа к оригинальной подписи и нового релизного APK. Разрешение preflight — НЕ абсолютная гарантия отсутствия проблем миграции при реальном обновлении.

## 10.11.2026 — FullBackupCustomAssetSafetyRegressionTest

**Сценарии:** personal_images не существует; personal_images — пустая папка; personal_images — обычный файл; реальный файл synthetic.jpg включается в full backup с совпадающими байтами. Тест использует `ContextWrapper` с временным изолированным `getFilesDir()`, не заменяет пользовательские аватары. Проверяет сохранность прежних сообщений, избранного и реестра чатов.

**RED:** [42722512993](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42722512993) — Android 11, 4 теста, 1 ожидаемый FAIL (неправильный тип папки), 3 успешных, build/JVM PASS. **GREEN:** [42722616280](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42722616280) — Android 11, 4/4 PASS, build/JVM PASS; код `FullBackup.java` commit `1db4c1519434d7972a004b90caf439d0842e3d59`. **Смежная регрессия:** [42724116441](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42724116441) — Android 11, 43 теста завершены, job SUCCESS, сборка/JVM PASS; точное число skipped из XML не извлечено. Тестовые классы: FullBackupCustomAssetSafetyRegressionTest, FullBackupSourceAccessRegressionTest, BackupSafReadbackRegressionTest, BackupDryRunRegressionTest, PortableRestoreRegressionTest, ZipFooterIntegrityRegressionTest, ArchiveEndToEndRegressionTest.

**Не проверено:** реальный SAF-провайдер/физический Android и совместимая подпись. Версия остаётся 0.51 QA, новая APK не выпускалась.


## 09.11.2026 — проверка SAF-резервной копии после записи

Синтетический Android 11, класс `BackupSafReadbackRegressionTest`, 7 сценариев: full/compact ZIP с обрезанным хвостом; encrypted full с обрезанной аутентификацией; SAF read denied; валидные full/compact ZIP и encrypted full. [RED 42615754883](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42615754883): 7/7 ожидаемых FAIL на write-only стратегии, но Gradle/JVM PASS. [Промежуточный run 42616102201](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42616102201): 6 PASS, 1 FAIL из-за отсутствующего текста исключения `EOFException`. [GREEN 42617337252](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42617337252): 7/7 PASS, 0 reported FAILED, Gradle/build и JVM PASS. Проверка выполняется в памяти над реальными синтетическими бэкапами; экспорт Android UI через физический системный пикер не проверен. [Смежный регресс 42618114889](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42618114889) — **45 Android 11 тестов завершены, CI SUCCESS**, Gradle/JVM PASS, в логах нет ошибок тестов; точное число SKIPPED по XML не проверялось. Включены BackupDryRunRegressionTest, FullBackupSourceAccessRegressionTest, ZipFooterIntegrityRegressionTest, PortableRestoreRegressionTest, UiMenuTourRegressionTest и UiSmokeTest вместе с новым тестом read-back.

## 09.11.2026 — ZIP/ZIP64 footer, отказ и сохранность при восстановлении

**RED:** [42546181515](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42546181515), Android 11 — полная и компактная резервные копии без EOCD принимались; 2 ожидаемых FAIL, JVM/build PASS. Первая попытка исправления [42546570963](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42546570963): компиляция FAIL (локальный счётчик за пределами области видимости), исправлено `2f898ed`.

**GREEN:** [42546892000](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42546892000) — 2/2 Android PASS, JVM/build PASS. [42547455526](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42547455526) — 6/6 Android PASS для fast-verify, dry-run и прямого full/compact restore; старые БД и prefs не изменяются при отказе, JVM/build PASS. [42547506039](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42547506039) — расширенный Android 11 прогон, в логах Starting/Finished 40 tests, CI SUCCESS, Gradle/JVM PASS, без сообщённых FAIL; XML-skipped отдельно не извлечены. Классы: ZipFooterIntegrityRegressionTest, BackupDryRunRegressionTest, PortableRestoreRegressionTest, RestoreRecoveryTest, BackupIntegrityAndroid15RegressionTest, ArchiveEndToEndRegressionTest, ImportRollbackRegressionTest. JVM `ZipEndGuardTest` проверяет ZIP с комментарием, повреждённый offset и ZIP64 на 65536 записей.

**Ограничения:** тестовые данные только синтетические, Android 11 эмулятор, отсутствует проверка физического телефона и реального подписанного обновления; Gradle версия 0.51 QA, новый релиз/APK этой итерацией не создавался.

## 09.11.2026 — FullBackupSourceAccessRegressionTest

**RED:** [42537920307](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42537920307), Android 11 — 3 теста, 2 предсказуемых FAIL (отсутствует исходный каталог; путь к файлу вместо каталога), 1 PASS (валидная пустая папка). Компиляция и JVM PASS. **GREEN:** [42538012659](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42538012659), Android 11 — 4/4 PASS, 0 FAIL/SKIPPED, компиляция и JVM PASS; дополнительно проверен отсутствующий SAF-провайдер. **Смежный Android регресс:** [42538744939](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/42538744939) — **35/35 PASS, 0 skipped/fail**, build/JVM PASS; классы BackupDryRunRegressionTest, ArchiveEndToEndRegressionTest, ImportRollbackRegressionTest, PortableRestoreRegressionTest, SevenZTelegramImportRegressionTest, EncryptedTelegramImportRegressionTest. Версия приложения 0.51 QA, buildWorkQa/релиз и физическое обновление не тестировались в этой итерации. Код: `DocumentFolder.java`, коммит `8c837008`. Подробности: `docs/qa/RECOVERY_VERIFIED_20261109_RU.md`.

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


Все приведённые Android-тесты запускались на синтетических данных. 40769779784: 10/10 UI PASS на Android 11, 320×640 dp, fontScale 150%, на коде до исправления диалога. 40772524824: 1/1 FAIL, воспроизводит обрезание на старом коде. 40773608151: 1/1 FAIL на неудачной первой попытке. 40774441821: 1/1 PASS на a4db7ce и визуально кнопка целиком. 40774441637: 10/11 PASS, сбой поиска «Навигатор пауз». Повтор после улучшения поиска 40776453369 — проверять результат на GitHub. Сборки и JVM шаги соответствующих CI описаны в docs/qa/modules/QA-00_REPORT_RU.md. Новый полный core/media regression не запускался; исторический 55/55 API30 run 40764266271 относится к прежней базе.

APK из 40774441821: 3 613 916 байт, SHA-256 4512915414d7914fc7daaff4e43c4c38f336b7a088c637b81dd4fe0d60890171; SHA-256 сертификата fa754ba80f241cbb40b541053af673cfd6c7cb0498f9b38178cd62f92512af70; локально проверены v2 подпись и digest содержимого, ZIP CRC. Установка на устройстве не проверена.

Итоговый UI-регресс: [40776453369](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40776453369) — 11/11 PASS, 0 skipped, Android 11, 320×640 dp/fontScale 1.5, тестовый код 27fcb4e; код приложения соответствует a4db7ce. Полный core/media regression после a4db7ce не запускался.

29.10.2026: пустой чат, [RED 40783188564](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40783188564) 4 FAIL и [GREEN 40784890623](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40784890623) 4 PASS Android 11. Предыдущая core/media проверка 55 PASS относится к коду до изменения текста; повтор после этого изменения не выполнялся.


## Объединённая проверка 29.10.2026

[40786330996](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40786330996), commit a916ce6: Android 11/API30, **165 тестов в XML: 164 PASS, 1 SKIPPED, 0 FAIL, 0 errors**. Пропущен SignedUpgradeSentinelTest: не задана двухфазная проверка с совместимым ключом. Набор содержит тесты импорта, архивов, резервных копий, миграций SQLite, просмотра файлов, медиа, поиска, аналитики, UI и QA-00/01; не означает полное покрытие модулей или проверку реального телефона. Лог runner ошибочно сообщает 166 после 165, поэтому считать по XML. Gradle JVM и build прошли.

WorkQa APK: 3 614 012 байт; SHA-256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490. Проверены CRC, APK v2 подпись и digest; сертификат Android Debug SHA-256 c447f79ce18c280889ed24ecf982e13b4026f6e92ef1699d1aee903811694b7d. Отдельный тест установки того же APK в CI 40787653583 нужно сверить после завершения. Безопасное обновление основной/предыдущей QA установки не доказано.


[40787653583](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/40787653583): точный APK SHA-256 eaea2de3e338ba254c6b58ab0a8c9dac886c10eefb70638dfe7d0a6306e0e490 установлен через adb на чистом эмуляторе Android 11 (x86_64), холодный запуск MainActivity Status: ok, PID найден, UI-текст «Мои переписки» проверен и синтетический снимок просмотрен. dumpsys: package org.openarchive.telegram.qa.workqa20261028, versionCode 51, versionName 0.51, minSdk 26, targetSdk 35, primaryCpuAbi=null. Это не проверка обновления с существующих подписанных APK и не проверка физического телефона.
# 02.11.2026 — объединённый QA-02 и PDF

[41513186703](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41513186703), Android 11 x86_64: по XML **170 тестов: 169 PASS, 1 SKIPPED, 0 FAIL, 0 errors**. Пропущен `SignedUpgradeSentinelTest.syntheticDataSurvivesSignedUpgrade`. Оба QA-02 теста, QA-01 с задержанным worker, PDF и предыдущий проблемный тест media PASS. Gradle build/JVM PASS. Сценарии запускались на compactQa; это не доказательство полной проверки 19 модулей или физических устройств. Подпись APK debug, совместимое обновление не тестировалось.

# 02.11.2026 — точечные дополнительные проверки

- [41516564261](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516564261), прежний код приложения: Android 11, 720dp/fontScale 100%, **11/11 UI PASS**. Проверены снимки меню и диалога. Не все экраны или темы.
- [41516886599](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41516886599): **1/1 FAIL (RED)** при отсутствующем сохранённом ID; [41517699272](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41517699272), исправленный код: **4/4 PASS**, 0 skipped; JVM/build PASS. Более ранний полный 169/170 Android относится к предыдущему коду, не повторялся после новой правки.

# 02.11.2026 — быстрые вкладки QA-00

[41522912617](https://github.com/Caprifan2078/telegram-archive-android-/actions/runs/41522912617), Android 11, 360dp/100%: **5/5 PASS, 0 skipped** по XML. Новый сценарий 20 быстрых реальных нажатий между вкладками, проверка итогового назначения и заголовков; смежные проверки навигации PASS. Начальное синтетическое состояние подготовлено инструментально. Не проверены фильтры/scroll после быстрых нажатий и физические устройства. Приложение и ранее выданный APK не изменялись.

