package com.cnpstar.framesafe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.UnitDisplayMode
import com.cnpstar.framesafe.model.clampSafeRect
import com.cnpstar.framesafe.ui.theme.ObsidianBackground
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import kotlin.math.roundToInt

/**
 * Interactive 4-edge drag editor overlay for tuning Top, Bottom, Left, and Right safe-zone margins
 * directly on the live 9:16 preview stage with haptic ticks and crisp pixel/percent pill readouts.
 */
@Composable
fun FrameEdgeEditorOverlay(
    profile: SafeZoneProfile,
    safeAccentColor: Color = SafeZoneMint,
    unitDisplayMode: UnitDisplayMode = UnitDisplayMode.PX,
    onEdgeRectChanged: (NormalizedRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val latestRect by rememberUpdatedState(profile.safeRect)
    val latestCallback by rememberUpdatedState(onEdgeRectChanged)

    var lastTopStep by remember { mutableIntStateOf(-1) }
    var lastBottomStep by remember { mutableIntStateOf(-1) }
    var lastLeftStep by remember { mutableIntStateOf(-1) }
    var lastRightStep by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("frame_edge_editor_overlay")) {
        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val rect = profile.safeRect
        val centerX = ((rect.left + rect.right) / 2f) * stageW
        val centerY = ((rect.top + rect.bottom) / 2f) * stageH

        val hTouchW = with(density) { 112.dp.roundToPx() }
        val hTouchH = with(density) { 44.dp.roundToPx() }
        val vTouchW = with(density) { 64.dp.roundToPx() }
        val vTouchH = with(density) { 92.dp.roundToPx() }

        val topMarginPx = (rect.top * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val bottomMarginPx = ((1f - rect.bottom) * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val leftMarginPx = (rect.left * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()
        val rightMarginPx = ((1f - rect.right) * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()

        val topLabel = formatEdgeLabel("T", rect.top, topMarginPx, unitDisplayMode)
        val bottomLabel = formatEdgeLabel("B", 1f - rect.bottom, bottomMarginPx, unitDisplayMode)
        val leftLabel = formatEdgeLabel("L", rect.left, leftMarginPx, unitDisplayMode)
        val rightLabel = formatEdgeLabel("R", 1f - rect.right, rightMarginPx, unitDisplayMode)

        // Subtle dashed border highlight around editable frame
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (rect.left * stageW).roundToInt(),
                        y = (rect.top * stageH).roundToInt(),
                    )
                }
                .size(
                    width = with(density) { (rect.width * stageW).toDp() },
                    height = with(density) { (rect.height * stageH).toDp() },
                )
                .border(2.dp, safeAccentColor.copy(alpha = 0.9f)),
        )

        // TOP handle
        val topOffsetX = (centerX - hTouchW / 2f).roundToInt().coerceIn(0, (stageW - hTouchW).toInt().coerceAtLeast(0))
        val topOffsetY = (rect.top * stageH - hTouchH / 2f).roundToInt().coerceIn(0, (stageH - hTouchH).toInt().coerceAtLeast(0))
        Column(
            modifier = Modifier
                .offset { IntOffset(topOffsetX, topOffsetY) }
                .size(width = with(density) { hTouchW.toDp() }, height = with(density) { hTouchH.toDp() })
                .pointerInput(stageH) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            lastTopStep = (latestRect.top * 100f).roundToInt()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val nextTop = latestRect.top + dragAmount / stageH
                            val updated = clampSafeRect(latestRect.copy(top = nextTop))
                            val step = (updated.top * 100f).roundToInt()
                            if (step != lastTopStep) {
                                lastTopStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestCallback(updated)
                        },
                    )
                }
                .testTag("edge_handle_top"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            EdgePillBadge(label = topLabel, accent = safeAccentColor)
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .width(46.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(safeAccentColor)
                    .border(1.dp, ObsidianBackground, RoundedCornerShape(3.dp)),
            )
        }

        // BOTTOM handle
        val bottomOffsetY = (rect.bottom * stageH - hTouchH / 2f).roundToInt().coerceIn(0, (stageH - hTouchH).toInt().coerceAtLeast(0))
        Column(
            modifier = Modifier
                .offset { IntOffset(topOffsetX, bottomOffsetY) }
                .size(width = with(density) { hTouchW.toDp() }, height = with(density) { hTouchH.toDp() })
                .pointerInput(stageH) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            lastBottomStep = (latestRect.bottom * 100f).roundToInt()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val nextBottom = latestRect.bottom + dragAmount / stageH
                            val updated = clampSafeRect(latestRect.copy(bottom = nextBottom))
                            val step = (updated.bottom * 100f).roundToInt()
                            if (step != lastBottomStep) {
                                lastBottomStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestCallback(updated)
                        },
                    )
                }
                .testTag("edge_handle_bottom"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 3.dp)
                    .width(46.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(safeAccentColor)
                    .border(1.dp, ObsidianBackground, RoundedCornerShape(3.dp)),
            )
            EdgePillBadge(label = bottomLabel, accent = safeAccentColor)
        }

        // LEFT handle
        val leftOffsetX = (rect.left * stageW - vTouchW / 2f).roundToInt().coerceIn(0, (stageW - vTouchW).toInt().coerceAtLeast(0))
        val sideOffsetY = (centerY - vTouchH / 2f).roundToInt().coerceIn(0, (stageH - vTouchH).toInt().coerceAtLeast(0))
        Column(
            modifier = Modifier
                .offset { IntOffset(leftOffsetX, sideOffsetY) }
                .size(width = with(density) { vTouchW.toDp() }, height = with(density) { vTouchH.toDp() })
                .pointerInput(stageW) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            lastLeftStep = (latestRect.left * 100f).roundToInt()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val nextLeft = latestRect.left + dragAmount / stageW
                            val updated = clampSafeRect(latestRect.copy(left = nextLeft))
                            val step = (updated.left * 100f).roundToInt()
                            if (step != lastLeftStep) {
                                lastLeftStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestCallback(updated)
                        },
                    )
                }
                .testTag("edge_handle_left"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(safeAccentColor)
                        .border(1.dp, ObsidianBackground, RoundedCornerShape(3.dp)),
                )
            }
            EdgePillBadge(label = leftLabel, accent = safeAccentColor)
        }

        // RIGHT handle
        val rightOffsetX = (rect.right * stageW - vTouchW / 2f).roundToInt().coerceIn(0, (stageW - vTouchW).toInt().coerceAtLeast(0))
        Column(
            modifier = Modifier
                .offset { IntOffset(rightOffsetX, sideOffsetY) }
                .size(width = with(density) { vTouchW.toDp() }, height = with(density) { vTouchH.toDp() })
                .pointerInput(stageW) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            lastRightStep = (latestRect.right * 100f).roundToInt()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val nextRight = latestRect.right + dragAmount / stageW
                            val updated = clampSafeRect(latestRect.copy(right = nextRight))
                            val step = (updated.right * 100f).roundToInt()
                            if (step != lastRightStep) {
                                lastRightStep = step
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestCallback(updated)
                        },
                    )
                }
                .testTag("edge_handle_right"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(safeAccentColor)
                    .border(1.dp, ObsidianBackground, RoundedCornerShape(3.dp)),
            )
            EdgePillBadge(label = rightLabel, accent = safeAccentColor)
        }
    }
}

@Composable
private fun EdgePillBadge(
    label: String,
    accent: Color,
) {
    Box(
        modifier = Modifier
            .background(ObsidianBackground.copy(alpha = 0.90f), RoundedCornerShape(6.dp))
            .border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
        )
    }
}

private fun formatEdgeLabel(
    prefix: String,
    marginFraction: Float,
    marginPx: Int,
    unitDisplayMode: UnitDisplayMode,
): String = when (unitDisplayMode) {
    UnitDisplayMode.PX -> "$prefix: ${marginPx}px"
    UnitDisplayMode.PCT -> "$prefix: ${(marginFraction * 100f).roundToInt()}%"
}
