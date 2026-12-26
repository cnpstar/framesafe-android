package com.cnpstar.framesafe.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.data.CustomSafePreset
import com.cnpstar.framesafe.data.MediaSpecInfo
import com.cnpstar.framesafe.data.MediaSpecInspector
import com.cnpstar.framesafe.data.PresetRepository
import com.cnpstar.framesafe.data.ProfileEdgeDiff
import com.cnpstar.framesafe.data.RegistrySnapshot
import com.cnpstar.framesafe.data.RemoteProfileSyncRepository
import com.cnpstar.framesafe.data.StudioPreferencesRepository
import com.cnpstar.framesafe.data.SyncResult
import com.cnpstar.framesafe.export.AuditSheetExporter
import com.cnpstar.framesafe.export.ExportFormat
import com.cnpstar.framesafe.export.ExportOverlayConfig
import com.cnpstar.framesafe.export.ExportResult
import com.cnpstar.framesafe.export.ExportSource
import com.cnpstar.framesafe.export.FrameCaptureException
import com.cnpstar.framesafe.export.PngExportRepository
import com.cnpstar.framesafe.export.ZipBundleExporter
import com.cnpstar.framesafe.model.BoxCollisionResult
import com.cnpstar.framesafe.model.BracketStyle
import com.cnpstar.framesafe.model.CalibrationResult
import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.ContrastAnalyzer
import com.cnpstar.framesafe.model.ContrastResult
import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.ReadabilityRating
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.ScreenshotCalibrator
import com.cnpstar.framesafe.model.UnitDisplayMode
import com.cnpstar.framesafe.model.applyEdgeMargins
import com.cnpstar.framesafe.model.clampSafeRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SelectedMedia {
    data object Sample : SelectedMedia
    data class Image(val uri: Uri) : SelectedMedia
    data class Video(val uri: Uri) : SelectedMedia
}

enum class StudioTab {
    PLATFORMS,
    GUIDES,
    PLACEMENT,
    EXPORT,
}

enum class ExportSheetMode {
    TEMPLATE,
    MARKED_FRAME,
}

enum class ProFeatureGate {
    COMMON_BOX,
    HEATMAP,
    WIPE_SLIDER,
    CUSTOM_PRESET,
}

data class PrePublishAuditState(
    val aspect916Ok: Boolean,
    val noCollisionsOk: Boolean,
    val hook3sChecked: Boolean,
    val coverCenteredOk: Boolean,
    val contrastReadableOk: Boolean,
)

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Exporting : ExportUiState
    data class ReadyToAnnounce(val result: ExportResult) : ExportUiState
    data class Success(val result: ExportResult) : ExportUiState
}

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.PLATFORMS,
    val selectedMedia: SelectedMedia = SelectedMedia.Sample,
    val activePlatform: PlatformMode = PlatformMode.TIKTOK_ORGANIC,
    val isProUnlockedInSession: Boolean = false,
    val showUiSimulation: Boolean = true,
    val visualMode: OverlayVisualMode = OverlayVisualMode.STANDARD,
    val showFeed45Guide: Boolean = false,
    val showGrid34Guide: Boolean = false,
    val showCenterAxis: Boolean = false,
    val showRuleOfThirds: Boolean = false,
    val showSplit5050: Boolean = false,
    val showDeviceCrop: Boolean = false,
    val showDangerHeatmap: Boolean = false,
    val showWipeSlider: Boolean = false,
    val wipeFraction: Float = 0.5f,
    val fillViewport: Boolean = true,
    val isBeforeAfterPeekActive: Boolean = false,
    val customPresets: List<CustomSafePreset> = emptyList(),
    val activeCustomPresetId: String? = null,
    val placementBoxes: List<PlacementTestBox> = emptyList(),
    val selectedBoxId: String? = null,
    val editingBoxTextId: String? = null,
    val collisionResults: Map<String, BoxCollisionResult> = emptyMap(),
    val selectedBoxContrast: ContrastResult? = null,
    val mediaSpec: MediaSpecInfo? = null,
    val currentVideoPositionMs: Long = 0L,
    val currentVideoDurationMs: Long = 0L,
    val hasCheckedHook3s: Boolean = false,
    val auditTimestampsMs: List<Long> = listOf(0L, 1_500L, 3_000L, 5_000L),
    val hasUserEditedAuditTimestamps: Boolean = false,
    val showFirstRunTip: Boolean = false,
    val exportState: ExportUiState = ExportUiState.Idle,
    val activeExportSheet: ExportSheetMode? = null,
    val selectedTemplateFormat: ExportFormat = ExportFormat.TEMPLATE_PNG,
    val selectedFrameFormat: ExportFormat = ExportFormat.FRAME_PNG,
    val exportBeforeAfterSplit: Boolean = false,
    val pendingProGate: ProFeatureGate? = null,
    val editingPreset: CustomSafePreset? = null,
    val showAuditSheetDialog: Boolean = false,
    val showBatchBundleDialog: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val safeAccentHex: String = "#00E5B0",
    val dangerOpacity: Float = 0.26f,
    val bracketStyle: BracketStyle = BracketStyle.VIEWFINDER,
    val unitDisplayMode: UnitDisplayMode = UnitDisplayMode.PX,
    val autoSyncEnabled: Boolean = true,
    val deviceVariant: DeviceVariant = DeviceVariant.STANDARD_9_16,
    val isRtlLayout: Boolean = false,
    val useRealisticUiSkin: Boolean = false,
    val isFrameEditMode: Boolean = false,
    val registrySnapshot: RegistrySnapshot? = null,
    val registryVersion: String = "2026.12.2",
    val registryUpdatedAt: String = "",
    val isCheckingRegistry: Boolean = false,
    val registrySyncMessage: String? = null,
    val registrySyncError: Boolean = false,
    val pendingRegistryUpdate: RegistrySnapshot? = null,
    val pendingRegistryDiffs: List<ProfileEdgeDiff> = emptyList(),
    val platformOverrides: Map<PlatformMode, NormalizedRect> = emptyMap(),
    val lastCalibrationResult: CalibrationResult? = null,
    val isCalibrating: Boolean = false,
    @StringRes val snackbarMessageRes: Int? = null,
    val snackbarNonce: Long = 0L,
) {
    val activeCustomPreset: CustomSafePreset?
        get() = customPresets.firstOrNull { it.id == activeCustomPresetId }

    val activePlatformHasOverride: Boolean
        get() = activePlatform != PlatformMode.CUSTOM_PRESET && platformOverrides.containsKey(activePlatform)

    val activeProfile: SafeZoneProfile
        get() {
            val base: SafeZoneProfile = run {
                if (activePlatform == PlatformMode.CUSTOM_PRESET) {
                    return@run activeCustomPreset?.toSafeZoneProfile() ?: SafeZoneProfiles.commonAll
                }
                if (registrySnapshot == null && platformOverrides.isEmpty()) {
                    return@run SafeZoneProfiles.forMode(activePlatform)
                }
                if (activePlatform == PlatformMode.COMMON_ALL) {
                    val coreModes = listOf(
                        PlatformMode.TIKTOK_ORGANIC,
                        PlatformMode.TIKTOK_AD,
                        PlatformMode.INSTAGRAM_REELS,
                        PlatformMode.YOUTUBE_SHORTS,
                    )
                    val resolvedCore = coreModes.map { mode ->
                        val coreBase = registrySnapshot?.profilesByMode?.get(mode) ?: SafeZoneProfiles.forMode(mode)
                        val ov = platformOverrides[mode]
                        if (ov != null) {
                            applyEdgeMargins(coreBase, ov.top, 1f - ov.bottom, ov.left, 1f - ov.right)
                        } else {
                            coreBase
                        }
                    }
                    val commonLeft = resolvedCore.maxOf { it.safeRect.left }
                    val commonTop = resolvedCore.maxOf { it.safeRect.top }
                    val commonRight = resolvedCore.minOf { it.safeRect.right }
                    val commonBottom = resolvedCore.minOf { it.safeRect.bottom }
                    val commonRightTop = resolvedCore.minOf { it.rightColumnTop }
                    val commonBase = registrySnapshot?.profilesByMode?.get(PlatformMode.COMMON_ALL) ?: SafeZoneProfiles.commonAll
                    val intersected = applyEdgeMargins(
                        base = commonBase,
                        top = commonTop,
                        bottom = 1f - commonBottom,
                        left = commonLeft,
                        right = 1f - commonRight,
                        rightColTop = commonRightTop,
                    )
                    val commonOv = platformOverrides[PlatformMode.COMMON_ALL]
                    return@run if (commonOv != null) {
                        applyEdgeMargins(intersected, commonOv.top, 1f - commonOv.bottom, commonOv.left, 1f - commonOv.right)
                    } else {
                        intersected
                    }
                }
                val baseProfile = registrySnapshot?.profilesByMode?.get(activePlatform) ?: SafeZoneProfiles.forMode(activePlatform)
                val overrideRect = platformOverrides[activePlatform]
                if (overrideRect != null) {
                    applyEdgeMargins(
                        base = baseProfile,
                        top = overrideRect.top,
                        bottom = 1f - overrideRect.bottom,
                        left = overrideRect.left,
                        right = 1f - overrideRect.right,
                    )
                } else {
                    baseProfile
                }
            }
            return SafeZoneProfiles.applyRtlMirror(
                profile = SafeZoneProfiles.applyDeviceVariant(base, deviceVariant),
                isRtl = isRtlLayout,
            )
        }

    val selectedBox: PlacementTestBox?
        get() = placementBoxes.firstOrNull { it.id == selectedBoxId }

    val editingBox: PlacementTestBox?
        get() = placementBoxes.firstOrNull { it.id == editingBoxTextId }

    val prePublishAudit: PrePublishAuditState
        get() {
            val aspectOk = mediaSpec?.isVertical916 ?: true
            val noCollisions = collisionResults.values.all { it.isSafe }
            val hookOk = selectedMedia !is SelectedMedia.Video || hasCheckedHook3s
            val coverOk = showFeed45Guide || showGrid34Guide || showCenterAxis
            val contrastOk = selectedBoxContrast?.let { it.rating != ReadabilityRating.POOR } ?: true
            return PrePublishAuditState(
                aspect916Ok = aspectOk,
                noCollisionsOk = noCollisions,
                hook3sChecked = hookOk,
                coverCenteredOk = coverOk,
                contrastReadableOk = contrastOk,
            )
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = StudioPreferencesRepository(application)
    private val presetRepository = PresetRepository(application)
    private val remoteProfileSyncRepository = RemoteProfileSyncRepository(application)
    private val mediaSpecInspector = MediaSpecInspector(application)
    private val exportRepository = PngExportRepository(application)
    private val auditSheetExporter = AuditSheetExporter(application, exportRepository)
    private val zipBundleExporter = ZipBundleExporter(exportRepository)

    private var previousValidMedia: SelectedMedia = SelectedMedia.Sample
    private var contrastJob: Job? = null
    private var specJob: Job? = null
    private var overridePersistJob: Job? = null
    private var lastContrastPositionBucket: Long = -1L

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = preferencesRepository.preferencesFlow.first()
            val initialSnapshot = remoteProfileSyncRepository.loadInitialSnapshot()
            _uiState.update { current ->
                recomputeCollisions(
                    current.copy(
                        activePlatform = saved.lastFreePlatform,
                        showUiSimulation = saved.showUiSimulation,
                        visualMode = saved.visualMode,
                        showFeed45Guide = saved.showFeed45Guide,
                        showGrid34Guide = saved.showGrid34Guide,
                        showCenterAxis = saved.showCenterAxis,
                        fillViewport = saved.fillViewport,
                        showFirstRunTip = !saved.hasSeenFirstRunTip,
                        safeAccentHex = saved.safeAccentHex,
                        dangerOpacity = saved.dangerOpacity,
                        bracketStyle = saved.bracketStyle,
                        unitDisplayMode = saved.unitDisplayMode,
                        autoSyncEnabled = saved.autoSyncEnabled,
                        deviceVariant = saved.deviceVariant,
                        isRtlLayout = saved.isRtlLayout,
                        useRealisticUiSkin = saved.useRealisticUiSkin,
                        registrySnapshot = initialSnapshot,
                        registryVersion = initialSnapshot?.registryVersion ?: current.registryVersion,
                        registryUpdatedAt = initialSnapshot?.updatedAt.orEmpty(),
                        mediaSpec = mediaSpecInspector.inspectSample(),
                    ),
                )
            }
            if (saved.autoSyncEnabled && initialSnapshot?.remoteFeedUrl?.startsWith("https://") == true) {
                checkRegistryUpdates(silentIfNoUpdateOrError = true)
            }
        }
        viewModelScope.launch {
            remoteProfileSyncRepository.platformOverridesFlow.collect { overrides ->
                _uiState.update { current ->
                    recomputeCollisions(current.copy(platformOverrides = overrides))
                }
            }
        }
        viewModelScope.launch {
            presetRepository.presetsFlow.collect { list ->
                _uiState.update { current ->
                    val validCustomId = current.activeCustomPresetId?.takeIf { id -> list.any { it.id == id } }
                    val nextPlatform = if (current.activePlatform == PlatformMode.CUSTOM_PRESET && validCustomId == null) {
                        PlatformMode.TIKTOK_ORGANIC
                    } else {
                        current.activePlatform
                    }
                    val updated = current.copy(
                        customPresets = list,
                        activeCustomPresetId = validCustomId,
                        activePlatform = nextPlatform,
                    )
                    recomputeCollisions(updated)
                }
            }
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun dismissFirstRunTip() {
        _uiState.update { it.copy(showFirstRunTip = false) }
        viewModelScope.launch { preferencesRepository.markFirstRunTipSeen() }
    }

    fun onMediaPicked(uri: Uri?) {
        if (uri == null) return
        val mimeType = runCatching {
            getApplication<Application>().contentResolver.getType(uri)
        }.getOrNull()

        when {
            mimeType == null -> showSnackbar(R.string.error_media_load)

            mimeType.startsWith("video/") -> {
                previousValidMedia = _uiState.value.selectedMedia
                _uiState.update {
                    it.copy(
                        selectedMedia = SelectedMedia.Video(uri),
                        currentVideoPositionMs = 0L,
                        currentVideoDurationMs = 0L,
                        hasCheckedHook3s = false,
                        hasUserEditedAuditTimestamps = false,
                        isBeforeAfterPeekActive = false,
                        mediaSpec = null,
                    )
                }
                inspectActiveMedia(SelectedMedia.Video(uri))
                scheduleContrastAnalysis(debounceMs = 180L)
            }

            mimeType.startsWith("image/") -> {
                previousValidMedia = _uiState.value.selectedMedia
                _uiState.update {
                    it.copy(
                        selectedMedia = SelectedMedia.Image(uri),
                        currentVideoPositionMs = 0L,
                        currentVideoDurationMs = 0L,
                        hasCheckedHook3s = false,
                        isBeforeAfterPeekActive = false,
                        mediaSpec = null,
                    )
                }
                inspectActiveMedia(SelectedMedia.Image(uri))
                scheduleContrastAnalysis(debounceMs = 120L)
            }

            else -> showSnackbar(R.string.error_media_load)
        }
    }

    fun onMediaLoadedSuccessfully() {
        previousValidMedia = _uiState.value.selectedMedia
    }

    fun onMediaLoadError(@StringRes errorRes: Int) {
        val current = _uiState.value.selectedMedia
        val fallback = if (previousValidMedia == current) SelectedMedia.Sample else previousValidMedia
        previousValidMedia = fallback
        _uiState.update {
            it.copy(
                selectedMedia = fallback,
                currentVideoPositionMs = 0L,
                currentVideoDurationMs = 0L,
                snackbarMessageRes = errorRes,
                snackbarNonce = it.snackbarNonce + 1L,
            )
        }
        inspectActiveMedia(fallback)
        scheduleContrastAnalysis(debounceMs = 100L)
    }

    fun useSampleScene() {
        previousValidMedia = SelectedMedia.Sample
        _uiState.update {
            it.copy(
                selectedMedia = SelectedMedia.Sample,
                currentVideoPositionMs = 0L,
                currentVideoDurationMs = 0L,
                hasCheckedHook3s = false,
                isBeforeAfterPeekActive = false,
                mediaSpec = mediaSpecInspector.inspectSample(),
            )
        }
        scheduleContrastAnalysis(debounceMs = 80L)
    }

    fun updateVideoProgress(positionMs: Long, durationMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)
        _uiState.update { current ->
            val newAuditTs = if (safeDur > 0L && !current.hasUserEditedAuditTimestamps) {
                listOf(
                    0L,
                    1_500L.coerceAtMost(safeDur),
                    3_000L.coerceAtMost(safeDur),
                    (safeDur - 200L).coerceAtLeast(0L),
                )
            } else {
                current.auditTimestampsMs
            }
            val checkedHook = current.hasCheckedHook3s || (safePos in 2_800L..3_300L)
            current.copy(
                currentVideoPositionMs = safePos,
                currentVideoDurationMs = safeDur,
                hasCheckedHook3s = checkedHook,
                auditTimestampsMs = newAuditTs,
            )
        }
        // Only recompute video contrast if paused/stepped bucket moved by >= 500ms while a box is selected
        val bucket = safePos / 500L
        if (_uiState.value.selectedBoxId != null && bucket != lastContrastPositionBucket) {
            lastContrastPositionBucket = bucket
            scheduleContrastAnalysis(debounceMs = 350L)
        }
    }

    fun markHook3sChecked() {
        _uiState.update { it.copy(hasCheckedHook3s = true) }
    }

    fun setAuditTimestampSlotToCurrent(index: Int) {
        if (index !in 0..3) return
        _uiState.update { current ->
            val mutable = current.auditTimestampsMs.toMutableList()
            while (mutable.size < 4) mutable.add(0L)
            mutable[index] = current.currentVideoPositionMs
            current.copy(
                auditTimestampsMs = mutable,
                hasUserEditedAuditTimestamps = true,
            )
        }
    }

    // ---- Platforms, Heatmap, Wipe, Custom Presets (with Session Pro Gate) ----

    fun onPlatformSelected(mode: PlatformMode) {
        val current = _uiState.value
        if (mode == PlatformMode.COMMON_ALL && !current.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.COMMON_BOX) }
            return
        }
        _uiState.update {
            recomputeCollisions(
                it.copy(
                    activePlatform = mode,
                    activeCustomPresetId = if (mode == PlatformMode.CUSTOM_PRESET) it.activeCustomPresetId else null,
                    showDangerHeatmap = false,
                ),
            )
        }
        if (!mode.requiresRewardedUnlock) {
            viewModelScope.launch { preferencesRepository.savePlatform(mode) }
        }
    }

    fun selectCustomPreset(preset: CustomSafePreset) {
        if (!_uiState.value.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.CUSTOM_PRESET) }
            return
        }
        _uiState.update {
            recomputeCollisions(
                it.copy(
                    activePlatform = PlatformMode.CUSTOM_PRESET,
                    activeCustomPresetId = preset.id,
                    showSplit5050 = preset.showSplit5050 || it.showSplit5050,
                    showDangerHeatmap = false,
                ),
            )
        }
    }

    fun openNewCustomPresetEditor() {
        if (!_uiState.value.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.CUSTOM_PRESET) }
            return
        }
        val id = "preset_${System.currentTimeMillis()}"
        _uiState.update {
            it.copy(editingPreset = PresetRepository.defaultNewPreset(id, ""))
        }
    }

    fun openEditCustomPreset(preset: CustomSafePreset) {
        if (!_uiState.value.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.CUSTOM_PRESET) }
            return
        }
        _uiState.update { it.copy(editingPreset = preset) }
    }

    fun dismissCustomPresetEditor() {
        _uiState.update { it.copy(editingPreset = null) }
    }

    fun saveCustomPreset(preset: CustomSafePreset) {
        if (preset.name.isBlank()) return
        _uiState.update { it.copy(editingPreset = null) }
        viewModelScope.launch {
            presetRepository.savePreset(preset)
            _uiState.update {
                recomputeCollisions(
                    it.copy(
                        activePlatform = PlatformMode.CUSTOM_PRESET,
                        activeCustomPresetId = preset.id,
                        showSplit5050 = preset.showSplit5050,
                        showDangerHeatmap = false,
                        snackbarMessageRes = R.string.preset_saved_toast,
                        snackbarNonce = it.snackbarNonce + 1L,
                    ),
                )
            }
        }
    }

    fun deleteCustomPreset(id: String) {
        _uiState.update { it.copy(editingPreset = null) }
        viewModelScope.launch { presetRepository.deletePreset(id) }
    }

    fun toggleDangerHeatmap() {
        val current = _uiState.value
        if (!current.showDangerHeatmap && !current.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.HEATMAP) }
            return
        }
        _uiState.update { it.copy(showDangerHeatmap = !it.showDangerHeatmap) }
    }

    fun toggleWipeSlider() {
        val current = _uiState.value
        if (!current.showWipeSlider && !current.isProUnlockedInSession) {
            _uiState.update { it.copy(pendingProGate = ProFeatureGate.WIPE_SLIDER) }
            return
        }
        _uiState.update {
            it.copy(
                showWipeSlider = !it.showWipeSlider,
                isBeforeAfterPeekActive = false,
            )
        }
    }

    fun updateWipeFraction(fraction: Float) {
        _uiState.update { it.copy(wipeFraction = fraction.coerceIn(0.08f, 0.92f)) }
    }

    fun dismissProGateDialog() {
        _uiState.update { it.copy(pendingProGate = null) }
    }

    fun onProGateRewardEarned(gate: ProFeatureGate) {
        _uiState.update { current ->
            val unlocked = current.copy(
                isProUnlockedInSession = true,
                pendingProGate = null,
                snackbarMessageRes = R.string.pro_unlocked_toast,
                snackbarNonce = current.snackbarNonce + 1L,
            )
            when (gate) {
                ProFeatureGate.COMMON_BOX -> recomputeCollisions(
                    unlocked.copy(
                        activePlatform = PlatformMode.COMMON_ALL,
                        showDangerHeatmap = false,
                    ),
                )

                ProFeatureGate.HEATMAP -> unlocked.copy(showDangerHeatmap = true)
                ProFeatureGate.WIPE_SLIDER -> unlocked.copy(showWipeSlider = true, isBeforeAfterPeekActive = false)
                ProFeatureGate.CUSTOM_PRESET -> unlocked.copy(
                    editingPreset = PresetRepository.defaultNewPreset("preset_${System.currentTimeMillis()}", ""),
                )
            }
        }
    }

    // ---- Guides ----

    fun toggleUiSimulation() {
        val next = !_uiState.value.showUiSimulation
        _uiState.update { it.copy(showUiSimulation = next) }
        viewModelScope.launch { preferencesRepository.saveShowUiSimulation(next) }
    }

    fun cycleVisualMode() {
        val next = _uiState.value.visualMode.next()
        _uiState.update { it.copy(visualMode = next) }
        viewModelScope.launch { preferencesRepository.saveVisualMode(next) }
    }

    fun toggleFeed45Guide() {
        val next = !_uiState.value.showFeed45Guide
        _uiState.update { recomputeCollisions(it.copy(showFeed45Guide = next)) }
        viewModelScope.launch { preferencesRepository.saveFeed45Guide(next) }
    }

    fun toggleGrid34Guide() {
        val next = !_uiState.value.showGrid34Guide
        _uiState.update { recomputeCollisions(it.copy(showGrid34Guide = next)) }
        viewModelScope.launch { preferencesRepository.saveGrid34Guide(next) }
    }

    fun toggleCenterAxis() {
        val next = !_uiState.value.showCenterAxis
        _uiState.update { it.copy(showCenterAxis = next) }
        viewModelScope.launch { preferencesRepository.saveCenterAxis(next) }
    }

    fun toggleRuleOfThirds() {
        _uiState.update { it.copy(showRuleOfThirds = !it.showRuleOfThirds) }
    }

    fun toggleSplit5050() {
        _uiState.update { it.copy(showSplit5050 = !it.showSplit5050) }
    }

    fun toggleDeviceCrop() {
        _uiState.update { recomputeCollisions(it.copy(showDeviceCrop = !it.showDeviceCrop)) }
    }

    fun toggleFillViewport() {
        val next = !_uiState.value.fillViewport
        _uiState.update { it.copy(fillViewport = next) }
        viewModelScope.launch { preferencesRepository.saveFillViewport(next) }
    }

    fun toggleBeforeAfterPeek() {
        _uiState.update {
            it.copy(
                isBeforeAfterPeekActive = !it.isBeforeAfterPeekActive,
                showWipeSlider = if (!it.isBeforeAfterPeekActive) false else it.showWipeSlider,
            )
        }
    }

    // ---- Interactive Placement Test Boxes & Contrast ----

    fun togglePlacementBox(kind: PlacementBoxKind) {
        _uiState.update { current ->
            val existing = current.placementBoxes.firstOrNull { it.kind == kind }
            val nextList = if (existing != null) {
                current.placementBoxes.filterNot { it.id == existing.id }
            } else {
                current.placementBoxes + PlacementTestBox(
                    id = kind.name.lowercase(),
                    kind = kind,
                    rect = kind.defaultRect,
                )
            }
            val nextSelected = when {
                existing == null -> kind.name.lowercase()
                current.selectedBoxId == existing.id -> nextList.lastOrNull()?.id
                else -> current.selectedBoxId
            }
            recomputeCollisions(
                current.copy(
                    placementBoxes = nextList,
                    selectedBoxId = nextSelected,
                    selectedBoxContrast = if (nextSelected == null) null else current.selectedBoxContrast,
                ),
            )
        }
        scheduleContrastAnalysis(debounceMs = 80L)
    }

    fun selectPlacementBox(boxId: String) {
        if (_uiState.value.selectedBoxId == boxId) return
        _uiState.update { it.copy(selectedBoxId = boxId) }
        scheduleContrastAnalysis(debounceMs = 60L)
    }

    fun updatePlacementBoxRect(boxId: String, newRect: NormalizedRect) {
        _uiState.update { current ->
            val updated = current.placementBoxes.map { box ->
                if (box.id == boxId) box.copy(rect = newRect) else box
            }
            recomputeCollisions(
                current.copy(
                    placementBoxes = updated,
                    selectedBoxId = boxId,
                ),
            )
        }
        scheduleContrastAnalysis(debounceMs = 220L)
    }

    fun resetPlacementBoxes() {
        _uiState.update {
            it.copy(
                placementBoxes = emptyList(),
                selectedBoxId = null,
                editingBoxTextId = null,
                collisionResults = emptyMap(),
                selectedBoxContrast = null,
            )
        }
    }

    fun autoFixSelectedBox() {
        val current = _uiState.value
        val box = current.selectedBox ?: return
        val fixedRect = CollisionEngine.autoFixBoxToSafeZone(
            box = box,
            profile = current.activeProfile,
            showFeed45Guide = current.showFeed45Guide,
            showGrid34Guide = current.showGrid34Guide,
            showDeviceCrop = current.showDeviceCrop,
        )
        updatePlacementBoxRect(box.id, fixedRect)
    }

    fun openEditBoxTextDialog(boxId: String? = _uiState.value.selectedBoxId) {
        if (boxId == null) return
        if (_uiState.value.placementBoxes.none { it.id == boxId }) return
        _uiState.update { it.copy(editingBoxTextId = boxId) }
    }

    fun dismissEditBoxTextDialog() {
        _uiState.update { it.copy(editingBoxTextId = null) }
    }

    fun updatePlacementBoxText(boxId: String, newText: String?) {
        val cleaned = newText?.trim()?.takeIf { it.isNotEmpty() }
        _uiState.update { current ->
            val updated = current.placementBoxes.map { box ->
                if (box.id == boxId) box.copy(customText = cleaned) else box
            }
            current.copy(
                placementBoxes = updated,
                editingBoxTextId = null,
            )
        }
    }

    // ---- FrameSafe 4.0: Device Variants, RTL Mirror & Realistic UI Skin ----

    fun cycleDeviceVariant() {
        val next = _uiState.value.deviceVariant.next()
        _uiState.update { recomputeCollisions(it.copy(deviceVariant = next)) }
        viewModelScope.launch { preferencesRepository.saveDeviceVariant(next) }
    }

    fun toggleRtlLayout() {
        val next = !_uiState.value.isRtlLayout
        _uiState.update { recomputeCollisions(it.copy(isRtlLayout = next)) }
        viewModelScope.launch { preferencesRepository.saveIsRtlLayout(next) }
    }

    fun toggleRealisticUiSkin() {
        val next = !_uiState.value.useRealisticUiSkin
        _uiState.update { it.copy(useRealisticUiSkin = next) }
        viewModelScope.launch { preferencesRepository.saveUseRealisticUiSkin(next) }
    }

    // ---- Export Sheets & Actions ----

    fun openExportSheet(mode: ExportSheetMode) {
        if (_uiState.value.exportState is ExportUiState.Exporting) return
        _uiState.update { it.copy(activeExportSheet = mode) }
    }

    fun dismissExportSheet() {
        _uiState.update { it.copy(activeExportSheet = null) }
    }

    fun selectTemplateFormat(format: ExportFormat) {
        if (!format.isTemplate || format == ExportFormat.BUNDLE_ALL_ZIP) return
        _uiState.update { it.copy(selectedTemplateFormat = format) }
    }

    fun selectFrameFormat(format: ExportFormat) {
        if (format.isTemplate || format == ExportFormat.AUDIT_SHEET_2X2_PNG) return
        _uiState.update { it.copy(selectedFrameFormat = format) }
    }

    fun toggleExportBeforeAfterSplit() {
        _uiState.update { it.copy(exportBeforeAfterSplit = !it.exportBeforeAfterSplit) }
    }

    fun openAuditSheetDialog() {
        if (_uiState.value.exportState is ExportUiState.Exporting) return
        _uiState.update { it.copy(showAuditSheetDialog = true) }
    }

    fun dismissAuditSheetDialog() {
        _uiState.update { it.copy(showAuditSheetDialog = false) }
    }

    fun openBatchBundleDialog() {
        if (_uiState.value.exportState is ExportUiState.Exporting) return
        _uiState.update { it.copy(showBatchBundleDialog = true) }
    }

    fun dismissBatchBundleDialog() {
        _uiState.update { it.copy(showBatchBundleDialog = false) }
    }

    fun onExportRewardEarned(format: ExportFormat, beforeAfterSplit: Boolean) {
        val snapshot = _uiState.value
        val source = buildExportSource(snapshot, isTemplate = format.isTemplate)
        val config = buildExportOverlayConfig(snapshot, includeBoxes = !format.isTemplate)

        _uiState.update { it.copy(exportState = ExportUiState.Exporting) }
        viewModelScope.launch {
            runCatching {
                exportRepository.exportAsset(
                    source = source,
                    config = config,
                    format = format,
                    beforeAfterSplit = beforeAfterSplit && !format.isTemplate,
                )
            }.onSuccess { result ->
                _uiState.update { it.copy(exportState = ExportUiState.ReadyToAnnounce(result)) }
            }.onFailure { throwable ->
                handleExportFailure(throwable)
            }
        }
    }

    fun onAuditSheetRewardEarned() {
        val snapshot = _uiState.value
        val source = buildExportSource(snapshot, isTemplate = false)
        val config = buildExportOverlayConfig(snapshot, includeBoxes = true)
        val timestamps = snapshot.auditTimestampsMs

        _uiState.update { it.copy(exportState = ExportUiState.Exporting) }
        viewModelScope.launch {
            runCatching {
                auditSheetExporter.exportAuditSheet(source, config, timestamps)
            }.onSuccess { result ->
                _uiState.update { it.copy(exportState = ExportUiState.ReadyToAnnounce(result)) }
            }.onFailure { throwable ->
                handleExportFailure(throwable)
            }
        }
    }

    fun onBatchBundleRewardEarned(asZip: Boolean) {
        val snapshot = _uiState.value
        val config = buildExportOverlayConfig(snapshot, includeBoxes = false)

        _uiState.update { it.copy(exportState = ExportUiState.Exporting) }
        viewModelScope.launch {
            runCatching {
                if (asZip) {
                    zipBundleExporter.exportAllPlatformsZip(config)
                } else {
                    zipBundleExporter.exportAllPlatformsBatchGallery(config)
                }
            }.onSuccess { result ->
                _uiState.update { it.copy(exportState = ExportUiState.ReadyToAnnounce(result)) }
            }.onFailure { throwable ->
                handleExportFailure(throwable)
            }
        }
    }

    fun onPostSaveInterstitialFinished(result: ExportResult) {
        _uiState.update {
            if (it.exportState is ExportUiState.ReadyToAnnounce) {
                it.copy(exportState = ExportUiState.Success(result))
            } else {
                it
            }
        }
    }

    fun dismissExportSuccess() {
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun dismissSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    // ---- FrameSafe 3.0: Personalization ----

    fun setSafeAccentHex(hex: String) {
        if (hex.isBlank()) return
        _uiState.update { it.copy(safeAccentHex = hex) }
        viewModelScope.launch { preferencesRepository.saveSafeAccentHex(hex) }
    }

    fun setDangerOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.15f, 0.55f)
        _uiState.update { it.copy(dangerOpacity = clamped) }
        viewModelScope.launch { preferencesRepository.saveDangerOpacity(clamped) }
    }

    fun setBracketStyle(style: BracketStyle) {
        _uiState.update { it.copy(bracketStyle = style) }
        viewModelScope.launch { preferencesRepository.saveBracketStyle(style) }
    }

    fun setUnitDisplayMode(mode: UnitDisplayMode) {
        _uiState.update { it.copy(unitDisplayMode = mode) }
        viewModelScope.launch { preferencesRepository.saveUnitDisplayMode(mode) }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoSyncEnabled = enabled) }
        viewModelScope.launch { preferencesRepository.saveAutoSyncEnabled(enabled) }
    }

    // ---- FrameSafe 3.0: Live Frame Edge Editing & Per-Platform Overrides ----

    fun toggleFrameEditMode() {
        val current = _uiState.value
        if (current.activePlatform == PlatformMode.CUSTOM_PRESET) return
        _uiState.update { it.copy(isFrameEditMode = !it.isFrameEditMode, showDangerHeatmap = false) }
    }

    fun updateActivePlatformEdgeRect(newRect: NormalizedRect) {
        val activeMode = _uiState.value.activePlatform
        if (activeMode == PlatformMode.CUSTOM_PRESET) return
        val clamped = clampSafeRect(newRect)
        _uiState.update { current ->
            val updatedOverrides = current.platformOverrides.toMutableMap().apply {
                put(activeMode, clamped)
            }
            recomputeCollisions(current.copy(platformOverrides = updatedOverrides))
        }
        overridePersistJob?.cancel()
        overridePersistJob = viewModelScope.launch {
            delay(180L)
            remoteProfileSyncRepository.savePlatformOverride(activeMode, clamped)
        }
    }

    fun resetActivePlatformOverride() {
        val activeMode = _uiState.value.activePlatform
        if (activeMode == PlatformMode.CUSTOM_PRESET) return
        overridePersistJob?.cancel()
        _uiState.update { current ->
            val updatedOverrides = current.platformOverrides.toMutableMap().apply {
                remove(activeMode)
            }
            recomputeCollisions(
                current.copy(
                    platformOverrides = updatedOverrides,
                    snackbarMessageRes = R.string.override_reset_toast,
                    snackbarNonce = current.snackbarNonce + 1L,
                ),
            )
        }
        viewModelScope.launch { remoteProfileSyncRepository.clearPlatformOverride(activeMode) }
    }

    // ---- FrameSafe 3.0: Living Frame Registry & Auto-Sync ----

    fun checkRegistryUpdates(silentIfNoUpdateOrError: Boolean = false) {
        val currentState = _uiState.value
        if (currentState.isCheckingRegistry) return

        val baseline = currentState.registrySnapshot ?: RegistrySnapshot(
            registryVersion = currentState.registryVersion,
            updatedAt = currentState.registryUpdatedAt,
            remoteFeedUrl = DEFAULT_REGISTRY_FEED_URL,
            changelog = emptyList(),
            profilesByMode = PlatformMode.entries
                .filter { it != PlatformMode.CUSTOM_PRESET }
                .associateWith { SafeZoneProfiles.forMode(it) },
        )
        val feedUrl = baseline.remoteFeedUrl.ifBlank { DEFAULT_REGISTRY_FEED_URL }

        if (!silentIfNoUpdateOrError) {
            _uiState.update {
                it.copy(
                    isCheckingRegistry = true,
                    registrySyncMessage = null,
                    registrySyncError = false,
                )
            }
        } else {
            _uiState.update { it.copy(isCheckingRegistry = true) }
        }

        viewModelScope.launch {
            val result = remoteProfileSyncRepository.checkForUpdates(feedUrl, baseline)
            when (result.status) {
                SyncResult.Status.UP_TO_DATE -> {
                    _uiState.update {
                        it.copy(
                            isCheckingRegistry = false,
                            pendingRegistryUpdate = null,
                            pendingRegistryDiffs = emptyList(),
                            registrySyncError = false,
                            registrySyncMessage = if (silentIfNoUpdateOrError) {
                                it.registrySyncMessage
                            } else {
                                "Up to date (v${result.currentVersion})"
                            },
                        )
                    }
                }

                SyncResult.Status.UPDATE_AVAILABLE -> {
                    val changedCount = result.diffs.count { it.hasChanges }
                    _uiState.update {
                        it.copy(
                            isCheckingRegistry = false,
                            pendingRegistryUpdate = result.snapshot,
                            pendingRegistryDiffs = result.diffs,
                            registrySyncError = false,
                            registrySyncMessage = "Update v${result.remoteVersion} available ($changedCount profile(s) changed).",
                        )
                    }
                }

                SyncResult.Status.ERROR -> {
                    _uiState.update {
                        it.copy(
                            isCheckingRegistry = false,
                            registrySyncError = !silentIfNoUpdateOrError,
                            registrySyncMessage = if (silentIfNoUpdateOrError) {
                                it.registrySyncMessage
                            } else {
                                "Sync check failed: ${result.errorMessage ?: "offline"}"
                            },
                        )
                    }
                }
            }
        }
    }

    fun applyPendingRegistryUpdate() {
        val pending = _uiState.value.pendingRegistryUpdate ?: return
        viewModelScope.launch {
            remoteProfileSyncRepository.saveCachedRegistry(pending)
            _uiState.update { current ->
                recomputeCollisions(
                    current.copy(
                        registrySnapshot = pending,
                        registryVersion = pending.registryVersion,
                        registryUpdatedAt = pending.updatedAt,
                        pendingRegistryUpdate = null,
                        pendingRegistryDiffs = emptyList(),
                        registrySyncError = false,
                        registrySyncMessage = "Applied v${pending.registryVersion}. User overrides preserved.",
                        snackbarMessageRes = R.string.registry_updated_toast,
                        snackbarNonce = current.snackbarNonce + 1L,
                    ),
                )
            }
        }
    }

    // ---- FrameSafe 3.0: On-Device Screenshot Calibration ----

    fun applyCalibratedRect(result: CalibrationResult) {
        val targetMode = if (_uiState.value.activePlatform == PlatformMode.CUSTOM_PRESET) {
            PlatformMode.TIKTOK_ORGANIC
        } else {
            _uiState.value.activePlatform
        }
        val clamped = clampSafeRect(result.safeRect)
        _uiState.update { current ->
            val updatedOverrides = current.platformOverrides.toMutableMap().apply {
                put(targetMode, clamped)
            }
            recomputeCollisions(
                current.copy(
                    activePlatform = targetMode,
                    platformOverrides = updatedOverrides,
                    lastCalibrationResult = result,
                    isCalibrating = false,
                    snackbarMessageRes = R.string.calibration_applied_toast,
                    snackbarNonce = current.snackbarNonce + 1L,
                ),
            )
        }
        viewModelScope.launch {
            remoteProfileSyncRepository.savePlatformOverride(targetMode, clamped)
        }
    }

    fun calibrateFromScreenshotUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(isCalibrating = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val bitmaps = uris.take(2).mapNotNull { decodeSampledBitmap(it) }
                try {
                    when {
                        bitmaps.size >= 2 -> ScreenshotCalibrator.calibrateBitmaps(bitmaps[0], bitmaps[1])
                        bitmaps.size == 1 -> ScreenshotCalibrator.calibrateSingleBitmap(bitmaps[0])
                        else -> null
                    }
                } finally {
                    bitmaps.forEach { bmp ->
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                }
            }
            if (result != null) {
                applyCalibratedRect(result)
            } else {
                _uiState.update {
                    it.copy(
                        isCalibrating = false,
                        snackbarMessageRes = R.string.calibration_failed_toast,
                        snackbarNonce = it.snackbarNonce + 1L,
                    )
                }
            }
        }
    }

    private fun decodeSampledBitmap(uri: Uri): Bitmap? = runCatching {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sample = 1
        val maxDim = 720
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }.getOrNull()

    fun showSnackbar(@StringRes messageRes: Int) {
        _uiState.update {
            it.copy(
                snackbarMessageRes = messageRes,
                snackbarNonce = it.snackbarNonce + 1L,
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessageRes = null) }
    }

    // ---- Internal Helpers ----

    private fun recomputeCollisions(state: StudioUiState): StudioUiState {
        if (state.placementBoxes.isEmpty()) {
            return state.copy(collisionResults = emptyMap())
        }
        val profile = state.activeProfile
        val map = state.placementBoxes.associate { box ->
            box.id to CollisionEngine.evaluate(
                box = box,
                profile = profile,
                showFeed45Guide = state.showFeed45Guide,
                showGrid34Guide = state.showGrid34Guide,
                showDeviceCrop = state.showDeviceCrop,
            )
        }
        return state.copy(collisionResults = map)
    }

    private fun inspectActiveMedia(media: SelectedMedia) {
        specJob?.cancel()
        specJob = viewModelScope.launch {
            val spec = when (media) {
                SelectedMedia.Sample -> mediaSpecInspector.inspectSample()
                is SelectedMedia.Image -> mediaSpecInspector.inspectImage(media.uri)
                is SelectedMedia.Video -> mediaSpecInspector.inspectVideo(media.uri)
            }
            _uiState.update { it.copy(mediaSpec = spec) }
        }
    }

    private fun scheduleContrastAnalysis(debounceMs: Long) {
        contrastJob?.cancel()
        val snapshot = _uiState.value
        val box = snapshot.selectedBox
        if (box == null) {
            _uiState.update { it.copy(selectedBoxContrast = null) }
            return
        }
        contrastJob = viewModelScope.launch {
            delay(debounceMs)
            val source = buildExportSource(_uiState.value, isTemplate = false)
            val sampleBitmap = mediaSpecInspector.sampleSmallBitmapForContrast(source) ?: return@launch
            try {
                val result = ContrastAnalyzer.analyzeBitmapRegion(sampleBitmap, box.rect)
                _uiState.update { current ->
                    if (current.selectedBoxId == box.id) {
                        current.copy(selectedBoxContrast = result)
                    } else {
                        current
                    }
                }
            } finally {
                sampleBitmap.recycle()
            }
        }
    }

    private fun buildExportSource(snapshot: StudioUiState, isTemplate: Boolean): ExportSource =
        if (isTemplate) {
            ExportSource.TransparentOnly
        } else {
            when (val media = snapshot.selectedMedia) {
                SelectedMedia.Sample -> ExportSource.SampleDrawable
                is SelectedMedia.Image -> ExportSource.Photo(media.uri, snapshot.fillViewport)
                is SelectedMedia.Video -> ExportSource.VideoFrame(
                    uri = media.uri,
                    positionMs = snapshot.currentVideoPositionMs,
                    fillViewport = snapshot.fillViewport,
                )
            }
        }

    private fun buildExportOverlayConfig(snapshot: StudioUiState, includeBoxes: Boolean): ExportOverlayConfig {
        val custom = if (snapshot.activePlatform == PlatformMode.CUSTOM_PRESET) snapshot.activeCustomPreset else null
        return ExportOverlayConfig(
            profile = snapshot.activeProfile,
            showUiSimulation = snapshot.showUiSimulation,
            visualMode = snapshot.visualMode,
            showFeed45Guide = snapshot.showFeed45Guide,
            showGrid34Guide = snapshot.showGrid34Guide,
            showCenterAxis = snapshot.showCenterAxis,
            showRuleOfThirds = snapshot.showRuleOfThirds,
            showSplit5050 = snapshot.showSplit5050,
            showDeviceCrop = snapshot.showDeviceCrop,
            showDangerHeatmap = snapshot.showDangerHeatmap,
            placementBoxes = if (includeBoxes) snapshot.placementBoxes else emptyList(),
            customProfileSlug = custom?.fileSlug(),
            customProfileLabel = custom?.name,
        )
    }

    private fun handleExportFailure(throwable: Throwable) {
        val messageRes = if (throwable is FrameCaptureException) {
            R.string.error_frame_capture
        } else {
            R.string.error_export_failed
        }
        _uiState.update {
            it.copy(
                exportState = ExportUiState.Idle,
                snackbarMessageRes = messageRes,
                snackbarNonce = it.snackbarNonce + 1L,
            )
        }
    }

    companion object {
        const val DEFAULT_REGISTRY_FEED_URL =
            "https://raw.githubusercontent.com/cnpstar/framesafe/main/public/profiles/safe-zone-registry.json"
    }
}
