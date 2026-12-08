#!/usr/bin/env bash
set -euo pipefail
suite="${1:-}"
shard="${AUDIT_SHARD:-}"
if [[ -n "$shard" && "$suite" != integrated_release ]]; then
  echo "Sharding only supports integrated_release" >&2; exit 2
fi
case "$suite" in
  touch_controls) classes=(RoundRingContinuityTest FloatingRoundReattachRegressionTest VoiceSeekUiRegressionTest UiChromeOverlapRegressionTest ChatVisualConsistencyRegressionTest MediaFastScrollRegressionTest MediaInfiniteGalleryRegressionTest MediaGridResponsiveAndroidTest FloatingRoundLifecycleRegressionTest SearchLifecycleRegressionTest UiMenuTourRegressionTest) ;;
  fresh_import_queue) classes=(ImportCancellationRegressionTest FreshImportQueueRegressionTest QaStandaloneHtmlImportRegressionTest ArchivePasswordUiRegressionTest ArchivePasswordOnDemandRegressionTest LargeHtmlImportRegressionTest) ;;
  import) classes=(DrawerAesZipRegressionTest IndependentAesZipRegressionTest EncryptedTelegramImportRegressionTest ArchivePasswordOnDemandRegressionTest ArchivePasswordUiRegressionTest ArchiveReadOnlySafPipeRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest ArchiveEndToEndRegressionTest) ;;
  qa238_analyst) classes=(DeepChatContextIntegrationTest ChatQuestionAnalystIntegrationTest DeepAnalystOfflineUiTest AnalystBackgroundSearchUiTest AnalystLoadStressTest) ;;
  qa234_boundaries) classes=(SpeechWindowContinuityTest TranscriptCorrectionProtectionTest TranscriptWorkspaceRegressionTest InlineTranscriptRegressionTest) ;;
  qa233_selection) classes=(TranscriptCorrectionProtectionTest TranscriptWorkspaceRegressionTest InlineTranscriptRegressionTest CollectionsDatabaseTest MediaUpgradeRegressionTest SchemaCollisionMigrationTest MessageMarkMigrationTest ConversationPeriodsMigrationTest PortableRestoreRegressionTest AnnotationReimportAuditTest) ;;
  qa232_transcript) classes=(TranscriptCorrectionProtectionTest TranscriptWorkspaceRegressionTest InlineTranscriptRegressionTest) ;;
  qa230_migration) classes=(CollectionsDatabaseTest MediaUpgradeRegressionTest SchemaCollisionMigrationTest MessageMarkMigrationTest ConversationPeriodsMigrationTest PortableRestoreRegressionTest AnnotationReimportAuditTest) ;;
  qa227_isolation) classes=(PersonalizationAndMediaAuditTest PersonalImagesSafetyTest MessageAnnotationAuditTest AnnotationReimportAuditTest MessageMarkMigrationTest Qa01TwoChatsTest Qa02ReadingPositionIsolationTest Qa00RotationLifecycleTest PortableRestoreRegressionTest) ;;
  qa224_marks) classes=(MessageMarkMigrationTest MessageAnnotationAuditTest AnnotationReimportAuditTest PortableRestoreRegressionTest ConversationPeriodsMigrationTest SchemaCollisionMigrationTest ChatVisualConsistencyRegressionTest SmoothChatSeekRegressionTest) ;;
  qa222_reader) classes=(FloatingChatDateControllerTest SmoothChatSeekRegressionTest Qa01ReadingPositionTest Qa01TwoChatsTest Qa02ReadingPositionIsolationTest Qa00RotationLifecycleTest ChatVisualConsistencyRegressionTest RoundRingContinuityTest) ;;
  qa219_notes) classes=(NotesPaginationAuditTest AnnotationReimportAuditTest SavedWorkspaceRegressionTest QuoteSavedStoreIntegrationTest PortableRestoreRegressionTest ConversationPeriodsMigrationTest PinnedFocusNavigationRegressionTest) ;;
  menu_tour) classes=(UiMenuTourRegressionTest) ;;
  visual_audit) classes=(QaVisualAuditScreenshotsTest) ;;
  navigation) classes=(ViewerThemeRegressionTest UiMenuTourRegressionTest UiChromeOverlapRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest MultiConversationHomeRegressionTest HistoryEventSearchRegressionTest QaVisualAuditScreenshotsTest) ;;
  media) classes=(RoundRingContinuityTest MediaFastScrollRegressionTest MediaInfiniteGalleryRegressionTest FloatingRoundReattachRegressionTest FloatingRoundLifecycleRegressionTest RoundPlayerActivityTest MediaPlaybackTest MediaUpgradeRegressionTest Qa00MediaLifecycleTest VoiceSeekUiRegressionTest MusicRecoveryRegressionTest PlaybackLifecycleTest) ;;
  protected) classes=(ProtectedArchiveSessionTest) ;;
  backup) classes=(BackupDryRunRegressionTest BackupIntegrityAndroid15RegressionTest BackupSafReadbackRegressionTest FullBackupCustomAssetSafetyRegressionTest FullBackupSourceAccessRegressionTest) ;;
  recovery) classes=(PortableRestoreRegressionTest RestoreRecoveryTest ImportRollbackRegressionTest DuplicateTelegramIdSafetyTest) ;;
  viewer) classes=(SearchLifecycleRegressionTest PerformanceRegressionTest) ;;
  documents) classes=(AttachmentPreviewScreenTest) ;;
  analyst_stress) classes=(AnalystLoadStressTest PerformanceRegressionTest SearchLifecycleRegressionTest) ;;
  analytics) classes=(DeepChatContextIntegrationTest FullChatModelScanIntegrationTest ChatQuestionAnalystIntegrationTest RelationshipScanIntegrationTest DeepAnalystOfflineUiTest AnalystBackgroundSearchUiTest MediaVisionInputTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TrendsIntegrationTest RelationshipAnalyticsExplanationUiTest RelationshipPaginationRegressionTest) ;;
  archive_deep) classes=(ArchiveIntegrationTest ArchivePreviewIntegrationTest LargeHtmlImportRegressionTest MultipleChatArchiveRegressionTest QaStandaloneHtmlImportRegressionTest RealTelegramExportStructureRegressionTest ZipFooterIntegrityRegressionTest) ;;
  media_export) classes=(GalleryThumbnailStateTest ExportMediaFilenameRegressionTest MediaSaveIntegrationTest MediaAssetsRegressionTest MediaClassifierTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest MissingMediaPlaybackRegressionTest OpusSeekDiagnosticTest TgsRenderingIntegrationTest) ;;
  chat_storage) classes=(CollectionsDatabaseTest CustomizationGroupTest MultiConversationRegistryRegressionTest QaTrashRestoreRegressionTest QuoteSavedStoreIntegrationTest TelegramReplyIntegrationTest) ;;
  migrations) classes=(ConversationPeriodsMigrationTest LocalProfileMigrationTest RelationshipsMigrationTest SchemaCollisionMigrationTest) ;;
  qa138_jump) classes=(Qa00MediaLifecycleTest PinnedFocusNavigationRegressionTest ChatVisualConsistencyRegressionTest) ;;
  qa143_analytics) classes=(AnalyticsIntegrationTest TrendsIntegrationTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TelegramReplyIntegrationTest ChatQuestionAnalystIntegrationTest PerformanceRegressionTest) ;;
  qa143_transport) classes=(RoundRingContinuityTest VoiceSeekUiRegressionTest UiChromeOverlapRegressionTest) ;;
  qa144_motion) classes=(MediaInfiniteGalleryRegressionTest ViewerThemeRegressionTest UiChromeOverlapRegressionTest QaVisualAuditScreenshotsTest) ;;
  qa145_search) classes=(ChatQuestionAnalystIntegrationTest DeepAnalystOfflineUiTest SearchLifecycleRegressionTest AnalystLoadStressTest PerformanceRegressionTest TelegramReplyIntegrationTest AnalyticsIntegrationTest TrendsIntegrationTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest) ;;
  qa142_inline) classes=(InlineTranscriptRegressionTest TranscriptWorkspaceRegressionTest ChatVisualConsistencyRegressionTest VoiceSeekUiRegressionTest RoundRingContinuityTest UiChromeOverlapRegressionTest) ;;
  qa141_inline) classes=(InlineTranscriptRegressionTest TranscriptWorkspaceRegressionTest ChatVisualConsistencyRegressionTest VoiceSeekUiRegressionTest RoundRingContinuityTest) ;;
  qa141_giga) classes=(GigaAmSpeechIntegrationTest) ;;
  qa184_human_speech) classes=(HumanSpeechBenchmarkTest) ;;
  qa140_workspace) classes=(TranscriptWorkspaceRegressionTest) ;;
  qa137_speech) classes=(SpeechTranscriptionIntegrationTest) ;;
  qa137_media_polish) classes=(RoundRingContinuityTest FloatingRoundLifecycleRegressionTest FloatingRoundReattachRegressionTest ChatVisualConsistencyRegressionTest VoiceSeekUiRegressionTest Qa00MediaLifecycleTest UiChromeOverlapRegressionTest PinnedFocusNavigationRegressionTest) ;;
  qa136_media_polish) classes=(RoundRingContinuityTest FloatingRoundLifecycleRegressionTest FloatingRoundReattachRegressionTest ChatVisualConsistencyRegressionTest VoiceSeekUiRegressionTest Qa00MediaLifecycleTest UiChromeOverlapRegressionTest) ;;
  qa135_navigation) classes=(PinnedFocusNavigationRegressionTest) ;;
  qa135_uncovered_import) classes=(ArchiveImportPathRegressionTest EncryptedZipCodecProbeTest External7ZipRegressionTest) ;;
  reading) classes=(SmoothChatSeekRegressionTest PinnedFocusNavigationRegressionTest Qa01ChatListSizeTest Qa01ReadingPositionTest Qa01TwoChatsTest Qa02MissingAnchorTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest) ;;
  ui_legacy) classes=(InterfaceFunctionRegressionTest SavedWorkspaceRegressionTest Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest Qa00RotationLifecycleTest QaUiChatNavigationRegressionTest ReadableUiTest UiSmokeTest) ;;
  history_export) classes=(ConversationPdfExporterTest GroupTimelineReadOnlyRegressionTest GroupTimelineScreenRegressionTest) ;;
  premium_ui) classes=(UiMenuTourRegressionTest UiChromeOverlapRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest MultiConversationHomeRegressionTest QaVisualAuditScreenshotsTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest RelationshipAnalyticsExplanationUiTest ViewerThemeRegressionTest) ;;
  premium_players) classes=(MusicRecoveryRegressionTest RoundPlayerActivityTest PlaybackLifecycleTest MissingMediaPlaybackRegressionTest AttachmentPreviewScreenTest MediaFastScrollRegressionTest) ;;
  home_reading) classes=(Qa01ChatListSizeTest Qa01TwoChatsTest MultiConversationHomeRegressionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest QaUiChatNavigationRegressionTest) ;;
  interface_audit) classes=(InterfaceFunctionRegressionTest UiChromeOverlapRegressionTest QaUiChatNavigationRegressionTest MediaInfiniteGalleryRegressionTest MediaFastScrollRegressionTest SearchLifecycleRegressionTest ChronologyHubRegressionTest) ;;
  qa175_chat_polish) classes=(UiChromeOverlapRegressionTest PinnedFocusNavigationRegressionTest SearchLifecycleRegressionTest ViewerThemeRegressionTest QaVisualAuditScreenshotsTest) ;;
  qa176_visual_gate) classes=(GalleryThumbnailStateTest UiChromeOverlapRegressionTest PinnedFocusNavigationRegressionTest SearchLifecycleRegressionTest ViewerThemeRegressionTest QaVisualAuditScreenshotsTest) ;;
  qa178_inline_visual) classes=(GalleryThumbnailStateTest ChatVisualConsistencyRegressionTest UiChromeOverlapRegressionTest ViewerThemeRegressionTest QaVisualAuditScreenshotsTest) ;;
  qa177_transcript_diagnostics) classes=(InlineTranscriptRegressionTest TranscriptWorkspaceRegressionTest) ;;
  qa182_filter_navigation) classes=(Qa00MediaFilterTest MediaTabsIsolationTest MediaFastScrollRegressionTest GalleryThumbnailStateTest) ;;
  current_help) classes=(Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest UiMenuTourRegressionTest Qa01TwoChatsTest ConversationPdfExporterTest) ;;
  chat_polish) classes=(ChatVisualConsistencyRegressionTest ViewerThemeRegressionTest UiChromeOverlapRegressionTest QaVisualAuditScreenshotsTest LightAnalyticsVisualTest MediaGridResponsiveAndroidTest) ;;
  section_clarity) classes=(SavedWorkspaceRegressionTest QuoteSavedStoreIntegrationTest Qa00NavigationCoreTest ChronologyHubRegressionTest RelationshipAnalyticsExplanationUiTest RelationshipPaginationRegressionTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest QaVisualAuditScreenshotsTest GroupTimelineScreenRegressionTest) ;;
  event_management) classes=(RelationshipPaginationRegressionTest RelationshipsMigrationTest HistoryEventSearchRegressionTest ChronologyHubRegressionTest RelationshipAnalyticsExplanationUiTest) ;;
  zip_codec_probe) classes=(EncryptedZipCodecProbeTest) ;;
  final_password_ui) classes=(ArchiveImportPathRegressionTest ArchiveReadOnlySafPipeRegressionTest SearchLifecycleRegressionTest External7ZipRegressionTest ArchivePasswordUiRegressionTest ArchivePasswordOnDemandRegressionTest IndependentAesZipRegressionTest DrawerAesZipRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest EncryptedTelegramImportRegressionTest ArchiveEndToEndRegressionTest ProtectedArchiveSessionTest RelationshipPaginationRegressionTest SavedWorkspaceRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest ViewerThemeRegressionTest QaVisualAuditScreenshotsTest UiChromeOverlapRegressionTest) ;;
  physical_polish) classes=(GalleryThumbnailStateTest FontDialogMenuRegressionTest MediaUpgradeRegressionTest Qa02ReadingProgressIsolationTest ConversationPdfExporterTest TgsRenderingIntegrationTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest AnalyticsSectionNavigationRegressionTest ChatVisualConsistencyRegressionTest RoundRingContinuityTest QaVisualAuditScreenshotsTest) ;;
  background_search) classes=(AnalystBackgroundSearchUiTest) ;;
  integrated_native_ui) classes=(RealAnalystEndToEndUiTest) ;;
  qa324_focused) classes=(Qa01ReadingPositionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest Qa00RotationLifecycleTest Qa02MissingAnchorTest AnalyticsReadCancellationTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest SearchLifecycleRegressionTest PageReadWorkRegressionTest) ;;
  qa329_focused) classes=(Qa01ReadingPositionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest Qa00RotationLifecycleTest Qa02MissingAnchorTest AnalyticsReadCancellationTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest SearchLifecycleRegressionTest PageReadWorkRegressionTest DocumentFolderCacheRegressionTest) ;;
  qa331_focused) classes=(Qa01ReadingPositionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest Qa00RotationLifecycleTest Qa02MissingAnchorTest AnalyticsReadCancellationTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest SearchLifecycleRegressionTest PageReadWorkRegressionTest DocumentFolderCacheRegressionTest PreviewReuseRegressionTest TgsPreviewSourceRegressionTest TgsRenderingIntegrationTest) ;;
  qa338_focused) classes=(Qa01ReadingPositionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest Qa00RotationLifecycleTest Qa02MissingAnchorTest AnalyticsReadCancellationTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest SearchLifecycleRegressionTest PageReadWorkRegressionTest DocumentFolderCacheRegressionTest PreviewReuseRegressionTest TgsPreviewSourceRegressionTest TgsRenderingIntegrationTest Qa00HelpLifecycleTest MediaSaveIntegrationTest ExportMediaFilenameRegressionTest MissingMediaPlaybackRegressionTest) ;;
  qa340_activity) classes=(HourlyActivityChartTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TrendsIntegrationTest AnalyticsIntegrationTest QaVisualAuditScreenshotsTest) ;;
  qa341_picker) classes=(PickerExportLifecycleTest MediaSaveIntegrationTest ExportMediaFilenameRegressionTest MissingMediaPlaybackRegressionTest HourlyActivityChartTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TrendsIntegrationTest AnalyticsIntegrationTest QaVisualAuditScreenshotsTest) ;;
  integrated_release) classes=(SpeechWindowContinuityTest TranscriptCorrectionProtectionTest MessageMarkMigrationTest FloatingChatDateControllerTest PersonalImagesSafetyTest NotesPaginationAuditTest AnnotationReimportAuditTest MessageAnnotationAuditTest PersonalizationAndMediaAuditTest ImportCancellationRegressionTest FreshImportQueueRegressionTest GalleryThumbnailStateTest FontDialogMenuRegressionTest RoundRingContinuityTest DeepChatContextIntegrationTest FullChatModelScanIntegrationTest ChatQuestionAnalystIntegrationTest RelationshipScanIntegrationTest DeepAnalystOfflineUiTest AnalystBackgroundSearchUiTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TrendsIntegrationTest RelationshipAnalyticsExplanationUiTest RelationshipPaginationRegressionTest ViewerThemeRegressionTest UiMenuTourRegressionTest UiChromeOverlapRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest MultiConversationHomeRegressionTest HistoryEventSearchRegressionTest QaVisualAuditScreenshotsTest MediaFastScrollRegressionTest MediaInfiniteGalleryRegressionTest FloatingRoundReattachRegressionTest FloatingRoundLifecycleRegressionTest RoundPlayerActivityTest MediaPlaybackTest MediaUpgradeRegressionTest Qa00MediaLifecycleTest VoiceSeekUiRegressionTest MusicRecoveryRegressionTest PlaybackLifecycleTest SmoothChatSeekRegressionTest PinnedFocusNavigationRegressionTest Qa01ChatListSizeTest Qa01ReadingPositionTest Qa01TwoChatsTest Qa02MissingAnchorTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest SearchLifecycleRegressionTest PerformanceRegressionTest DrawerAesZipRegressionTest IndependentAesZipRegressionTest EncryptedTelegramImportRegressionTest ArchivePasswordOnDemandRegressionTest ArchivePasswordUiRegressionTest ArchiveReadOnlySafPipeRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest ArchiveEndToEndRegressionTest ProtectedArchiveSessionTest BackupDryRunRegressionTest BackupIntegrityAndroid15RegressionTest BackupSafReadbackRegressionTest FullBackupCustomAssetSafetyRegressionTest FullBackupSourceAccessRegressionTest PortableRestoreRegressionTest RestoreRecoveryTest ImportRollbackRegressionTest DuplicateTelegramIdSafetyTest AttachmentPreviewScreenTest ArchiveIntegrationTest ArchivePreviewIntegrationTest LargeHtmlImportRegressionTest MultipleChatArchiveRegressionTest QaStandaloneHtmlImportRegressionTest RealTelegramExportStructureRegressionTest ZipFooterIntegrityRegressionTest ExportMediaFilenameRegressionTest MediaSaveIntegrationTest MediaAssetsRegressionTest MediaClassifierTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest MissingMediaPlaybackRegressionTest OpusSeekDiagnosticTest TgsRenderingIntegrationTest CollectionsDatabaseTest CustomizationGroupTest MultiConversationRegistryRegressionTest QaTrashRestoreRegressionTest QuoteSavedStoreIntegrationTest TelegramReplyIntegrationTest ConversationPeriodsMigrationTest LocalProfileMigrationTest RelationshipsMigrationTest SchemaCollisionMigrationTest InterfaceFunctionRegressionTest SavedWorkspaceRegressionTest Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest Qa00RotationLifecycleTest QaUiChatNavigationRegressionTest ReadableUiTest UiSmokeTest GroupTimelineReadOnlyRegressionTest GroupTimelineScreenRegressionTest AnalystLoadStressTest InlineTranscriptRegressionTest TranscriptWorkspaceRegressionTest ArchiveImportPathRegressionTest EncryptedZipCodecProbeTest External7ZipRegressionTest SpeechSettingsStoreTest HomePreviewIsolationAndroidTest VisualMediaQueryPerformanceTest PageReadWorkRegressionTest HomeAvatarLoadingTest AnalyticsReadCancellationTest DocumentFolderCacheRegressionTest PreviewReuseRegressionTest TgsPreviewSourceRegressionTest) ;;
  *) echo "Unknown audit suite" >&2; exit 2 ;;
esac
# Use contiguous, disjoint slices of the same original class list.
# Each matrix job starts a fresh emulator; no test is dropped or silently retried.
if [[ -n "$shard" ]]; then
  [[ "$shard" =~ ^[0-3]$ ]] || { echo "Invalid shard" >&2; exit 2; }
  total="${#classes[@]}"
  begin=$((total * shard / 4))
  end=$((total * (shard + 1) / 4))
  classes=("${classes[@]:begin:end-begin}")
  echo "Integrated shard $shard: classes $begin..$((end-1)) of $total"
fi
qualified=()
for class in "${classes[@]}"; do
  test -f "app/src/androidTest/java/org/openarchive/telegram/$class.java" || exit 3
  qualified+=("org.openarchive.telegram.$class")
done
selector=$(IFS=,; echo "${qualified[*]}")
mkdir -p app/build/ui-audit
# Keep the emulator awake and unlocked for genuine hardware Back input.
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
# Wait for boot completion and record the actual system state before touching UI.
adb shell getprop sys.boot_completed | tr -d '\r' | grep -qx 1
adb shell dumpsys window windows > app/build/ui-audit/windows-before.txt
adb shell dumpsys activity activities > app/build/ui-audit/activities-before.txt
bash .github/scripts/emulator-preflight.sh app/build/ui-audit
adb logcat -c
result=0
bash .github/scripts/gradle-ci-retry.sh --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true "-Pandroid.testInstrumentationRunnerArguments.class=$selector" || result=$?
mkdir -p app/build/ui-audit
adb logcat -d -t 5000 > app/build/ui-audit/logcat.txt || true
# Preserve benchmark output even when general logcat rolls past the last test.
adb logcat -d -s SpeechBenchmark:I NativeUiQA:I '*:S' > app/build/ui-audit/model-benchmarks.txt || true
adb logcat -d -s TG_ARCHIVE_BENCH:I '*:S' > app/build/ui-audit/viewer-performance.txt || true
cat app/build/ui-audit/viewer-performance.txt
if [[ "$suite" == qa137_speech || "$suite" == qa141_giga || "$suite" == integrated_native_ui || "$suite" == qa184_human_speech ]]; then
  cat app/build/ui-audit/model-benchmarks.txt
fi
adb shell dumpsys window windows > app/build/ui-audit/windows.txt || true
adb shell dumpsys activity activities > app/build/ui-audit/activities.txt || true
adb shell dumpsys activity lastanr > app/build/ui-audit/last-anr.txt || true
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' > app/build/ui-audit/focus-after.txt || true
# Record a system overlay rather than mislabeling the application's UI.
if grep -E 'Application Not Responding:|Application Error:' app/build/ui-audit/focus-after.txt; then
  echo "System/app error dialog observed; inspect focus-after.txt and last-anr.txt" >&2
  if [[ "$result" == 0 ]]; then result=5; fi
fi
if [[ ",$selector," == *,org.openarchive.telegram.QaVisualAuditScreenshotsTest,* || "$suite" == menu_tour ]]; then
  # Require every numbered synthetic capture for the full visual walkthrough.
  captures_complete(){
    for number in $(seq -w 1 26); do
      find app/build/ui-audit -name "${number}-*.png" -size +12000c -print -quit | grep -q . || return 1
    done
    find app/build/ui-audit -name "05-chat.png" -size +12000c -print -quit | grep -q . || return 1
    find app/build/ui-audit -name "05-chat-connected.png" -size +12000c -print -quit | grep -q . || return 1
  }
  # MediaStore publication and ADB reconnection can lag behind instrumentation.
  # Retry collecting real captures; never manufacture screenshots or waive the gate.
  for attempt in 1 2 3 4 5; do
    adb pull /sdcard/Download/ app/build/ui-audit/ || true
    adb pull /sdcard/Pictures/TelegramViewerVisualAudit/ app/build/ui-audit/ || true
    if [[ "${1:-}" == menu_tour ]] || captures_complete; then break; fi
    sleep 3
  done
  if [[ "${1:-}" != menu_tour ]] && ! captures_complete; then
    echo "Missing one or more of 27 synthetic screen captures from visual audit" >&2
    if [[ "$result" == 0 ]]; then result=4; fi
  fi
fi
if [[ ",$selector," == *,org.openarchive.telegram.RoundRingContinuityTest,* ]]; then
  for name in round-ring-inline round-ring-floating round-home-transport; do
    adb pull "/sdcard/Download/$name.png" "app/build/ui-audit/$name.png" || true
    if [[ ! -s "app/build/ui-audit/$name.png" && "$result" == 0 && ( "$name" != round-home-transport || "$suite" == qa137_media_polish ) ]]; then
      echo "Missing actual round screenshot: $name" >&2
      result=4
    fi
  done
fi
if [[ ",$selector," == *,org.openarchive.telegram.InlineTranscriptRegressionTest,* ]]; then
  for name in qa142-transcript-expanded qa142-transcript-collapsed; do
    adb pull "/sdcard/Download/$name.png" "app/build/ui-audit/$name.png" || true
    if [[ ! -s "app/build/ui-audit/$name.png" && "$result" == 0 ]]; then
      echo "Missing actual transcript screenshot: $name" >&2
      result=4
    fi
  done
fi
grep -E 'AnalystPerf:|TG_ARCHIVE_BENCH' app/build/ui-audit/logcat.txt | tail -n 40 || true
if [[ "$result" != 0 ]]; then
  grep -E 'PatternSyntaxException|ExceptionInInitializerError|Caused by:|AssertionError' app/build/ui-audit/logcat.txt | tail -n 60 || true
fi
# Capture the real help-navigation failure before the emulator is destroyed.
if [[ "$result" != 0 && ",$selector," == *,org.openarchive.telegram.Qa00HelpLifecycleTest,* ]]; then
  for name in qa338-help-failure.png qa338-help-failure.xml; do
    adb pull "/sdcard/Download/$name" "app/build/ui-audit/$name" || true
  done
fi
# Preserve partial test evidence even if Gradle or a screenshot gate failed.
report_status=0
python3 - "$selector" <<'PY' || report_status=$?
import pathlib, sys, xml.etree.ElementTree as ET
expected = set(sys.argv[1].split(","))
counts = dict.fromkeys(expected, 0)
failed = []
parse_errors = []
seen = set()
for path in sorted(pathlib.Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml")):
    try:
        cases = ET.parse(path).getroot().iter("testcase")
    except (ET.ParseError, OSError) as exc:
        parse_errors.append(f"{path}: {exc}")
        continue
    for case in cases:
        name = case.get("classname")
        if name not in counts:
            continue
        method = name + "." + str(case.get("name"))
        if method in seen:
            parse_errors.append("Duplicate test record: " + method)
            continue
        seen.add(method)
        problem = next((case.find(tag) for tag in ("failure", "error", "skipped") if case.find(tag) is not None), None)
        if problem is not None:
            failed.append(method + " [" + problem.tag + "] " + (problem.get("message") or "")[:300])
        else:
            counts[name] += 1
lines = [f"{name}: {count} passed" for name, count in sorted(counts.items())]
lines.append(f"Total passed: {sum(counts.values())}")
lines.extend("Not passed: " + name for name in failed)
lines.extend("Report error: " + error for error in parse_errors)
lines.extend("No successful test: " + name for name, count in sorted(counts.items()) if count == 0)
report = "\n".join(lines) + "\n"
pathlib.Path("app/build/ui-audit/results.txt").write_text(report, encoding="utf-8")
print(report)
if failed or parse_errors or any(count == 0 for count in counts.values()):
    sys.exit("Integrated audit failed or a selected class did not execute")
PY
if [[ "$result" != 0 ]]; then exit "$result"; fi
exit "$report_status"
