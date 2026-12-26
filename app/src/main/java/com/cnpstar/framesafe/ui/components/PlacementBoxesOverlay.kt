package com.cnpstar.framesafe.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.model.BoxCollisionResult
import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.CollisionType
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.ui.theme.DangerCoral
import com.cnpstar.framesafe.ui.theme.ObsidianBackground
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import kotlin.math.roundToInt

/**
 * Interactive draggable & resizable Hook / Caption / Logo placement test boxes
 * with real-time collision coloring, warning badges, magnetic center snap, and haptics.
 */
@Composable
fun PlacementBoxesOverlay(
    boxes: List<PlacementTestBox>,
    selectedBoxId: String?,
    collisionResults: Map<String, BoxCollisionResult>,
    onSelectBox: (String) -> Unit,
    onUpdateBoxRect: (String, NormalizedRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (boxes.isEmpty()) return

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        boxes.forEach { box ->
            val collision = collisionResults[box.id]
            val isSafe = collision?.isSafe ?: true
            val isSelected = box.id == selectedBoxId
            val accentColor = if (isSafe) SafeZoneMint else DangerCoral

            val latestRect by rememberUpdatedState(box.rect)
            val latestIsSafe by rememberUpdatedState(isSafe)
            var wasSnappedX by remember(box.id) { mutableStateOf(false) }
            var wasSnappedY by remember(box.id) { mutableStateOf(false) }
            var wasColliding by remember(box.id) { mutableStateOf(!isSafe) }

            val boxLeftPx = (box.rect.left * stageW).roundToInt()
            val boxTopPx = (box.rect.top * stageH).roundToInt()
            val boxWDp = with(density) { (box.rect.width * stageW).toDp() }
            val boxHDp = with(density) { (box.rect.height * stageH).toDp() }

            // Floating collision warning badge just above the box when colliding
            if (collision != null && !collision.isSafe) {
                val warningText = stringResource(collisionWarningStringRes(collision.collisions.first()))
                val badgeTopPx = (boxTopPx - with(density) { 26.dp.roundToPx() }).coerceAtLeast(8)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(boxLeftPx.coerceAtLeast(6), badgeTopPx) }
                        .background(DangerCoral, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = warningText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(boxLeftPx, boxTopPx) }
                    .size(width = boxWDp, height = boxHDp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = if (isSelected) 0.24f else 0.16f))
                    .border(
                        width = if (isSelected) 2.2.dp else 1.5.dp,
                        color = accentColor,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable { onSelectBox(box.id) }
                    .pointerInput(box.id, stageW, stageH) {
                        detectDragGestures(
                            onDragStart = {
                                onSelectBox(box.id)
                                wasColliding = !latestIsSafe
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val snap = CollisionEngine.applyDragWithSnap(
                                    rect = latestRect,
                                    deltaX = dragAmount.x / stageW,
                                    deltaY = dragAmount.y / stageH,
                                )
                                if ((snap.snappedCenterX && !wasSnappedX) ||
                                    (snap.snappedCenterY && !wasSnappedY)
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                wasSnappedX = snap.snappedCenterX
                                wasSnappedY = snap.snappedCenterY
                                if (!latestIsSafe && !wasColliding) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    wasColliding = true
                                } else if (latestIsSafe) {
                                    wasColliding = false
                                }
                                onUpdateBoxRect(box.id, snap.rect)
                            },
                        )
                    },
            ) {
                val sampleText = when (box.kind) {
                    PlacementBoxKind.HOOK_TITLE -> stringResource(R.string.box_hook_sample)
                    PlacementBoxKind.CAPTION_BLOCK -> stringResource(R.string.box_caption_sample)
                    PlacementBoxKind.BRAND_LOGO -> stringResource(R.string.box_logo_sample)
                }
                val displayText = box.customText?.takeIf { it.isNotBlank() } ?: sampleText
                Text(
                    text = displayText,
                    style = if (box.kind == PlacementBoxKind.HOOK_TITLE) {
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 8.dp),
                )

                // Dedicated bottom-end resize handle (28dp hit target)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .background(ObsidianBackground.copy(alpha = 0.78f), CircleShape)
                        .border(1.dp, accentColor, CircleShape)
                        .pointerInput(box.id, stageW, stageH) {
                            detectDragGestures(
                                onDragStart = { onSelectBox(box.id) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val resized = CollisionEngine.applyResize(
                                        rect = latestRect,
                                        deltaW = dragAmount.x / stageW,
                                        deltaH = dragAmount.y / stageH,
                                    )
                                    onUpdateBoxRect(box.id, resized)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = stringResource(R.string.cd_resize_box),
                        tint = accentColor,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

private fun collisionWarningStringRes(type: CollisionType): Int = when (type) {
    CollisionType.TOP_BAR -> R.string.collision_top_bar
    CollisionType.BOTTOM_CTA -> R.string.collision_bottom_cta
    CollisionType.BOTTOM_CAPTION -> R.string.collision_bottom_caption
    CollisionType.RIGHT_ACTION_RAIL -> R.string.collision_right_rail
    CollisionType.LEFT_MARGIN -> R.string.collision_left_margin
    CollisionType.FEED_4_5_CROP -> R.string.collision_feed_4_5
    CollisionType.GRID_3_4_CROP -> R.string.collision_grid_3_4
    CollisionType.DEVICE_CUTOUT -> R.string.collision_device_cutout
}
