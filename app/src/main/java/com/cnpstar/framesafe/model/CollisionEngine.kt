package com.cnpstar.framesafe.model

import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlacementBoxKind(val defaultRect: NormalizedRect) {
    HOOK_TITLE(NormalizedRect(0.12f, 0.22f, 0.80f, 0.34f)),
    CAPTION_BLOCK(NormalizedRect(0.10f, 0.48f, 0.78f, 0.59f)),
    BRAND_LOGO(NormalizedRect(0.10f, 0.16f, 0.34f, 0.23f)),
}

data class PlacementTestBox(
    val id: String,
    val kind: PlacementBoxKind,
    val rect: NormalizedRect,
    val customText: String? = null,
)

enum class CollisionType {
    TOP_BAR,
    BOTTOM_CTA,
    BOTTOM_CAPTION,
    RIGHT_ACTION_RAIL,
    LEFT_MARGIN,
    FEED_4_5_CROP,
    GRID_3_4_CROP,
    DEVICE_CUTOUT,
}

data class BoxCollisionResult(
    val boxId: String,
    val collisions: List<CollisionType>,
) {
    val isSafe: Boolean get() = collisions.isEmpty()
}

data class BoxPixelMetrics(
    val xPx: Int,
    val yPx: Int,
    val wPx: Int,
    val hPx: Int,
    val marginTopPx: Int,
    val marginBottomPx: Int,
    val marginLeftPx: Int,
    val marginRightPx: Int,
    val marginTopPct: Int,
    val marginBottomPct: Int,
    val marginLeftPct: Int,
    val marginRightPct: Int,
)

data class SnapDragResult(
    val rect: NormalizedRect,
    val snappedCenterX: Boolean,
    val snappedCenterY: Boolean,
)

/**
 * Pure Kotlin real-time collision detector, magnetic center snapper, and 1080x1920 pixel HUD calculator.
 */
object CollisionEngine {

    private const val MIN_BOX_WIDTH = 0.14f
    private const val MIN_BOX_HEIGHT = 0.05f
    private const val DEFAULT_SNAP_THRESHOLD = 0.018f
    private const val EPS = 0.0005f

    fun evaluate(
        box: PlacementTestBox,
        profile: SafeZoneProfile,
        showFeed45Guide: Boolean,
        showGrid34Guide: Boolean,
        showDeviceCrop: Boolean,
    ): BoxCollisionResult {
        val r = box.rect
        val collisions = mutableListOf<CollisionType>()

        if (r.top < profile.topDangerBottom - EPS) {
            collisions += CollisionType.TOP_BAR
        }
        if (r.bottom > profile.bottomDangerTop + EPS) {
            collisions += if (profile.hasSponsoredCta) {
                CollisionType.BOTTOM_CTA
            } else {
                CollisionType.BOTTOM_CAPTION
            }
        }
        val hitsRightRail = (r.right > profile.rightDangerLeft + EPS &&
            r.bottom > profile.rightColumnTop + EPS &&
            r.top < profile.rightColumnBottom - EPS) ||
            (r.right > profile.safeRect.right + EPS)
        if (hitsRightRail) {
            collisions += CollisionType.RIGHT_ACTION_RAIL
        }
        if (r.left < profile.leftMarginRight - EPS) {
            collisions += CollisionType.LEFT_MARGIN
        }
        if (showFeed45Guide &&
            (r.top < SafeZoneProfiles.FEED_4_5_RECT.top - EPS || r.bottom > SafeZoneProfiles.FEED_4_5_RECT.bottom + EPS)
        ) {
            collisions += CollisionType.FEED_4_5_CROP
        }
        if (showGrid34Guide &&
            (r.top < SafeZoneProfiles.GRID_3_4_RECT.top - EPS || r.bottom > SafeZoneProfiles.GRID_3_4_RECT.bottom + EPS)
        ) {
            collisions += CollisionType.GRID_3_4_CROP
        }
        if (showDeviceCrop) {
            val sideMargin = SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN
            val hitsSides = r.left < sideMargin - EPS || r.right > (1f - sideMargin) + EPS
            val hitsCutout = intersects(r, SafeZoneProfiles.DEVICE_CUTOUT_RECT)
            if (hitsSides || hitsCutout) {
                collisions += CollisionType.DEVICE_CUTOUT
            }
        }

        return BoxCollisionResult(boxId = box.id, collisions = collisions)
    }

    /**
     * Minimally shifts (and shrinks only if larger than available bounds) [box] so it lies
     * strictly inside the active safe rectangle and enabled 4:5, 3:4, and 20:9 cutout guides.
     */
    fun autoFixBoxToSafeZone(
        box: PlacementTestBox,
        profile: SafeZoneProfile,
        showFeed45Guide: Boolean,
        showGrid34Guide: Boolean,
        showDeviceCrop: Boolean,
    ): NormalizedRect {
        var minLeft = maxOf(profile.safeRect.left, profile.leftMarginRight)
        var maxRight = minOf(profile.safeRect.right, profile.rightDangerLeft)
        var minTop = maxOf(profile.safeRect.top, profile.topDangerBottom)
        var maxBottom = minOf(profile.safeRect.bottom, profile.bottomDangerTop)

        if (showFeed45Guide) {
            minTop = maxOf(minTop, SafeZoneProfiles.FEED_4_5_RECT.top)
            maxBottom = minOf(maxBottom, SafeZoneProfiles.FEED_4_5_RECT.bottom)
        }
        if (showGrid34Guide) {
            minTop = maxOf(minTop, SafeZoneProfiles.GRID_3_4_RECT.top)
            maxBottom = minOf(maxBottom, SafeZoneProfiles.GRID_3_4_RECT.bottom)
        }
        if (showDeviceCrop) {
            minLeft = maxOf(minLeft, SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN)
            maxRight = minOf(maxRight, 1f - SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN)
            if (minTop < SafeZoneProfiles.DEVICE_CUTOUT_RECT.bottom) {
                minTop = SafeZoneProfiles.DEVICE_CUTOUT_RECT.bottom
            }
        }

        val safeMinLeft = minLeft.coerceIn(0f, 1f)
        val safeMaxRight = maxRight.coerceIn(safeMinLeft, 1f)
        val safeMinTop = minTop.coerceIn(0f, 1f)
        val safeMaxBottom = maxBottom.coerceIn(safeMinTop, 1f)

        val availW = (safeMaxRight - safeMinLeft).coerceAtLeast(0f)
        val availH = (safeMaxBottom - safeMinTop).coerceAtLeast(0f)

        val targetW = box.rect.width.coerceAtLeast(0.01f).coerceAtMost(availW)
        val targetH = box.rect.height.coerceAtLeast(0.01f).coerceAtMost(availH)

        val newLeft = box.rect.left.coerceIn(safeMinLeft, (safeMaxRight - targetW).coerceAtLeast(safeMinLeft))
        val newTop = box.rect.top.coerceIn(safeMinTop, (safeMaxBottom - targetH).coerceAtLeast(safeMinTop))

        return NormalizedRect(
            left = newLeft,
            top = newTop,
            right = newLeft + targetW,
            bottom = newTop + targetH,
        )
    }

    fun computePixelMetrics(
        box: PlacementTestBox,
        profile: SafeZoneProfile,
    ): BoxPixelMetrics {
        val w = SafeZoneProfiles.EXPORT_WIDTH
        val h = SafeZoneProfiles.EXPORT_HEIGHT
        val r = box.rect
        val safe = profile.safeRect

        val mTop = r.top - safe.top
        val mBottom = safe.bottom - r.bottom
        val mLeft = r.left - safe.left
        val mRight = safe.right - r.right

        return BoxPixelMetrics(
            xPx = (r.left * w).roundToInt(),
            yPx = (r.top * h).roundToInt(),
            wPx = (r.width * w).roundToInt(),
            hPx = (r.height * h).roundToInt(),
            marginTopPx = (mTop * h).roundToInt(),
            marginBottomPx = (mBottom * h).roundToInt(),
            marginLeftPx = (mLeft * w).roundToInt(),
            marginRightPx = (mRight * w).roundToInt(),
            marginTopPct = (mTop * 100f).roundToInt(),
            marginBottomPct = (mBottom * 100f).roundToInt(),
            marginLeftPct = (mLeft * 100f).roundToInt(),
            marginRightPct = (mRight * 100f).roundToInt(),
        )
    }

    fun applyDragWithSnap(
        rect: NormalizedRect,
        deltaX: Float,
        deltaY: Float,
        snapThreshold: Float = DEFAULT_SNAP_THRESHOLD,
    ): SnapDragResult {
        val width = rect.width.coerceIn(MIN_BOX_WIDTH, 1f)
        val height = rect.height.coerceIn(MIN_BOX_HEIGHT, 1f)

        var newLeft = (rect.left + deltaX).coerceIn(0f, 1f - width)
        var newTop = (rect.top + deltaY).coerceIn(0f, 1f - height)

        val centerX = newLeft + width / 2f
        val centerY = newTop + height / 2f

        var snappedX = false
        var snappedY = false

        if (abs(centerX - 0.5f) <= snapThreshold) {
            newLeft = (0.5f - width / 2f).coerceIn(0f, 1f - width)
            snappedX = true
        }
        if (abs(centerY - 0.5f) <= snapThreshold) {
            newTop = (0.5f - height / 2f).coerceIn(0f, 1f - height)
            snappedY = true
        }

        return SnapDragResult(
            rect = NormalizedRect(
                left = newLeft,
                top = newTop,
                right = newLeft + width,
                bottom = newTop + height,
            ),
            snappedCenterX = snappedX,
            snappedCenterY = snappedY,
        )
    }

    fun applyResize(
        rect: NormalizedRect,
        deltaW: Float,
        deltaH: Float,
    ): NormalizedRect {
        val newRight = (rect.right + deltaW).coerceIn(rect.left + MIN_BOX_WIDTH, 1f)
        val newBottom = (rect.bottom + deltaH).coerceIn(rect.top + MIN_BOX_HEIGHT, 1f)
        return NormalizedRect(
            left = rect.left,
            top = rect.top,
            right = newRight,
            bottom = newBottom,
        )
    }

    fun formatClipboardCoordinates(
        boxLabel: String,
        platformName: String,
        metrics: BoxPixelMetrics,
        statusLabel: String,
    ): String = buildString {
        appendLine("FrameSafe 1080x1920 — $platformName")
        appendLine("$boxLabel: $statusLabel")
        appendLine("X=${metrics.xPx}px Y=${metrics.yPx}px W=${metrics.wPx}px H=${metrics.hPx}px")
        append(
            "Margins: T=${metrics.marginTopPx}px (${metrics.marginTopPct}%) | " +
                "B=${metrics.marginBottomPx}px (${metrics.marginBottomPct}%) | " +
                "L=${metrics.marginLeftPx}px (${metrics.marginLeftPct}%) | " +
                "R=${metrics.marginRightPx}px (${metrics.marginRightPct}%)",
        )
    }

    private fun intersects(a: NormalizedRect, b: NormalizedRect): Boolean =
        a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
}
