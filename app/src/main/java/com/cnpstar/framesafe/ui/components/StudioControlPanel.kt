package com.cnpstar.framesafe.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.ads.AdConsentState
import com.cnpstar.framesafe.data.CustomSafePreset
import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.ReadabilityRating
import com.cnpstar.framesafe.ui.theme.CenterAxisIce
import com.cnpstar.framesafe.ui.theme.CropAmber
import com.cnpstar.framesafe.ui.theme.DangerCoral
import com.cnpstar.framesafe.ui.theme.ObsidianBackground
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import com.cnpstar.framesafe.ui.theme.SafeZoneMintDim
import com.cnpstar.framesafe.ui.theme.StudioBorder
import com.cnpstar.framesafe.ui.theme.StudioOnPrimary
import com.cnpstar.framesafe.ui.theme.StudioSurface
import com.cnpstar.framesafe.ui.theme.StudioSurfaceContainer
import com.cnpstar.framesafe.ui.theme.StudioSurfaceElevated
import com.cnpstar.framesafe.viewmodel.ExportSheetMode
import com.cnpstar.framesafe.viewmodel.ExportUiState
import com.cnpstar.framesafe.viewmodel.SelectedMedia
import com.cnpstar.framesafe.viewmodel.StudioTab
import com.cnpstar.framesafe.viewmodel.StudioUiState
import java.util.Locale

@Composable
fun StudioControlPanel(
    uiState: StudioUiState,
    adState: AdConsentState,
    onSelectTab: (StudioTab) -> Unit,
    onDismissFirstRunTip: () -> Unit,
    onPlatformSelected: (PlatformMode) -> Unit,
    onSelectCustomPreset: (CustomSafePreset) -> Unit,
    onNewCustomPreset: () -> Unit,
    onEditCustomPreset: (CustomSafePreset) -> Unit,
    onToggleHeatmap: () -> Unit,
    onToggleUiSimulation: () -> Unit,
    onCycleVisualMode: () -> Unit,
    onToggleFeed45: () -> Unit,
    onToggleGrid34: () -> Unit,
    onToggleCenterAxis: () -> Unit,
    onToggleRuleOfThirds: () -> Unit,
    onToggleSplit5050: () -> Unit,
    onToggleDeviceCrop: () -> Unit,
    onToggleWipeSlider: () -> Unit,
    onToggleFillViewport: () -> Unit,
    onTogglePlacementBox: (PlacementBoxKind) -> Unit,
    onResetPlacementBoxes: () -> Unit,
    onCopyCoordinates: () -> Unit,
    onOpenExportSheet: (ExportSheetMode) -> Unit,
    onOpenAuditSheet: () -> Unit,
    onOpenBatchBundle: () -> Unit,
    onToggleFrameEditMode: () -> Unit = {},
    onResetPlatformOverride: () -> Unit = {},
    onRegistryPillClick: () -> Unit = {},
    onCycleDeviceVariant: () -> Unit = {},
    onToggleRtlLayout: () -> Unit = {},
    onToggleRealisticUiSkin: () -> Unit = {},
    onAutoFixSelectedBox: () -> Unit = {},
    onEditSelectedBoxText: () -> Unit = {},
    modifier: Modifier = Modifier,
    scrollControlsWithFixedBanner: Boolean = false,
) {
    val isExporting = uiState.exportState is ExportUiState.Exporting

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
        border = BorderStroke(1.dp, StudioBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
        ) {
            // Optional single-line dismissible first-run tip strip
            if (uiState.showFirstRunTip) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .background(SafeZoneMintDim.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.first_run_tip),
                        style = MaterialTheme.typography.labelSmall,
                        color = SafeZoneMint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissFirstRunTip,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_dismiss),
                            tint = SafeZoneMint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Clean 4-Tab Studio Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StudioTabButton(
                    label = stringResource(R.string.tab_platforms),
                    icon = Icons.Rounded.Smartphone,
                    selected = uiState.activeTab == StudioTab.PLATFORMS,
                    onClick = { onSelectTab(StudioTab.PLATFORMS) },
                    modifier = Modifier.weight(1f).testTag("tab_platforms"),
                )
                StudioTabButton(
                    label = stringResource(R.string.tab_guides),
                    icon = Icons.Rounded.Tune,
                    selected = uiState.activeTab == StudioTab.GUIDES,
                    onClick = { onSelectTab(StudioTab.GUIDES) },
                    modifier = Modifier.weight(1f).testTag("tab_guides"),
                )
                StudioTabButton(
                    label = stringResource(R.string.tab_placement),
                    icon = Icons.Rounded.OpenWith,
                    selected = uiState.activeTab == StudioTab.PLACEMENT,
                    onClick = { onSelectTab(StudioTab.PLACEMENT) },
                    modifier = Modifier.weight(1f).testTag("tab_placement"),
                )
                StudioTabButton(
                    label = stringResource(R.string.tab_export),
                    icon = Icons.Rounded.Layers,
                    selected = uiState.activeTab == StudioTab.EXPORT,
                    onClick = { onSelectTab(StudioTab.EXPORT) },
                    modifier = Modifier.weight(1f).testTag("tab_export"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = StudioBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            val bodyModifier = if (scrollControlsWithFixedBanner) {
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }

            Column(modifier = bodyModifier) {
                when (uiState.activeTab) {
                    StudioTab.PLATFORMS -> PlatformsTabContent(
                        uiState = uiState,
                        onPlatformSelected = onPlatformSelected,
                        onSelectCustomPreset = onSelectCustomPreset,
                        onNewCustomPreset = onNewCustomPreset,
                        onEditCustomPreset = onEditCustomPreset,
                        onToggleHeatmap = onToggleHeatmap,
                        onToggleFrameEditMode = onToggleFrameEditMode,
                        onResetPlatformOverride = onResetPlatformOverride,
                        onRegistryPillClick = onRegistryPillClick,
                    )

                    StudioTab.GUIDES -> GuidesTabContent(
                        uiState = uiState,
                        onToggleUiSimulation = onToggleUiSimulation,
                        onCycleVisualMode = onCycleVisualMode,
                        onCycleDeviceVariant = onCycleDeviceVariant,
                        onToggleRtlLayout = onToggleRtlLayout,
                        onToggleRealisticUiSkin = onToggleRealisticUiSkin,
                        onToggleFeed45 = onToggleFeed45,
                        onToggleGrid34 = onToggleGrid34,
                        onToggleCenterAxis = onToggleCenterAxis,
                        onToggleRuleOfThirds = onToggleRuleOfThirds,
                        onToggleSplit5050 = onToggleSplit5050,
                        onToggleDeviceCrop = onToggleDeviceCrop,
                        onToggleWipeSlider = onToggleWipeSlider,
                        onToggleFillViewport = onToggleFillViewport,
                    )

                    StudioTab.PLACEMENT -> PlacementTabContent(
                        uiState = uiState,
                        onTogglePlacementBox = onTogglePlacementBox,
                        onResetPlacementBoxes = onResetPlacementBoxes,
                        onCopyCoordinates = onCopyCoordinates,
                        onAutoFixSelectedBox = onAutoFixSelectedBox,
                        onEditSelectedBoxText = onEditSelectedBoxText,
                    )

                    StudioTab.EXPORT -> ExportTabContent(
                        uiState = uiState,
                        isExporting = isExporting,
                        onOpenExportSheet = onOpenExportSheet,
                        onOpenAuditSheet = onOpenAuditSheet,
                        onOpenBatchBundle = onOpenBatchBundle,
                    )
                }
            }

            // Policy-compliant 12dp spacing + Anchored Adaptive Banner strictly fixed at bottom
            if (adState.canRequestAds) {
                Spacer(modifier = Modifier.height(12.dp))
                AdaptiveBannerSlot(
                    canRequestAds = adState.canRequestAds,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun StudioTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) SafeZoneMint.copy(alpha = 0.16f) else Color.Transparent
    val fg = if (selected) SafeZoneMint else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (selected) BorderStroke(1.dp, SafeZoneMint.copy(alpha = 0.55f)) else null

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(10.dp),
        border = border,
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlatformsTabContent(
    uiState: StudioUiState,
    onPlatformSelected: (PlatformMode) -> Unit,
    onSelectCustomPreset: (CustomSafePreset) -> Unit,
    onNewCustomPreset: () -> Unit,
    onEditCustomPreset: (CustomSafePreset) -> Unit,
    onToggleHeatmap: () -> Unit,
    onToggleFrameEditMode: () -> Unit,
    onResetPlatformOverride: () -> Unit,
    onRegistryPillClick: () -> Unit,
) {
    val mainModes = listOf(
        PlatformMode.TIKTOK_ORGANIC,
        PlatformMode.TIKTOK_AD,
        PlatformMode.INSTAGRAM_REELS,
        PlatformMode.YOUTUBE_SHORTS,
        PlatformMode.COMMON_ALL,
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(mainModes, key = { it.name }) { mode ->
            PlatformSelectorPill(
                label = stringResource(mode.shortLabelRes),
                selected = uiState.activePlatform == mode && !uiState.showDangerHeatmap,
                isLocked = mode.requiresRewardedUnlock && !uiState.isProUnlockedInSession,
                showLockIcon = mode.requiresRewardedUnlock,
                onClick = { onPlatformSelected(mode) },
                testTag = "platform_chip_${mode.fileSlug}",
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (uiState.activePlatform != PlatformMode.CUSTOM_PRESET) {
            GuideToggleChip(
                label = stringResource(R.string.action_edit_frame),
                icon = Icons.Rounded.Tune,
                selected = uiState.isFrameEditMode,
                accentColor = SafeZoneMint,
                onClick = onToggleFrameEditMode,
                testTag = "toggle_edit_frame",
            )
        }

        if (uiState.activePlatformHasOverride) {
            GuideToggleChip(
                label = stringResource(R.string.action_reset_override),
                icon = Icons.Rounded.Refresh,
                selected = false,
                accentColor = CropAmber,
                onClick = onResetPlatformOverride,
                testTag = "reset_platform_override_button",
            )
        }

        GuideToggleChip(
            label = stringResource(R.string.toggle_heatmap),
            icon = Icons.Rounded.Whatshot,
            selected = uiState.showDangerHeatmap,
            accentColor = DangerCoral,
            showProBadge = !uiState.isProUnlockedInSession,
            onClick = onToggleHeatmap,
            testTag = "toggle_heatmap",
        )

        uiState.customPresets.forEach { preset ->
            val selected = uiState.activePlatform == PlatformMode.CUSTOM_PRESET &&
                uiState.activeCustomPresetId == preset.id
            GuideToggleChip(
                label = preset.name,
                icon = Icons.Rounded.Bookmark,
                selected = selected,
                accentColor = SafeZoneMint,
                showProBadge = !uiState.isProUnlockedInSession,
                onClick = {
                    if (selected) onEditCustomPreset(preset) else onSelectCustomPreset(preset)
                },
                testTag = "custom_preset_${preset.id}",
            )
        }

        GuideToggleChip(
            label = stringResource(R.string.action_new_preset),
            icon = Icons.Rounded.Add,
            selected = false,
            accentColor = SafeZoneMint,
            showProBadge = !uiState.isProUnlockedInSession,
            onClick = onNewCustomPreset,
            testTag = "add_custom_preset_button",
        )
    }

    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(if (uiState.showDangerHeatmap) DangerCoral else SafeZoneMint, RoundedCornerShape(3.dp)),
        )
        Text(
            text = stringResource(
                when {
                    uiState.showDangerHeatmap -> R.string.tip_heatmap
                    uiState.isFrameEditMode -> R.string.tip_edit_frame
                    else -> uiState.activePlatform.tipRes
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(
            color = if (uiState.pendingRegistryUpdate != null) CropAmber.copy(alpha = 0.16f) else StudioSurfaceContainer,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (uiState.pendingRegistryUpdate != null) CropAmber.copy(alpha = 0.7f) else StudioBorder,
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRegistryPillClick)
                .testTag("registry_version_pill"),
        ) {
            Text(
                text = "v${uiState.registryVersion}",
                style = MaterialTheme.typography.labelSmall,
                color = if (uiState.pendingRegistryUpdate != null) CropAmber else SafeZoneMint,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun GuidesTabContent(
    uiState: StudioUiState,
    onToggleUiSimulation: () -> Unit,
    onCycleVisualMode: () -> Unit,
    onCycleDeviceVariant: () -> Unit,
    onToggleRtlLayout: () -> Unit,
    onToggleRealisticUiSkin: () -> Unit,
    onToggleFeed45: () -> Unit,
    onToggleGrid34: () -> Unit,
    onToggleCenterAxis: () -> Unit,
    onToggleRuleOfThirds: () -> Unit,
    onToggleSplit5050: () -> Unit,
    onToggleDeviceCrop: () -> Unit,
    onToggleWipeSlider: () -> Unit,
    onToggleFillViewport: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GuideToggleChip(
                label = stringResource(R.string.toggle_ui_chrome),
                icon = Icons.Rounded.Smartphone,
                selected = uiState.showUiSimulation,
                accentColor = SafeZoneMint,
                onClick = onToggleUiSimulation,
                testTag = "toggle_ui_chrome",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_realistic_ui_skin),
                icon = Icons.Rounded.AutoAwesome,
                selected = uiState.useRealisticUiSkin,
                accentColor = SafeZoneMint,
                onClick = onToggleRealisticUiSkin,
                testTag = "toggle_realistic_ui_skin",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_rtl_layout),
                icon = Icons.Rounded.SwapHoriz,
                selected = uiState.isRtlLayout,
                accentColor = CenterAxisIce,
                onClick = onToggleRtlLayout,
                testTag = "toggle_rtl_layout",
            )
            GuideToggleChip(
                label = stringResource(uiState.deviceVariant.labelRes),
                icon = Icons.Rounded.PhoneAndroid,
                selected = uiState.deviceVariant != DeviceVariant.STANDARD_9_16,
                accentColor = CropAmber,
                onClick = onCycleDeviceVariant,
                testTag = "toggle_device_variant",
            )
            GuideToggleChip(
                label = stringResource(uiState.visualMode.labelRes),
                icon = Icons.Rounded.Contrast,
                selected = uiState.visualMode != OverlayVisualMode.STANDARD,
                accentColor = SafeZoneMint,
                onClick = onCycleVisualMode,
                testTag = "toggle_visual_mode",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_feed_4_5),
                icon = Icons.Rounded.CropPortrait,
                selected = uiState.showFeed45Guide,
                accentColor = CropAmber,
                onClick = onToggleFeed45,
                testTag = "toggle_feed_4_5",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_grid_3_4),
                icon = Icons.Rounded.GridOn,
                selected = uiState.showGrid34Guide,
                accentColor = CropAmber,
                onClick = onToggleGrid34,
                testTag = "toggle_grid_3_4",
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GuideToggleChip(
                label = stringResource(R.string.toggle_center_axis),
                icon = Icons.Rounded.VerticalAlignCenter,
                selected = uiState.showCenterAxis,
                accentColor = CenterAxisIce,
                onClick = onToggleCenterAxis,
                testTag = "toggle_center_axis",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_thirds_3x3),
                icon = Icons.Rounded.Grid3x3,
                selected = uiState.showRuleOfThirds,
                accentColor = CenterAxisIce,
                onClick = onToggleRuleOfThirds,
                testTag = "toggle_thirds_3x3",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_split_5050),
                icon = Icons.Rounded.ViewAgenda,
                selected = uiState.showSplit5050,
                accentColor = CenterAxisIce,
                onClick = onToggleSplit5050,
                testTag = "toggle_split_5050",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_device_crop),
                icon = Icons.Rounded.PhoneAndroid,
                selected = uiState.showDeviceCrop,
                accentColor = DangerCoral,
                onClick = onToggleDeviceCrop,
                testTag = "toggle_device_crop",
            )
            GuideToggleChip(
                label = stringResource(R.string.toggle_wipe_ab),
                icon = Icons.Rounded.VerticalSplit,
                selected = uiState.showWipeSlider,
                accentColor = SafeZoneMint,
                showProBadge = !uiState.isProUnlockedInSession,
                onClick = onToggleWipeSlider,
                testTag = "toggle_wipe_ab",
            )
            if (uiState.selectedMedia !is SelectedMedia.Sample) {
                GuideToggleChip(
                    label = stringResource(
                        if (uiState.fillViewport) R.string.toggle_fit_fill else R.string.toggle_fit_contain,
                    ),
                    icon = Icons.Rounded.AspectRatio,
                    selected = !uiState.fillViewport,
                    accentColor = SafeZoneMint,
                    onClick = onToggleFillViewport,
                    testTag = "toggle_fit_mode",
                )
            }
        }
    }
}

@Composable
private fun PlacementTabContent(
    uiState: StudioUiState,
    onTogglePlacementBox: (PlacementBoxKind) -> Unit,
    onResetPlacementBoxes: () -> Unit,
    onCopyCoordinates: () -> Unit,
    onAutoFixSelectedBox: () -> Unit,
    onEditSelectedBoxText: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GuideToggleChip(
                label = stringResource(R.string.box_hook_chip),
                icon = Icons.Rounded.Add,
                selected = uiState.placementBoxes.any { it.kind == PlacementBoxKind.HOOK_TITLE },
                accentColor = SafeZoneMint,
                onClick = { onTogglePlacementBox(PlacementBoxKind.HOOK_TITLE) },
                testTag = "toggle_box_hook",
            )
            GuideToggleChip(
                label = stringResource(R.string.box_caption_chip),
                icon = Icons.Rounded.Add,
                selected = uiState.placementBoxes.any { it.kind == PlacementBoxKind.CAPTION_BLOCK },
                accentColor = SafeZoneMint,
                onClick = { onTogglePlacementBox(PlacementBoxKind.CAPTION_BLOCK) },
                testTag = "toggle_box_caption",
            )
            GuideToggleChip(
                label = stringResource(R.string.box_logo_chip),
                icon = Icons.Rounded.Add,
                selected = uiState.placementBoxes.any { it.kind == PlacementBoxKind.BRAND_LOGO },
                accentColor = SafeZoneMint,
                onClick = { onTogglePlacementBox(PlacementBoxKind.BRAND_LOGO) },
                testTag = "toggle_box_logo",
            )
            if (uiState.placementBoxes.isNotEmpty()) {
                IconButton(
                    onClick = onResetPlacementBoxes,
                    modifier = Modifier.size(36.dp).testTag("reset_placement_boxes"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_reset_boxes),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        val selected = uiState.selectedBox
        if (selected == null) {
            Text(
                text = stringResource(R.string.placement_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            val metrics = CollisionEngine.computePixelMetrics(selected, uiState.activeProfile)
            val collision = uiState.collisionResults[selected.id]
            val isSafe = collision?.isSafe ?: true

            Surface(
                color = StudioSurfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isSafe) SafeZoneMint.copy(alpha = 0.5f) else DangerCoral.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.hud_xywh_format,
                                metrics.xPx,
                                metrics.yPx,
                                metrics.wPx,
                                metrics.hPx,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSafe) SafeZoneMint else DangerCoral,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.hud_margins_format,
                                metrics.marginTopPx,
                                metrics.marginBottomPx,
                                metrics.marginLeftPx,
                                metrics.marginRightPx,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onCopyCoordinates,
                        modifier = Modifier.size(36.dp).testTag("copy_coords_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_coords),
                            tint = SafeZoneMint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Quick box actions: 1-tap Auto-Fix Safe (when colliding) + Edit Text
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!isSafe) {
                    GuideToggleChip(
                        label = stringResource(R.string.action_auto_fix_safe),
                        icon = Icons.Rounded.AutoFixHigh,
                        selected = true,
                        accentColor = SafeZoneMint,
                        onClick = onAutoFixSelectedBox,
                        testTag = "auto_fix_safe_button",
                    )
                }
                GuideToggleChip(
                    label = stringResource(R.string.action_edit_box_text),
                    icon = Icons.Rounded.Edit,
                    selected = !selected.customText.isNullOrBlank(),
                    accentColor = CenterAxisIce,
                    onClick = onEditSelectedBoxText,
                    testTag = "edit_box_text_button",
                )
            }

            // Live WCAG Contrast / Readability strip
            uiState.selectedBoxContrast?.let { contrast ->
                val whiteStr = String.format(Locale.US, "%.1f", contrast.whiteContrast)
                val blackStr = String.format(Locale.US, "%.1f", contrast.blackContrast)
                val (msgRes, accent) = when (contrast.rating) {
                    ReadabilityRating.EXCELLENT ->
                        (if (contrast.recommendedTextIsWhite) R.string.wcag_excellent_white else R.string.wcag_excellent_black) to SafeZoneMint
                    ReadabilityRating.GOOD_WITH_SHADOW ->
                        R.string.wcag_shadow_tip to CropAmber
                    ReadabilityRating.POOR ->
                        R.string.wcag_poor_warning to DangerCoral
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.wcag_ratios_badge, whiteStr, blackStr),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(msgRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportTabContent(
    uiState: StudioUiState,
    isExporting: Boolean,
    onOpenExportSheet: (ExportSheetMode) -> Unit,
    onOpenAuditSheet: () -> Unit,
    onOpenBatchBundle: () -> Unit,
) {
    val exportTemplateCd = stringResource(R.string.cd_export_template)
    val exportFrameCd = stringResource(R.string.cd_export_frame)
    val audit = uiState.prePublishAudit

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 5-Item Pre-Publish Mini Audit bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AuditCheckBadge(stringResource(R.string.audit_item_916), audit.aspect916Ok)
            AuditCheckBadge(stringResource(R.string.audit_item_collision), audit.noCollisionsOk)
            AuditCheckBadge(stringResource(R.string.audit_item_hook3s), audit.hook3sChecked)
            AuditCheckBadge(stringResource(R.string.audit_item_cover), audit.coverCenteredOk)
            AuditCheckBadge(stringResource(R.string.audit_item_contrast), audit.contrastReadableOk)
        }

        // 2x2 Clean Export Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExportActionCard(
                title = stringResource(R.string.export_template_button_title),
                subtitle = stringResource(R.string.export_template_button_subtitle),
                icon = Icons.Rounded.Layers,
                isPrimary = true,
                isLoading = isExporting,
                onClick = { onOpenExportSheet(ExportSheetMode.TEMPLATE) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = exportTemplateCd }
                    .testTag("export_transparent_png_button"),
            )
            ExportActionCard(
                title = stringResource(R.string.export_marked_frame_title),
                subtitle = stringResource(R.string.export_frame_button_subtitle),
                icon = Icons.Rounded.Image,
                isPrimary = false,
                isLoading = isExporting,
                onClick = { onOpenExportSheet(ExportSheetMode.MARKED_FRAME) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = exportFrameCd }
                    .testTag("export_marked_frame_button"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExportActionCard(
                title = stringResource(R.string.export_audit_sheet_title),
                subtitle = stringResource(R.string.export_audit_sheet_subtitle),
                icon = Icons.Rounded.GridView,
                isPrimary = false,
                isLoading = isExporting,
                onClick = onOpenAuditSheet,
                modifier = Modifier.weight(1f).testTag("export_audit_sheet_button"),
            )
            ExportActionCard(
                title = stringResource(R.string.export_batch_zip_title),
                subtitle = stringResource(R.string.export_batch_zip_subtitle),
                icon = Icons.Rounded.FolderZip,
                isPrimary = false,
                isLoading = isExporting,
                onClick = onOpenBatchBundle,
                modifier = Modifier.weight(1f).testTag("export_batch_zip_button"),
            )
        }
    }
}

@Composable
private fun AuditCheckBadge(label: String, passed: Boolean) {
    val color = if (passed) SafeZoneMint else CropAmber
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlatformSelectorPill(
    label: String,
    selected: Boolean,
    isLocked: Boolean,
    showLockIcon: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor = if (selected) SafeZoneMint else StudioSurfaceElevated
    val contentColor = if (selected) StudioOnPrimary else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) SafeZoneMint else StudioBorder

    Surface(
        color = bgColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showLockIcon) {
                Icon(
                    imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .background(
                            color = if (selected) ObsidianBackground.copy(alpha = 0.25f) else SafeZoneMintDim,
                            shape = RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.badge_ad_unlock),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) StudioOnPrimary else SafeZoneMint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideToggleChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    showProBadge: Boolean = false,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showProBadge) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = StudioSurfaceContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = accentColor.copy(alpha = 0.18f),
            selectedLabelColor = accentColor,
            selectedLeadingIconColor = accentColor,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = StudioBorder,
            selectedBorderColor = accentColor.copy(alpha = 0.65f),
        ),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(testTag),
    )
}

@Composable
private fun ExportActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPrimary: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (isPrimary) SafeZoneMint else StudioSurfaceElevated
    val fgColor = if (isPrimary) StudioOnPrimary else MaterialTheme.colorScheme.onSurface
    val subColor = if (isPrimary) StudioOnPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (isPrimary) null else BorderStroke(1.dp, StudioBorder)

    Surface(
        color = bgColor,
        contentColor = fgColor,
        shape = RoundedCornerShape(12.dp),
        border = border,
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !isLoading, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = fgColor, modifier = Modifier.size(18.dp))
            } else {
                Icon(imageVector = icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        tint = subColor,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
