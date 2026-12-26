package com.cnpstar.framesafe.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.data.CustomSafePreset
import com.cnpstar.framesafe.export.ExportDestination
import com.cnpstar.framesafe.export.ExportFormat
import com.cnpstar.framesafe.export.ExportResult
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.ui.theme.DangerCoral
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import com.cnpstar.framesafe.ui.theme.StudioBorder
import com.cnpstar.framesafe.ui.theme.StudioOnPrimary
import com.cnpstar.framesafe.ui.theme.StudioSurface
import com.cnpstar.framesafe.ui.theme.StudioSurfaceContainer
import com.cnpstar.framesafe.ui.theme.StudioSurfaceElevated
import com.cnpstar.framesafe.viewmodel.ExportSheetMode
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EditBoxTextDialog(
    box: PlacementTestBox,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(box.id, box.customText) { mutableStateOf(box.customText.orEmpty()) }
    val placeholderRes = when (box.kind) {
        PlacementBoxKind.HOOK_TITLE -> R.string.box_hook_sample
        PlacementBoxKind.CAPTION_BLOCK -> R.string.box_caption_sample
        PlacementBoxKind.BRAND_LOGO -> R.string.box_logo_sample
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = stringResource(R.string.dialog_edit_box_text_title),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(120) },
                minLines = 2,
                maxLines = 3,
                label = { Text(text = stringResource(R.string.dialog_edit_box_text_hint)) },
                placeholder = { Text(text = stringResource(placeholderRes)) },
                modifier = Modifier.fillMaxWidth().testTag("edit_box_text_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim().takeIf { it.isNotEmpty() }) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafeZoneMint,
                    contentColor = StudioOnPrimary,
                ),
                modifier = Modifier.testTag("edit_box_text_save_button"),
            ) {
                Text(text = stringResource(R.string.action_save), maxLines = 1)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (text.isNotEmpty()) {
                    TextButton(onClick = { onSave(null) }) {
                        Text(text = stringResource(R.string.action_reset_override), maxLines = 1)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_cancel), maxLines = 1)
                }
            }
        },
    )
}

@Composable
fun SessionProUnlockDialog(
    onConfirmWatchAd: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = SafeZoneMint,
                modifier = Modifier.size(30.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.pro_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.pro_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmWatchAd,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafeZoneMint,
                    contentColor = StudioOnPrimary,
                ),
                modifier = Modifier.testTag("reward_dialog_watch_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_watch_ad),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reward_dialog_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

@Composable
fun CustomPresetEditorDialog(
    initialPreset: CustomSafePreset,
    isExisting: Boolean,
    onSave: (CustomSafePreset) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialPreset.id) { mutableStateOf(initialPreset.name) }
    var topPct by remember(initialPreset.id) { mutableFloatStateOf(initialPreset.topPct) }
    var bottomPct by remember(initialPreset.id) { mutableFloatStateOf(initialPreset.bottomPct) }
    var leftPct by remember(initialPreset.id) { mutableFloatStateOf(initialPreset.leftPct) }
    var rightPct by remember(initialPreset.id) { mutableFloatStateOf(initialPreset.rightPct) }
    var showSplit by remember(initialPreset.id) { mutableStateOf(initialPreset.showSplit5050) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (isExisting) R.string.preset_dialog_edit_title else R.string.preset_dialog_new_title,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isExisting) {
                    IconButton(onClick = { onDelete(initialPreset.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = DangerCoral,
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(28) },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.preset_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PresetSliderRow(stringResource(R.string.preset_margin_top), topPct, 0f..0.38f) { topPct = it }
                PresetSliderRow(stringResource(R.string.preset_margin_bottom), bottomPct, 0f..0.48f) { bottomPct = it }
                PresetSliderRow(stringResource(R.string.preset_margin_left), leftPct, 0f..0.35f) { leftPct = it }
                PresetSliderRow(stringResource(R.string.preset_margin_right), rightPct, 0f..0.42f) { rightPct = it }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.toggle_split_5050),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = showSplit,
                        onCheckedChange = { showSplit = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = StudioOnPrimary, checkedTrackColor = SafeZoneMint),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        initialPreset.copy(
                            name = name.trim(),
                            topPct = topPct,
                            bottomPct = bottomPct,
                            leftPct = leftPct,
                            rightPct = rightPct,
                            showSplit5050 = showSplit,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SafeZoneMint, contentColor = StudioOnPrimary),
            ) {
                Text(text = stringResource(R.string.action_save), maxLines = 1)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel), maxLines = 1)
            }
        },
    )
}

@Composable
private fun PresetSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = "${(value * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = SafeZoneMint,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = SafeZoneMint, activeTrackColor = SafeZoneMint),
            modifier = Modifier.height(28.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditSheetExportSheet(
    isVideo: Boolean,
    timestampsMs: List<Long>,
    currentVideoPositionMs: Long,
    onSetTimestampSlot: (Int) -> Unit,
    onConfirmWatchAdAndExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.audit_sheet_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    if (isVideo) R.string.audit_sheet_video_desc else R.string.audit_sheet_image_desc,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isVideo) {
                val labels = listOf(
                    R.string.audit_slot_cover,
                    R.string.audit_slot_hook15,
                    R.string.audit_slot_main30,
                    R.string.audit_slot_endcta,
                )
                labels.forEachIndexed { idx, labelRes ->
                    val ts = timestampsMs.getOrElse(idx) { 0L }
                    Surface(
                        color = StudioSurfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stringResource(labelRes)}  •  ${formatSec(ts)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SafeZoneMint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onSetTimestampSlot(idx) }) {
                                Text(
                                    text = stringResource(R.string.action_use_time, formatSec(currentVideoPositionMs)),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(text = stringResource(R.string.action_cancel), maxLines = 1)
                }
                Button(
                    onClick = onConfirmWatchAdAndExport,
                    colors = ButtonDefaults.buttonColors(containerColor = SafeZoneMint, contentColor = StudioOnPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_watch_ad_export),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchBundleExportSheet(
    onConfirmWatchAdAndExport: (asZip: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var asZip by remember { mutableStateOf(true) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.batch_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.batch_dialog_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            BundleChoiceRow(
                title = stringResource(R.string.batch_zip_title),
                subtitle = stringResource(R.string.batch_zip_desc),
                selected = asZip,
                onClick = { asZip = true },
            )
            BundleChoiceRow(
                title = stringResource(R.string.batch_gallery_title),
                subtitle = stringResource(R.string.batch_gallery_desc),
                selected = !asZip,
                onClick = { asZip = false },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(text = stringResource(R.string.action_cancel), maxLines = 1)
                }
                Button(
                    onClick = { onConfirmWatchAdAndExport(asZip) },
                    colors = ButtonDefaults.buttonColors(containerColor = SafeZoneMint, contentColor = StudioOnPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_watch_ad_export),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun BundleChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) SafeZoneMint.copy(alpha = 0.12f) else StudioSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) SafeZoneMint else StudioBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) SafeZoneMint else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = SafeZoneMint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportOptionsBottomSheet(
    mode: ExportSheetMode,
    platformMode: PlatformMode,
    platformSlugOverride: String?,
    selectedFormat: ExportFormat,
    beforeAfterSplit: Boolean,
    onSelectFormat: (ExportFormat) -> Unit,
    onToggleBeforeAfterSplit: () -> Unit,
    onConfirmWatchAdAndExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableFormats = if (mode == ExportSheetMode.TEMPLATE) {
        listOf(ExportFormat.TEMPLATE_PNG, ExportFormat.TEMPLATE_WEBP, ExportFormat.TEMPLATE_SVG)
    } else {
        listOf(ExportFormat.FRAME_PNG, ExportFormat.FRAME_JPEG)
    }
    val slug = platformSlugOverride ?: platformMode.fileSlug
    val previewName = "framesafe_${slug}_1080x1920_*.${selectedFormat.extension}"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(
                    if (mode == ExportSheetMode.TEMPLATE) {
                        R.string.export_sheet_template_title
                    } else {
                        R.string.export_sheet_frame_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = stringResource(
                    if (mode == ExportSheetMode.TEMPLATE) {
                        R.string.export_sheet_template_desc
                    } else {
                        R.string.export_sheet_frame_desc
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                availableFormats.forEach { format ->
                    FormatOptionRow(
                        format = format,
                        selected = format == selectedFormat,
                        onClick = { onSelectFormat(format) },
                    )
                }
            }

            if (mode == ExportSheetMode.MARKED_FRAME) {
                Surface(
                    color = StudioSurfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleBeforeAfterSplit)
                        .testTag("export_split_toggle_row"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(imageVector = Icons.Rounded.Compare, contentDescription = null, tint = SafeZoneMint, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.export_split_title),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.export_split_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = beforeAfterSplit,
                            onCheckedChange = { onToggleBeforeAfterSplit() },
                            colors = SwitchDefaults.colors(checkedThumbColor = StudioOnPrimary, checkedTrackColor = SafeZoneMint),
                        )
                    }
                }
            }

            Surface(
                color = StudioSurfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = previewName,
                    style = MaterialTheme.typography.labelMedium,
                    color = SafeZoneMint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("export_sheet_cancel_button"),
                ) {
                    Text(text = stringResource(R.string.action_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = onConfirmWatchAdAndExport,
                    colors = ButtonDefaults.buttonColors(containerColor = SafeZoneMint, contentColor = StudioOnPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_sheet_watch_ad_button"),
                ) {
                    Icon(imageVector = Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.action_watch_ad_export), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun FormatOptionRow(
    format: ExportFormat,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val (titleRes, subtitleRes) = when (format) {
        ExportFormat.TEMPLATE_PNG -> R.string.format_png_title to R.string.format_png_template_desc
        ExportFormat.TEMPLATE_WEBP -> R.string.format_webp_title to R.string.format_webp_template_desc
        ExportFormat.TEMPLATE_SVG -> R.string.format_svg_title to R.string.format_svg_template_desc
        ExportFormat.FRAME_PNG -> R.string.format_png_title to R.string.format_png_frame_desc
        ExportFormat.FRAME_JPEG -> R.string.format_jpeg_title to R.string.format_jpeg_frame_desc
        else -> R.string.format_png_title to R.string.format_png_template_desc
    }
    val borderColor = if (selected) SafeZoneMint else StudioBorder
    val bgColor = if (selected) SafeZoneMint.copy(alpha = 0.12f) else StudioSurfaceElevated

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("format_option_${format.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) SafeZoneMint else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = SafeZoneMint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun ExportSuccessDialog(
    result: ExportResult,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val titleRes = when (result.destination) {
        ExportDestination.PICTURES_FRAMESAFE -> R.string.export_success_title
        ExportDestination.DOWNLOADS_FRAMESAFE -> R.string.export_success_downloads_title
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        icon = {
            Icon(imageVector = Icons.Rounded.CheckCircle, contentDescription = null, tint = SafeZoneMint, modifier = Modifier.size(32.dp))
        },
        title = {
            Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Surface(
                color = StudioSurfaceContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = result.fileName,
                    style = MaterialTheme.typography.labelMedium,
                    color = SafeZoneMint,
                    modifier = Modifier.padding(12.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = SafeZoneMint, contentColor = StudioOnPrimary),
                modifier = Modifier.testTag("export_success_share_button"),
            ) {
                Icon(imageVector = Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_share), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("export_success_dismiss_button"),
            ) {
                Text(text = stringResource(R.string.action_dismiss), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsBottomSheet(
    isPrivacyOptionsRequired: Boolean,
    onOpenPrivacyOptions: () -> Unit,
    onDismiss: () -> Unit,
    safeAccentHex: String = "#00E5B0",
    dangerOpacity: Float = 0.26f,
    bracketStyle: com.cnpstar.framesafe.model.BracketStyle = com.cnpstar.framesafe.model.BracketStyle.VIEWFINDER,
    unitDisplayMode: com.cnpstar.framesafe.model.UnitDisplayMode = com.cnpstar.framesafe.model.UnitDisplayMode.PX,
    autoSyncEnabled: Boolean = true,
    registryVersion: String = "2026.12.2",
    registryUpdatedAt: String = "",
    isCheckingRegistry: Boolean = false,
    registrySyncMessage: String? = null,
    registrySyncError: Boolean = false,
    pendingRegistryVersion: String? = null,
    pendingRegistryDiffs: List<com.cnpstar.framesafe.data.ProfileEdgeDiff> = emptyList(),
    calibrationSummary: String? = null,
    calibrationConfidence: Int? = null,
    isCalibrating: Boolean = false,
    onSelectSafeAccentHex: (String) -> Unit = {},
    onChangeDangerOpacity: (Float) -> Unit = {},
    onSelectBracketStyle: (com.cnpstar.framesafe.model.BracketStyle) -> Unit = {},
    onSelectUnitDisplayMode: (com.cnpstar.framesafe.model.UnitDisplayMode) -> Unit = {},
    onToggleAutoSync: (Boolean) -> Unit = {},
    onCheckRegistryUpdates: () -> Unit = {},
    onApplyRegistryUpdate: () -> Unit = {},
    onLaunchScreenshotCalibration: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accentSwatches = remember {
        listOf(
            "#00E5B0" to androidx.compose.ui.graphics.Color(0xFF00E5B0),
            "#38BDF8" to androidx.compose.ui.graphics.Color(0xFF38BDF8),
            "#A3E635" to androidx.compose.ui.graphics.Color(0xFFA3E635),
            "#FFB703" to androidx.compose.ui.graphics.Color(0xFFFFB703),
            "#F8FAFC" to androidx.compose.ui.graphics.Color(0xFFF8FAFC),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // ---- Personalization Section ----
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_personalization_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = SafeZoneMint,
                    )

                    Text(
                        text = stringResource(R.string.settings_accent_color_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        accentSwatches.forEach { (hex, color) ->
                            val selected = safeAccentHex.equals(hex, ignoreCase = true)
                            Surface(
                                color = color,
                                shape = androidx.compose.foundation.shape.CircleShape,
                                border = BorderStroke(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) androidx.compose.ui.graphics.Color.White else StudioBorder,
                                ),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .clickable { onSelectSafeAccentHex(hex) }
                                    .testTag("accent_swatch_${hex.removePrefix("#").lowercase(Locale.US)}"),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = hex,
                                        tint = StudioOnPrimary,
                                        modifier = Modifier.padding(6.dp),
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_danger_opacity_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${(dangerOpacity * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = SafeZoneMint,
                            )
                        }
                        Slider(
                            value = dangerOpacity.coerceIn(0.15f, 0.55f),
                            onValueChange = onChangeDangerOpacity,
                            valueRange = 0.15f..0.55f,
                            colors = SliderDefaults.colors(
                                thumbColor = SafeZoneMint,
                                activeTrackColor = SafeZoneMint,
                            ),
                            modifier = Modifier.height(28.dp).testTag("danger_opacity_slider"),
                        )
                    }

                    Text(
                        text = stringResource(R.string.settings_bracket_style_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val styles = listOf(
                            com.cnpstar.framesafe.model.BracketStyle.VIEWFINDER to R.string.bracket_style_viewfinder,
                            com.cnpstar.framesafe.model.BracketStyle.FULL_BOX to R.string.bracket_style_full,
                            com.cnpstar.framesafe.model.BracketStyle.CORNERS to R.string.bracket_style_corners,
                        )
                        styles.forEach { (style, labelRes) ->
                            val selected = bracketStyle == style
                            SettingsSegmentedPill(
                                label = stringResource(labelRes),
                                selected = selected,
                                onClick = { onSelectBracketStyle(style) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_unit_display_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingsSegmentedPill(
                                label = stringResource(R.string.unit_mode_px),
                                selected = unitDisplayMode == com.cnpstar.framesafe.model.UnitDisplayMode.PX,
                                onClick = { onSelectUnitDisplayMode(com.cnpstar.framesafe.model.UnitDisplayMode.PX) },
                            )
                            SettingsSegmentedPill(
                                label = stringResource(R.string.unit_mode_pct),
                                selected = unitDisplayMode == com.cnpstar.framesafe.model.UnitDisplayMode.PCT,
                                onClick = { onSelectUnitDisplayMode(com.cnpstar.framesafe.model.UnitDisplayMode.PCT) },
                            )
                        }
                    }
                }
            }

            // ---- Living Frame Registry & Auto-Sync Section ----
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_registry_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = SafeZoneMint,
                            )
                            Text(
                                text = if (registryUpdatedAt.isNotBlank()) {
                                    stringResource(
                                        R.string.settings_registry_version_date,
                                        registryVersion,
                                        registryUpdatedAt.substringBefore("T"),
                                    )
                                } else {
                                    stringResource(R.string.settings_registry_version, registryVersion)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_auto_sync_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Switch(
                                checked = autoSyncEnabled,
                                onCheckedChange = onToggleAutoSync,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = StudioOnPrimary,
                                    checkedTrackColor = SafeZoneMint,
                                ),
                                modifier = Modifier.testTag("auto_sync_switch"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            enabled = !isCheckingRegistry,
                            onClick = onCheckRegistryUpdates,
                            border = BorderStroke(1.dp, SafeZoneMint.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("check_registry_updates_button"),
                        ) {
                            if (isCheckingRegistry) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = SafeZoneMint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = stringResource(R.string.action_check_ui_updates),
                                style = MaterialTheme.typography.labelMedium,
                                color = SafeZoneMint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (pendingRegistryVersion != null) {
                            Button(
                                onClick = onApplyRegistryUpdate,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SafeZoneMint,
                                    contentColor = StudioOnPrimary,
                                ),
                                modifier = Modifier.heightIn(min = 42.dp).testTag("apply_registry_update_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_apply_update),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (!registrySyncMessage.isNullOrBlank() || pendingRegistryDiffs.isNotEmpty()) {
                        Surface(
                            color = StudioSurfaceContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (registrySyncError) DangerCoral.copy(alpha = 0.6f) else StudioBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (!registrySyncMessage.isNullOrBlank()) {
                                    Text(
                                        text = registrySyncMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (registrySyncError) DangerCoral else SafeZoneMint,
                                    )
                                }
                                pendingRegistryDiffs.filter { it.hasChanges }.forEach { diff ->
                                    Text(
                                        text = "${diff.modeName}: T${signedPx(diff.topDeltaPx)} B${signedPx(diff.bottomDeltaPx)} L${signedPx(diff.leftDeltaPx)} R${signedPx(diff.rightDeltaPx)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = StudioBorder)

                    Button(
                        enabled = !isCalibrating,
                        onClick = onLaunchScreenshotCalibration,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioSurfaceContainer,
                            contentColor = SafeZoneMint,
                        ),
                        border = BorderStroke(1.dp, SafeZoneMint.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("calibrate_screenshots_button"),
                    ) {
                        if (isCalibrating) {
                            androidx.compose.material3.CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = SafeZoneMint,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = stringResource(R.string.action_calibrate_screenshots),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_calibrate_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!calibrationSummary.isNullOrBlank()) {
                        Surface(
                            color = StudioSurfaceContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StudioBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (calibrationConfidence != null) {
                                    "$calibrationSummary"
                                } else {
                                    calibrationSummary
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeZoneMint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenPrivacyOptions)
                    .testTag("privacy_options_row"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.PrivacyTip, contentDescription = null, tint = SafeZoneMint, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_privacy_row_title),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                if (isPrivacyOptionsRequired) {
                                    R.string.settings_privacy_row_subtitle
                                } else {
                                    R.string.settings_privacy_unavailable
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = StudioBorder)

            SettingsInfoRow(
                icon = Icons.Rounded.Shield,
                title = stringResource(R.string.settings_offline_title),
                subtitle = stringResource(R.string.settings_offline_subtitle),
            )
            SettingsInfoRow(
                icon = Icons.Rounded.HighQuality,
                title = stringResource(R.string.settings_export_spec_title),
                subtitle = stringResource(R.string.settings_export_spec_subtitle),
            )
            SettingsInfoRow(
                icon = Icons.Rounded.AspectRatio,
                title = stringResource(R.string.settings_specs_2026_title),
                subtitle = stringResource(R.string.settings_specs_2026_subtitle),
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsSegmentedPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) SafeZoneMint.copy(alpha = 0.18f) else StudioSurfaceContainer,
        contentColor = if (selected) SafeZoneMint else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) SafeZoneMint.copy(alpha = 0.7f) else StudioBorder),
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        androidx.compose.foundation.layout.Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun signedPx(value: Int): String = if (value >= 0) "+${value}px" else "${value}px"

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatSec(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val tenths = ((ms % 1000L) / 100L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d.%d", total / 60L, total % 60L, tenths)
}
