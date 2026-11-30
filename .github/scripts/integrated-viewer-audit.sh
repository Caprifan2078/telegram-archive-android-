#!/usr/bin/env bash
set -euo pipefail
case "${1:-}" in
  import) classes=(DrawerAesZipRegressionTest IndependentAesZipRegressionTest EncryptedTelegramImportRegressionTest ArchivePasswordOnDemandRegressionTest ArchivePasswordUiRegressionTest ArchiveReadOnlySafPipeRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest ArchiveEndToEndRegressionTest) ;;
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
  media_export) classes=(ExportMediaFilenameRegressionTest MediaSaveIntegrationTest MediaAssetsRegressionTest MediaClassifierTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest MissingMediaPlaybackRegressionTest OpusSeekDiagnosticTest TgsRenderingIntegrationTest) ;;
  chat_storage) classes=(CollectionsDatabaseTest CustomizationGroupTest MultiConversationRegistryRegressionTest QaTrashRestoreRegressionTest QuoteSavedStoreIntegrationTest TelegramReplyIntegrationTest) ;;
  migrations) classes=(ConversationPeriodsMigrationTest LocalProfileMigrationTest RelationshipsMigrationTest SchemaCollisionMigrationTest) ;;
  reading) classes=(SmoothChatSeekRegressionTest PinnedFocusNavigationRegressionTest Qa01ChatListSizeTest Qa01ReadingPositionTest Qa01TwoChatsTest Qa02MissingAnchorTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest) ;;
  ui_legacy) classes=(InterfaceFunctionRegressionTest SavedWorkspaceRegressionTest Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest Qa00RotationLifecycleTest QaUiChatNavigationRegressionTest ReadableUiTest UiSmokeTest) ;;
  history_export) classes=(ConversationPdfExporterTest GroupTimelineReadOnlyRegressionTest GroupTimelineScreenRegressionTest) ;;
  premium_ui) classes=(UiMenuTourRegressionTest UiChromeOverlapRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest MultiConversationHomeRegressionTest QaVisualAuditScreenshotsTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest RelationshipAnalyticsExplanationUiTest ViewerThemeRegressionTest) ;;
  premium_players) classes=(MusicRecoveryRegressionTest RoundPlayerActivityTest PlaybackLifecycleTest MissingMediaPlaybackRegressionTest AttachmentPreviewScreenTest MediaFastScrollRegressionTest) ;;
  home_reading) classes=(Qa01ChatListSizeTest Qa01TwoChatsTest MultiConversationHomeRegressionTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest QaUiChatNavigationRegressionTest) ;;
  interface_audit) classes=(InterfaceFunctionRegressionTest UiChromeOverlapRegressionTest QaUiChatNavigationRegressionTest MediaInfiniteGalleryRegressionTest MediaFastScrollRegressionTest SearchLifecycleRegressionTest ChronologyHubRegressionTest) ;;
  current_help) classes=(Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest UiMenuTourRegressionTest Qa01TwoChatsTest ConversationPdfExporterTest) ;;
  chat_polish) classes=(ChatVisualConsistencyRegressionTest ViewerThemeRegressionTest UiChromeOverlapRegressionTest QaVisualAuditScreenshotsTest LightAnalyticsVisualTest MediaGridResponsiveAndroidTest) ;;
  section_clarity) classes=(SavedWorkspaceRegressionTest QuoteSavedStoreIntegrationTest Qa00NavigationCoreTest ChronologyHubRegressionTest RelationshipAnalyticsExplanationUiTest RelationshipPaginationRegressionTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest QaVisualAuditScreenshotsTest GroupTimelineScreenRegressionTest) ;;
  event_management) classes=(RelationshipPaginationRegressionTest RelationshipsMigrationTest HistoryEventSearchRegressionTest ChronologyHubRegressionTest RelationshipAnalyticsExplanationUiTest) ;;
  zip_codec_probe) classes=(EncryptedZipCodecProbeTest) ;;
  final_password_ui) classes=(ArchiveImportPathRegressionTest ArchiveReadOnlySafPipeRegressionTest SearchLifecycleRegressionTest External7ZipRegressionTest ArchivePasswordUiRegressionTest ArchivePasswordOnDemandRegressionTest IndependentAesZipRegressionTest DrawerAesZipRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest EncryptedTelegramImportRegressionTest ArchiveEndToEndRegressionTest ProtectedArchiveSessionTest RelationshipPaginationRegressionTest SavedWorkspaceRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest ViewerThemeRegressionTest QaVisualAuditScreenshotsTest UiChromeOverlapRegressionTest) ;;
  physical_polish) classes=(FontDialogMenuRegressionTest MediaUpgradeRegressionTest Qa02ReadingProgressIsolationTest ConversationPdfExporterTest TgsRenderingIntegrationTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest AnalyticsSectionNavigationRegressionTest ChatVisualConsistencyRegressionTest RoundRingContinuityTest QaVisualAuditScreenshotsTest) ;;
  background_search) classes=(AnalystBackgroundSearchUiTest) ;;
  integrated_native_ui) classes=(RealAnalystEndToEndUiTest) ;;
  integrated_release) classes=(FontDialogMenuRegressionTest RoundRingContinuityTest DeepChatContextIntegrationTest FullChatModelScanIntegrationTest ChatQuestionAnalystIntegrationTest RelationshipScanIntegrationTest DeepAnalystOfflineUiTest AnalystBackgroundSearchUiTest MediaVisionInputTest AnalyticsIntegrationTest AnalyticsSectionNavigationRegressionTest LightAnalyticsVisualTest TrendsIntegrationTest RelationshipAnalyticsExplanationUiTest RelationshipPaginationRegressionTest ViewerThemeRegressionTest UiMenuTourRegressionTest UiChromeOverlapRegressionTest ChronologyHubRegressionTest ChatVisualConsistencyRegressionTest MultiConversationHomeRegressionTest HistoryEventSearchRegressionTest QaVisualAuditScreenshotsTest MediaFastScrollRegressionTest MediaInfiniteGalleryRegressionTest FloatingRoundReattachRegressionTest FloatingRoundLifecycleRegressionTest RoundPlayerActivityTest MediaPlaybackTest MediaUpgradeRegressionTest Qa00MediaLifecycleTest VoiceSeekUiRegressionTest MusicRecoveryRegressionTest PlaybackLifecycleTest SmoothChatSeekRegressionTest PinnedFocusNavigationRegressionTest Qa01ChatListSizeTest Qa01ReadingPositionTest Qa01TwoChatsTest Qa02MissingAnchorTest Qa02ReadingPositionIsolationTest Qa02ReadingProgressIsolationTest SearchLifecycleRegressionTest PerformanceRegressionTest DrawerAesZipRegressionTest IndependentAesZipRegressionTest EncryptedTelegramImportRegressionTest ArchivePasswordOnDemandRegressionTest ArchivePasswordUiRegressionTest ArchiveReadOnlySafPipeRegressionTest SevenZTelegramImportRegressionTest RarCompatibilityRegressionTest ArchiveEndToEndRegressionTest ProtectedArchiveSessionTest BackupDryRunRegressionTest BackupIntegrityAndroid15RegressionTest BackupSafReadbackRegressionTest FullBackupCustomAssetSafetyRegressionTest FullBackupSourceAccessRegressionTest PortableRestoreRegressionTest RestoreRecoveryTest ImportRollbackRegressionTest DuplicateTelegramIdSafetyTest AttachmentPreviewScreenTest ArchiveIntegrationTest ArchivePreviewIntegrationTest LargeHtmlImportRegressionTest MultipleChatArchiveRegressionTest QaStandaloneHtmlImportRegressionTest RealTelegramExportStructureRegressionTest ZipFooterIntegrityRegressionTest ExportMediaFilenameRegressionTest MediaSaveIntegrationTest MediaAssetsRegressionTest MediaClassifierTest MediaGridResponsiveAndroidTest MediaTabsIsolationTest MissingMediaPlaybackRegressionTest OpusSeekDiagnosticTest TgsRenderingIntegrationTest CollectionsDatabaseTest CustomizationGroupTest MultiConversationRegistryRegressionTest QaTrashRestoreRegressionTest QuoteSavedStoreIntegrationTest TelegramReplyIntegrationTest ConversationPeriodsMigrationTest LocalProfileMigrationTest RelationshipsMigrationTest SchemaCollisionMigrationTest InterfaceFunctionRegressionTest SavedWorkspaceRegressionTest Qa00HelpLifecycleTest Qa00MediaFilterTest Qa00NavigationCoreTest Qa00RotationLifecycleTest QaUiChatNavigationRegressionTest ReadableUiTest UiSmokeTest ConversationPdfExporterTest GroupTimelineReadOnlyRegressionTest GroupTimelineScreenRegressionTest AnalystLoadStressTest) ;;
  *) echo "Unknown audit suite" >&2; exit 2 ;;
esac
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
result=0
gradle --no-daemon --max-workers=2 connectedProtectedArchiveQaAndroidTest -PqaProtectedArchiveInstrumentation=true "-Pandroid.testInstrumentationRunnerArguments.class=$selector" || result=$?
mkdir -p app/build/ui-audit
adb logcat -d -t 5000 > app/build/ui-audit/logcat.txt || true
adb shell dumpsys window windows > app/build/ui-audit/windows.txt || true
adb shell dumpsys activity activities > app/build/ui-audit/activities.txt || true
if [[ "${1:-}" == visual_audit || "${1:-}" == menu_tour || "${1:-}" == navigation || "${1:-}" == premium_ui || "${1:-}" == chat_polish || "${1:-}" == section_clarity || "${1:-}" == final_password_ui || "${1:-}" == integrated_release ]]; then
  # MediaStore publication and ADB reconnection can lag behind instrumentation.
  # Retry collecting real captures; never manufacture screenshots or waive the gate.
  for attempt in 1 2 3 4 5; do
    adb pull /sdcard/Download/ app/build/ui-audit/ || true
    adb pull /sdcard/Pictures/TelegramViewerVisualAudit/ app/build/ui-audit/ || true
    if [[ "${1:-}" == menu_tour ]] || find app/build/ui-audit -name "05-chat*.png" -size +12000c -print -quit | grep -q .; then break; fi
    sleep 3
  done
  if [[ "${1:-}" != menu_tour ]] && ! find app/build/ui-audit -name "05-chat*.png" -size +12000c -print -quit | grep -q .; then
    echo "Missing synthetic chat screenshots from visual audit" >&2
    if [[ "$result" == 0 ]]; then result=4; fi
  fi
fi
if [[ "${1:-}" == media || "${1:-}" == integrated_release ]]; then
  for name in round-ring-inline round-ring-floating; do
    adb pull "/sdcard/Download/$name.png" "app/build/ui-audit/$name.png" || true
    if [[ ! -s "app/build/ui-audit/$name.png" && "$result" == 0 ]]; then
      echo "Missing actual round screenshot: $name" >&2
      result=4
    fi
  done
fi
grep -E 'AnalystPerf:|TG_ARCHIVE_BENCH' app/build/ui-audit/logcat.txt | tail -n 40 || true
if [[ "$result" != 0 ]]; then
  grep -E 'PatternSyntaxException|ExceptionInInitializerError|Caused by:|AssertionError' app/build/ui-audit/logcat.txt | tail -n 60 || true
  exit "$result"
fi
python3 - "$selector" <<'PY'
import pathlib, sys, xml.etree.ElementTree as ET
expected = set(sys.argv[1].split(","))
counts = dict.fromkeys(expected, 0)
failed = []
for path in pathlib.Path("app/build/outputs/androidTest-results").rglob("TEST-*.xml"):
    for case in ET.parse(path).getroot().iter("testcase"):
        name = case.get("classname")
        if name not in counts:
            continue
        if any(case.find(tag) is not None for tag in ("failure", "error", "skipped")):
            failed.append(name + "." + str(case.get("name")))
        else:
            counts[name] += 1
lines = [f"{name}: {count} passed" for name, count in sorted(counts.items())]
lines.append(f"Total passed: {sum(counts.values())}")
lines.extend("Not passed: " + name for name in failed)
report = "\n".join(lines) + "\n"
pathlib.Path("app/build/ui-audit/results.txt").write_text(report, encoding="utf-8")
print(report)
if failed or any(count == 0 for count in counts.values()):
    sys.exit("Integrated audit failed or a selected class did not execute")
PY
