package com.cnpstar.framesafe.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.ads.AdMobCoordinator
import com.cnpstar.framesafe.ads.PrivacyFormOutcome
import com.cnpstar.framesafe.export.ExportResult
import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.ui.components.AuditSheetExportSheet
import com.cnpstar.framesafe.ui.components.BatchBundleExportSheet
import com.cnpstar.framesafe.ui.components.CustomPresetEditorDialog
import com.cnpstar.framesafe.ui.components.EditBoxTextDialog
import com.cnpstar.framesafe.ui.components.ExportOptionsBottomSheet
import com.cnpstar.framesafe.ui.components.ExportSuccessDialog
import com.cnpstar.framesafe.ui.components.PrivacySettingsBottomSheet
import com.cnpstar.framesafe.ui.components.SessionProUnlockDialog
import com.cnpstar.framesafe.ui.components.StudioControlPanel
import com.cnpstar.framesafe.ui.components.StudioPreviewStage
import com.cnpstar.framesafe.ui.theme.ObsidianBackground
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import com.cnpstar.framesafe.ui.theme.StudioBorder
import com.cnpstar.framesafe.ui.theme.StudioSurfaceElevated
import com.cnpstar.framesafe.viewmodel.ExportSheetMode
import com.cnpstar.framesafe.viewmodel.ExportUiState
import com.cnpstar.framesafe.viewmodel.SelectedMedia
import com.cnpstar.framesafe.viewmodel.StudioViewModel

@Composable
fun FrameSafeScreen(
    activity: Activity,
    viewModel: StudioViewModel,
    adCoordinator: AdMobCoordinator,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val adState by adCoordinator.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> viewModel.onMediaPicked(uri) },
    )

    val calibrationPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(2),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.calibrateFromScreenshotUris(uris)
            }
        },
    )

    val safeAccentColor = remember(uiState.safeAccentHex) {
        parseHexColor(uiState.safeAccentHex, SafeZoneMint)
    }

    LaunchedEffect(uiState.snackbarNonce) {
        val msgRes = uiState.snackbarMessageRes ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(resources.getString(msgRes))
        viewModel.clearSnackbar()
    }

    // Immediate post-save interstitial ordering:
    // Show preloaded interstitial (max 1/session, 2-min cooldown) BEFORE Share dialog opens.
    val readyExport = (uiState.exportState as? ExportUiState.ReadyToAnnounce)?.result
    LaunchedEffect(readyExport) {
        if (readyExport != null) {
            adCoordinator.maybeShowPostSaveInterstitial(activity) {
                viewModel.onPostSaveInterstitialFinished(readyExport)
            }
        }
    }

    // Single authoritative BackHandler for active overlay modals via OnBackPressedDispatcher
    val hasActiveOverlayModal = uiState.showSettingsSheet ||
        uiState.activeExportSheet != null ||
        uiState.pendingProGate != null ||
        uiState.editingPreset != null ||
        uiState.editingBoxTextId != null ||
        uiState.showAuditSheetDialog ||
        uiState.showBatchBundleDialog ||
        uiState.exportState is ExportUiState.Success ||
        uiState.isFrameEditMode

    BackHandler(enabled = hasActiveOverlayModal) {
        when {
            uiState.editingBoxTextId != null -> viewModel.dismissEditBoxTextDialog()
            uiState.editingPreset != null -> viewModel.dismissCustomPresetEditor()
            uiState.activeExportSheet != null -> viewModel.dismissExportSheet()
            uiState.showAuditSheetDialog -> viewModel.dismissAuditSheetDialog()
            uiState.showBatchBundleDialog -> viewModel.dismissBatchBundleDialog()
            uiState.pendingProGate != null -> viewModel.dismissProGateDialog()
            uiState.exportState is ExportUiState.Success -> viewModel.dismissExportSuccess()
            uiState.showSettingsSheet -> viewModel.dismissSettingsSheet()
            uiState.isFrameEditMode -> viewModel.toggleFrameEditMode()
        }
    }

    fun launchShareIntent(result: ExportResult) {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = result.mimeType
                putExtra(Intent.EXTRA_STREAM, result.shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                sendIntent,
                resources.getString(R.string.export_share_chooser),
            )
            context.startActivity(chooser)
        }.onFailure {
            viewModel.showSnackbar(R.string.error_share_failed)
        }
    }

    fun copySelectedBoxCoordinates() {
        val box = uiState.selectedBox ?: return
        val metrics = CollisionEngine.computePixelMetrics(box, uiState.activeProfile)
        val collision = uiState.collisionResults[box.id]
        val statusLabel = resources.getString(
            if (collision?.isSafe != false) R.string.status_safe else R.string.status_collision,
        )
        val boxLabel = resources.getString(
            when (box.kind) {
                PlacementBoxKind.HOOK_TITLE -> R.string.box_hook_chip
                PlacementBoxKind.CAPTION_BLOCK -> R.string.box_caption_chip
                PlacementBoxKind.BRAND_LOGO -> R.string.box_logo_chip
            },
        )
        val platformName = uiState.activeCustomPreset?.name
            ?: resources.getString(uiState.activePlatform.fullNameRes)
        val text = CollisionEngine.formatClipboardCoordinates(
            boxLabel = boxLabel,
            platformName = platformName,
            metrics = metrics,
            statusLabel = statusLabel,
        )
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(boxLabel, text))
        viewModel.showSnackbar(R.string.coords_copied_toast)
    }

    Scaffold(
        containerColor = ObsidianBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            StudioTopBar(
                selectedMedia = uiState.selectedMedia,
                onPickMedia = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                },
                onUseSample = { viewModel.useSampleScene() },
                onOpenSettings = { viewModel.openSettingsSheet() },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            val isExpandedScreen = maxWidth >= 600.dp

            if (isExpandedScreen) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioPreviewStage(
                        selectedMedia = uiState.selectedMedia,
                        profile = uiState.activeProfile,
                        mediaSpec = uiState.mediaSpec,
                        showUiSimulation = uiState.showUiSimulation,
                        visualMode = uiState.visualMode,
                        showFeed45Guide = uiState.showFeed45Guide,
                        showGrid34Guide = uiState.showGrid34Guide,
                        showCenterAxis = uiState.showCenterAxis,
                        showRuleOfThirds = uiState.showRuleOfThirds,
                        showSplit5050 = uiState.showSplit5050,
                        showDeviceCrop = uiState.showDeviceCrop,
                        showDangerHeatmap = uiState.showDangerHeatmap,
                        showWipeSlider = uiState.showWipeSlider,
                        wipeFraction = uiState.wipeFraction,
                        onWipeFractionChanged = viewModel::updateWipeFraction,
                        fillViewport = uiState.fillViewport,
                        isGuidesHiddenForCompare = uiState.isBeforeAfterPeekActive,
                        onToggleGuidesCompare = viewModel::toggleBeforeAfterPeek,
                        placementBoxes = uiState.placementBoxes,
                        selectedBoxId = uiState.selectedBoxId,
                        collisionResults = uiState.collisionResults,
                        onSelectBox = viewModel::selectPlacementBox,
                        onUpdateBoxRect = viewModel::updatePlacementBoxRect,
                        onHook3sChecked = viewModel::markHook3sChecked,
                        onVideoProgressChanged = viewModel::updateVideoProgress,
                        onMediaLoaded = viewModel::onMediaLoadedSuccessfully,
                        onMediaLoadError = viewModel::onMediaLoadError,
                        safeAccentColor = safeAccentColor,
                        dangerOpacity = uiState.dangerOpacity,
                        bracketStyle = uiState.bracketStyle,
                        unitDisplayMode = uiState.unitDisplayMode,
                        isFrameEditMode = uiState.isFrameEditMode,
                        onEdgeRectChanged = viewModel::updateActivePlatformEdgeRect,
                        deviceVariant = uiState.deviceVariant,
                        isRtlLayout = uiState.isRtlLayout,
                        useRealisticUiSkin = uiState.useRealisticUiSkin,
                        modifier = Modifier.weight(1.05f).fillMaxHeight(),
                    )

                    Box(
                        modifier = Modifier.weight(0.95f).fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        StudioControlPanel(
                            uiState = uiState,
                            adState = adState,
                            onSelectTab = viewModel::selectTab,
                            onDismissFirstRunTip = viewModel::dismissFirstRunTip,
                            onPlatformSelected = viewModel::onPlatformSelected,
                            onSelectCustomPreset = viewModel::selectCustomPreset,
                            onNewCustomPreset = viewModel::openNewCustomPresetEditor,
                            onEditCustomPreset = viewModel::openEditCustomPreset,
                            onToggleHeatmap = viewModel::toggleDangerHeatmap,
                            onToggleUiSimulation = viewModel::toggleUiSimulation,
                            onCycleVisualMode = viewModel::cycleVisualMode,
                            onToggleFeed45 = viewModel::toggleFeed45Guide,
                            onToggleGrid34 = viewModel::toggleGrid34Guide,
                            onToggleCenterAxis = viewModel::toggleCenterAxis,
                            onToggleRuleOfThirds = viewModel::toggleRuleOfThirds,
                            onToggleSplit5050 = viewModel::toggleSplit5050,
                            onToggleDeviceCrop = viewModel::toggleDeviceCrop,
                            onToggleWipeSlider = viewModel::toggleWipeSlider,
                            onToggleFillViewport = viewModel::toggleFillViewport,
                            onTogglePlacementBox = viewModel::togglePlacementBox,
                            onResetPlacementBoxes = viewModel::resetPlacementBoxes,
                            onCopyCoordinates = ::copySelectedBoxCoordinates,
                            onOpenExportSheet = viewModel::openExportSheet,
                            onOpenAuditSheet = viewModel::openAuditSheetDialog,
                            onOpenBatchBundle = viewModel::openBatchBundleDialog,
                            onToggleFrameEditMode = viewModel::toggleFrameEditMode,
                            onResetPlatformOverride = viewModel::resetActivePlatformOverride,
                            onRegistryPillClick = {
                                viewModel.openSettingsSheet()
                                viewModel.checkRegistryUpdates()
                            },
                            onCycleDeviceVariant = viewModel::cycleDeviceVariant,
                            onToggleRtlLayout = viewModel::toggleRtlLayout,
                            onToggleRealisticUiSkin = viewModel::toggleRealisticUiSkin,
                            onAutoFixSelectedBox = viewModel::autoFixSelectedBox,
                            onEditSelectedBoxText = { viewModel.openEditBoxTextDialog() },
                            scrollControlsWithFixedBanner = true,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioPreviewStage(
                        selectedMedia = uiState.selectedMedia,
                        profile = uiState.activeProfile,
                        mediaSpec = uiState.mediaSpec,
                        showUiSimulation = uiState.showUiSimulation,
                        visualMode = uiState.visualMode,
                        showFeed45Guide = uiState.showFeed45Guide,
                        showGrid34Guide = uiState.showGrid34Guide,
                        showCenterAxis = uiState.showCenterAxis,
                        showRuleOfThirds = uiState.showRuleOfThirds,
                        showSplit5050 = uiState.showSplit5050,
                        showDeviceCrop = uiState.showDeviceCrop,
                        showDangerHeatmap = uiState.showDangerHeatmap,
                        showWipeSlider = uiState.showWipeSlider,
                        wipeFraction = uiState.wipeFraction,
                        onWipeFractionChanged = viewModel::updateWipeFraction,
                        fillViewport = uiState.fillViewport,
                        isGuidesHiddenForCompare = uiState.isBeforeAfterPeekActive,
                        onToggleGuidesCompare = viewModel::toggleBeforeAfterPeek,
                        placementBoxes = uiState.placementBoxes,
                        selectedBoxId = uiState.selectedBoxId,
                        collisionResults = uiState.collisionResults,
                        onSelectBox = viewModel::selectPlacementBox,
                        onUpdateBoxRect = viewModel::updatePlacementBoxRect,
                        onHook3sChecked = viewModel::markHook3sChecked,
                        onVideoProgressChanged = viewModel::updateVideoProgress,
                        onMediaLoaded = viewModel::onMediaLoadedSuccessfully,
                        onMediaLoadError = viewModel::onMediaLoadError,
                        safeAccentColor = safeAccentColor,
                        dangerOpacity = uiState.dangerOpacity,
                        bracketStyle = uiState.bracketStyle,
                        unitDisplayMode = uiState.unitDisplayMode,
                        isFrameEditMode = uiState.isFrameEditMode,
                        onEdgeRectChanged = viewModel::updateActivePlatformEdgeRect,
                        deviceVariant = uiState.deviceVariant,
                        isRtlLayout = uiState.isRtlLayout,
                        useRealisticUiSkin = uiState.useRealisticUiSkin,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )

                    StudioControlPanel(
                        uiState = uiState,
                        adState = adState,
                        onSelectTab = viewModel::selectTab,
                        onDismissFirstRunTip = viewModel::dismissFirstRunTip,
                        onPlatformSelected = viewModel::onPlatformSelected,
                        onSelectCustomPreset = viewModel::selectCustomPreset,
                        onNewCustomPreset = viewModel::openNewCustomPresetEditor,
                        onEditCustomPreset = viewModel::openEditCustomPreset,
                        onToggleHeatmap = viewModel::toggleDangerHeatmap,
                        onToggleUiSimulation = viewModel::toggleUiSimulation,
                        onCycleVisualMode = viewModel::cycleVisualMode,
                        onToggleFeed45 = viewModel::toggleFeed45Guide,
                        onToggleGrid34 = viewModel::toggleGrid34Guide,
                        onToggleCenterAxis = viewModel::toggleCenterAxis,
                        onToggleRuleOfThirds = viewModel::toggleRuleOfThirds,
                        onToggleSplit5050 = viewModel::toggleSplit5050,
                        onToggleDeviceCrop = viewModel::toggleDeviceCrop,
                        onToggleWipeSlider = viewModel::toggleWipeSlider,
                        onToggleFillViewport = viewModel::toggleFillViewport,
                        onTogglePlacementBox = viewModel::togglePlacementBox,
                        onResetPlacementBoxes = viewModel::resetPlacementBoxes,
                        onCopyCoordinates = ::copySelectedBoxCoordinates,
                        onOpenExportSheet = viewModel::openExportSheet,
                        onOpenAuditSheet = viewModel::openAuditSheetDialog,
                        onOpenBatchBundle = viewModel::openBatchBundleDialog,
                        onToggleFrameEditMode = viewModel::toggleFrameEditMode,
                        onResetPlatformOverride = viewModel::resetActivePlatformOverride,
                        onRegistryPillClick = {
                            viewModel.openSettingsSheet()
                            viewModel.checkRegistryUpdates()
                        },
                        onCycleDeviceVariant = viewModel::cycleDeviceVariant,
                        onToggleRtlLayout = viewModel::toggleRtlLayout,
                        onToggleRealisticUiSkin = viewModel::toggleRealisticUiSkin,
                        onAutoFixSelectedBox = viewModel::autoFixSelectedBox,
                        onEditSelectedBoxText = { viewModel.openEditBoxTextDialog() },
                    )
                }
            }
        }
    }

    // Unified Session Pro Unlock dialog (Common Box + Heatmap + A/B Wipe + Custom Presets)
    uiState.pendingProGate?.let { gate ->
        SessionProUnlockDialog(
            onConfirmWatchAd = {
                viewModel.dismissProGateDialog()
                adCoordinator.showRewardedAd(
                    activity = activity,
                    onRewardEarned = { viewModel.onProGateRewardEarned(gate) },
                    onNotReady = { viewModel.showSnackbar(R.string.ad_not_ready_message) },
                    onDismissedWithoutReward = { viewModel.showSnackbar(R.string.ad_reward_not_earned) },
                )
            },
            onDismiss = { viewModel.dismissProGateDialog() },
        )
    }

    // Custom Preset Editor dialog
    uiState.editingPreset?.let { preset ->
        val isExisting = uiState.customPresets.any { it.id == preset.id }
        CustomPresetEditorDialog(
            initialPreset = preset,
            isExisting = isExisting,
            onSave = viewModel::saveCustomPreset,
            onDelete = viewModel::deleteCustomPreset,
            onDismiss = viewModel::dismissCustomPresetEditor,
        )
    }

    // Lightweight Placement Box Custom Text Editor dialog
    uiState.editingBox?.let { box ->
        EditBoxTextDialog(
            box = box,
            onSave = { updatedText -> viewModel.updatePlacementBoxText(box.id, updatedText) },
            onDismiss = viewModel::dismissEditBoxTextDialog,
        )
    }

    // Multi-format Template / Marked Frame Export Sheet
    uiState.activeExportSheet?.let { sheetMode ->
        val selectedFormat = if (sheetMode == ExportSheetMode.TEMPLATE) {
            uiState.selectedTemplateFormat
        } else {
            uiState.selectedFrameFormat
        }
        ExportOptionsBottomSheet(
            mode = sheetMode,
            platformMode = uiState.activePlatform,
            platformSlugOverride = uiState.activeCustomPreset?.fileSlug(),
            selectedFormat = selectedFormat,
            beforeAfterSplit = uiState.exportBeforeAfterSplit,
            onSelectFormat = { format ->
                if (sheetMode == ExportSheetMode.TEMPLATE) {
                    viewModel.selectTemplateFormat(format)
                } else {
                    viewModel.selectFrameFormat(format)
                }
            },
            onToggleBeforeAfterSplit = viewModel::toggleExportBeforeAfterSplit,
            onConfirmWatchAdAndExport = {
                val chosenFormat = selectedFormat
                val chosenSplit = sheetMode == ExportSheetMode.MARKED_FRAME && uiState.exportBeforeAfterSplit
                viewModel.dismissExportSheet()
                adCoordinator.showRewardedAd(
                    activity = activity,
                    onRewardEarned = { viewModel.onExportRewardEarned(chosenFormat, chosenSplit) },
                    onNotReady = { viewModel.showSnackbar(R.string.ad_not_ready_message) },
                    onDismissedWithoutReward = { viewModel.showSnackbar(R.string.ad_reward_not_earned) },
                )
            },
            onDismiss = { viewModel.dismissExportSheet() },
        )
    }

    // 2x2 Client Audit Contact Sheet export sheet
    if (uiState.showAuditSheetDialog) {
        AuditSheetExportSheet(
            isVideo = uiState.selectedMedia is SelectedMedia.Video,
            timestampsMs = uiState.auditTimestampsMs,
            currentVideoPositionMs = uiState.currentVideoPositionMs,
            onSetTimestampSlot = viewModel::setAuditTimestampSlotToCurrent,
            onConfirmWatchAdAndExport = {
                viewModel.dismissAuditSheetDialog()
                adCoordinator.showRewardedAd(
                    activity = activity,
                    onRewardEarned = { viewModel.onAuditSheetRewardEarned() },
                    onNotReady = { viewModel.showSnackbar(R.string.ad_not_ready_message) },
                    onDismissedWithoutReward = { viewModel.showSnackbar(R.string.ad_reward_not_earned) },
                )
            },
            onDismiss = { viewModel.dismissAuditSheetDialog() },
        )
    }

    // 5-Platform Batch / ZIP Template Pack export sheet
    if (uiState.showBatchBundleDialog) {
        BatchBundleExportSheet(
            onConfirmWatchAdAndExport = { asZip ->
                viewModel.dismissBatchBundleDialog()
                adCoordinator.showRewardedAd(
                    activity = activity,
                    onRewardEarned = { viewModel.onBatchBundleRewardEarned(asZip) },
                    onNotReady = { viewModel.showSnackbar(R.string.ad_not_ready_message) },
                    onDismissedWithoutReward = { viewModel.showSnackbar(R.string.ad_reward_not_earned) },
                )
            },
            onDismiss = { viewModel.dismissBatchBundleDialog() },
        )
    }

    // Post-export Share confirmation dialog
    (uiState.exportState as? ExportUiState.Success)?.let { success ->
        ExportSuccessDialog(
            result = success.result,
            onShare = { launchShareIntent(success.result) },
            onDismiss = { viewModel.dismissExportSuccess() },
        )
    }

    // Privacy & Studio Info bottom sheet (UMP Privacy Options re-entry)
    if (uiState.showSettingsSheet) {
        PrivacySettingsBottomSheet(
            isPrivacyOptionsRequired = adState.isPrivacyOptionsRequired,
            onOpenPrivacyOptions = {
                adCoordinator.showPrivacyOptionsForm(activity) { outcome ->
                    when (outcome) {
                        PrivacyFormOutcome.UPDATED ->
                            viewModel.showSnackbar(R.string.settings_privacy_updated)
                        PrivacyFormOutcome.UNAVAILABLE ->
                            viewModel.showSnackbar(R.string.settings_privacy_unavailable)
                        PrivacyFormOutcome.ERROR ->
                            viewModel.showSnackbar(R.string.settings_privacy_error)
                    }
                }
            },
            onDismiss = { viewModel.dismissSettingsSheet() },
            safeAccentHex = uiState.safeAccentHex,
            dangerOpacity = uiState.dangerOpacity,
            bracketStyle = uiState.bracketStyle,
            unitDisplayMode = uiState.unitDisplayMode,
            autoSyncEnabled = uiState.autoSyncEnabled,
            registryVersion = uiState.registryVersion,
            registryUpdatedAt = uiState.registryUpdatedAt,
            isCheckingRegistry = uiState.isCheckingRegistry,
            registrySyncMessage = uiState.registrySyncMessage,
            registrySyncError = uiState.registrySyncError,
            pendingRegistryVersion = uiState.pendingRegistryUpdate?.registryVersion,
            pendingRegistryDiffs = uiState.pendingRegistryDiffs,
            calibrationSummary = uiState.lastCalibrationResult?.summary,
            calibrationConfidence = uiState.lastCalibrationResult?.confidence,
            isCalibrating = uiState.isCalibrating,
            onSelectSafeAccentHex = viewModel::setSafeAccentHex,
            onChangeDangerOpacity = viewModel::setDangerOpacity,
            onSelectBracketStyle = viewModel::setBracketStyle,
            onSelectUnitDisplayMode = viewModel::setUnitDisplayMode,
            onToggleAutoSync = viewModel::setAutoSyncEnabled,
            onCheckRegistryUpdates = { viewModel.checkRegistryUpdates() },
            onApplyRegistryUpdate = viewModel::applyPendingRegistryUpdate,
            onLaunchScreenshotCalibration = {
                calibrationPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
        )
    }
}

private fun parseHexColor(hex: String, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color =
    runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(fallback)

@Composable
private fun StudioTopBar(
    selectedMedia: SelectedMedia,
    onPickMedia: () -> Unit,
    onUseSample: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(SafeZoneMint, RoundedCornerShape(3.dp)),
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val badgeRes = when (selectedMedia) {
                    SelectedMedia.Sample -> R.string.badge_sample_scene
                    is SelectedMedia.Image -> R.string.badge_image_scene
                    is SelectedMedia.Video -> R.string.badge_video_scene
                }
                Text(
                    text = stringResource(badgeRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = SafeZoneMint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selectedMedia !is SelectedMedia.Sample) {
                TextButton(
                    onClick = onUseSample,
                    modifier = Modifier.testTag("use_sample_button"),
                ) {
                    Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.action_use_sample), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Button(
                onClick = onPickMedia,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioSurfaceElevated,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(1.dp, StudioBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("pick_media_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_pick_media),
                    tint = SafeZoneMint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_pick_media),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("privacy_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_privacy_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
