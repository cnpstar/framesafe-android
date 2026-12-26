package com.cnpstar.framesafe.model

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CalibrationMode {
    TWO_SCREENSHOT_DIFF,
    SINGLE_SCREENSHOT_HEURISTIC,
}

data class CalibrationResult(
    val mode: CalibrationMode,
    val safeRect: NormalizedRect,
    val rightColumnTop: Float,
    val confidence: Int,
    val summary: String,
)

/**
 * On-device safe-zone calibrator.
 * - Core RGB analyzers are pure Kotlin with zero Android dependencies for fast JVM unit tests.
 * - Bitmap wrappers downscale inputs to 180x320 before analyzing to stay memory-safe and fast.
 */
object ScreenshotCalibrator {
    const val TARGET_WIDTH = 180
    const val TARGET_HEIGHT = 320

    private const val DEFAULT_LEFT_MARGIN = 0.045f

    /**
     * Detects static UI chrome bands across two screenshots of different content from the same app
     * by computing per-pixel RGB L1 differences.
     */
    fun calibrateFromRgbPair(
        rgbA: IntArray,
        rgbB: IntArray,
        width: Int,
        height: Int,
        diffThreshold: Int = 26,
    ): CalibrationResult {
        val totalPixels = width * height
        if (width <= 0 || height <= 0 || rgbA.size < totalPixels || rgbB.size < totalPixels) {
            return CalibrationResult(
                mode = CalibrationMode.TWO_SCREENSHOT_DIFF,
                safeRect = SafeZoneProfiles.tiktokOrganic.safeRect,
                rightColumnTop = SafeZoneProfiles.tiktokOrganic.rightColumnTop,
                confidence = 0,
                summary = "Invalid screenshot buffer dimensions; kept baseline profile.",
            )
        }

        val threshold = diffThreshold.coerceAtLeast(1)
        val isStatic = BooleanArray(totalPixels)
        var dynamicCount = 0

        for (i in 0 until totalPixels) {
            val a = rgbA[i]
            val b = rgbB[i]
            val dr = abs(((a ushr 16) and 0xFF) - ((b ushr 16) and 0xFF))
            val dg = abs(((a ushr 8) and 0xFF) - ((b ushr 8) and 0xFF))
            val db = abs((a and 0xFF) - (b and 0xFF))
            val staticPixel = (dr + dg + db) <= threshold
            isStatic[i] = staticPixel
            if (!staticPixel) dynamicCount++
        }

        val globalDynamicRatio = dynamicCount.toFloat() / totalPixels.toFloat()
        if (globalDynamicRatio < 0.08f) {
            return CalibrationResult(
                mode = CalibrationMode.TWO_SCREENSHOT_DIFF,
                safeRect = SafeZoneProfiles.tiktokOrganic.safeRect,
                rightColumnTop = SafeZoneProfiles.tiktokOrganic.rightColumnTop,
                confidence = (globalDynamicRatio * 300f).roundToInt().coerceIn(5, 25),
                summary = "Screenshots look nearly identical. Pick two different clips for reliable diffing.",
            )
        }

        // Per-row static ratios for top and bottom danger bands
        val rowStaticRatio = FloatArray(height) { y ->
            val rowOffset = y * width
            var s = 0
            for (x in 0 until width) {
                if (isStatic[rowOffset + x]) s++
            }
            s.toFloat() / width.toFloat()
        }

        val maxTopScan = (height * 0.30f).toInt().coerceAtLeast(1)
        var topEdgeRow = 0
        var consecutiveDynamic = 0
        var lastStaticTop = 0
        for (y in 0 until maxTopScan) {
            if (rowStaticRatio[y] >= 0.45f) {
                lastStaticTop = y + 1
                consecutiveDynamic = 0
            } else {
                consecutiveDynamic++
                if (consecutiveDynamic >= 4) break
            }
        }
        topEdgeRow = if (lastStaticTop > 0) lastStaticTop else (height * 0.08f).roundToInt()

        val minBottomScan = (height * 0.50f).toInt().coerceAtLeast(topEdgeRow + 1)
        var lastStaticBottom = height
        consecutiveDynamic = 0
        for (y in height - 1 downTo minBottomScan) {
            if (rowStaticRatio[y] >= 0.45f) {
                lastStaticBottom = y
                consecutiveDynamic = 0
            } else {
                consecutiveDynamic++
                if (consecutiveDynamic >= 4) break
            }
        }
        val bottomEdgeRow = if (lastStaticBottom < height) {
            lastStaticBottom
        } else {
            (height * 0.78f).roundToInt()
        }

        // Lower-body column scan for the right action rail
        val bodyHeight = (bottomEdgeRow - topEdgeRow).coerceAtLeast(1)
        val lowerStartRow = (topEdgeRow + (bodyHeight * 0.35f).toInt()).coerceIn(topEdgeRow, bottomEdgeRow - 1)
        val lowerRowCount = (bottomEdgeRow - lowerStartRow).coerceAtLeast(1)
        val colLowerStaticRatio = FloatArray(width) { x ->
            var s = 0
            for (y in lowerStartRow until bottomEdgeRow) {
                if (isStatic[y * width + x]) s++
            }
            s.toFloat() / lowerRowCount.toFloat()
        }

        val minRightScan = (width * 0.60f).toInt()
        var lastStaticRight = width
        consecutiveDynamic = 0
        for (x in width - 1 downTo minRightScan) {
            if (colLowerStaticRatio[x] >= 0.48f) {
                lastStaticRight = x
                consecutiveDynamic = 0
            } else {
                consecutiveDynamic++
                if (consecutiveDynamic >= 3) break
            }
        }
        val rightEdgeCol = if (lastStaticRight < width) {
            lastStaticRight
        } else {
            (width * 0.85f).roundToInt()
        }

        // Left border scan (falls back to clean creator padding when no solid border exists)
        val fullBodyCount = bodyHeight
        val maxLeftScan = (width * 0.16f).toInt()
        var lastStaticLeft = 0
        consecutiveDynamic = 0
        for (x in 0 until maxLeftScan) {
            var s = 0
            for (y in topEdgeRow until bottomEdgeRow) {
                if (isStatic[y * width + x]) s++
            }
            if (s.toFloat() / fullBodyCount.toFloat() >= 0.65f) {
                lastStaticLeft = x + 1
                consecutiveDynamic = 0
            } else {
                consecutiveDynamic++
                if (consecutiveDynamic >= 3) break
            }
        }

        // Estimate rightColumnTop where the right action rail begins vertically
        val railWidth = (width - rightEdgeCol).coerceAtLeast(1)
        var detectedRightColTopRow = lowerStartRow
        var runStatic = 0
        for (y in topEdgeRow until bottomEdgeRow) {
            var s = 0
            for (x in rightEdgeCol until width) {
                if (isStatic[y * width + x]) s++
            }
            if (s.toFloat() / railWidth.toFloat() >= 0.35f) {
                runStatic++
                if (runStatic >= 2) {
                    detectedRightColTopRow = (y - 1).coerceAtLeast(topEdgeRow)
                    break
                }
            } else {
                runStatic = 0
            }
        }

        val rawLeft = if (lastStaticLeft > 0) lastStaticLeft.toFloat() / width.toFloat() else DEFAULT_LEFT_MARGIN
        val rawTop = topEdgeRow.toFloat() / height.toFloat()
        val rawRight = rightEdgeCol.toFloat() / width.toFloat()
        val rawBottom = bottomEdgeRow.toFloat() / height.toFloat()
        val safeRect = clampSafeRect(NormalizedRect(rawLeft, rawTop, rawRight, rawBottom))
        val rightColTop = (detectedRightColTopRow.toFloat() / height.toFloat()).coerceIn(safeRect.top, safeRect.bottom)

        // Compute confidence from separation between dynamic safe box and static chrome zones
        var innerTotal = 0
        var innerDynamic = 0
        val ix0 = (safeRect.left * width).roundToInt().coerceIn(0, width - 1)
        val ix1 = (safeRect.right * width).roundToInt().coerceIn(ix0 + 1, width)
        val iy0 = (safeRect.top * height).roundToInt().coerceIn(0, height - 1)
        val iy1 = (safeRect.bottom * height).roundToInt().coerceIn(iy0 + 1, height)
        for (y in iy0 until iy1) {
            val rowOff = y * width
            for (x in ix0 until ix1) {
                innerTotal++
                if (!isStatic[rowOff + x]) innerDynamic++
            }
        }
        val innerDynamicRatio = if (innerTotal > 0) innerDynamic.toFloat() / innerTotal else 0f

        var chromeTotal = 0
        var chromeStatic = 0
        for (y in 0 until iy0) {
            val rowOff = y * width
            for (x in 0 until width) {
                chromeTotal++
                if (isStatic[rowOff + x]) chromeStatic++
            }
        }
        for (y in iy1 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                chromeTotal++
                if (isStatic[rowOff + x]) chromeStatic++
            }
        }
        val rcStart = (rightColTop * height).roundToInt().coerceIn(iy0, iy1)
        for (y in rcStart until iy1) {
            val rowOff = y * width
            for (x in ix1 until width) {
                chromeTotal++
                if (isStatic[rowOff + x]) chromeStatic++
            }
        }
        val chromeStaticRatio = if (chromeTotal > 0) chromeStatic.toFloat() / chromeTotal else 0f

        val plausibleTop = safeRect.top in 0.03f..0.28f
        val plausibleBottom = safeRect.bottom in 0.52f..0.92f
        val plausibleRight = safeRect.right in 0.65f..0.96f
        val plausibilityBonus = (if (plausibleTop) 4f else 0f) +
            (if (plausibleBottom) 3f else 0f) +
            (if (plausibleRight) 3f else 0f)

        val confidence = (innerDynamicRatio * 55f + chromeStaticRatio * 35f + plausibilityBonus)
            .roundToInt()
            .coerceIn(15, 98)

        val topPx = (safeRect.top * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val bottomPx = ((1f - safeRect.bottom) * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val rightPx = ((1f - safeRect.right) * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()

        return CalibrationResult(
            mode = CalibrationMode.TWO_SCREENSHOT_DIFF,
            safeRect = safeRect,
            rightColumnTop = rightColTop,
            confidence = confidence,
            summary = "2-shot diff: T ${topPx}px · B ${bottomPx}px · R ${rightPx}px ($confidence% conf.)",
        )
    }

    /**
     * Heuristic fallback when only a single screenshot is supplied.
     * Combines Sobel gradient energy with high-luminance / low-saturation UI overlay density.
     */
    fun calibrateFromSingleRgb(
        rgb: IntArray,
        width: Int,
        height: Int,
    ): CalibrationResult {
        val totalPixels = width * height
        if (width < 4 || height < 4 || rgb.size < totalPixels) {
            return CalibrationResult(
                mode = CalibrationMode.SINGLE_SCREENSHOT_HEURISTIC,
                safeRect = SafeZoneProfiles.tiktokOrganic.safeRect,
                rightColumnTop = SafeZoneProfiles.tiktokOrganic.rightColumnTop,
                confidence = 0,
                summary = "Invalid screenshot buffer dimensions; kept baseline profile.",
            )
        }

        val luma = FloatArray(totalPixels)
        val isUiBright = BooleanArray(totalPixels)
        for (i in 0 until totalPixels) {
            val c = rgb[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = y
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val sat = if (mx > 0) (mx - mn).toFloat() / mx.toFloat() else 0f
            isUiBright[i] = y >= 205f && sat <= 0.25f
        }

        val rowScore = FloatArray(height)
        val colRightScore = FloatArray(width)
        val lowerStart = (height * 0.40f).toInt()
        val lowerEnd = (height * 0.80f).toInt()

        for (y in 1 until height - 1) {
            var rowHits = 0
            val off = y * width
            for (x in 1 until width - 1) {
                val gx = -luma[(y - 1) * width + (x - 1)] + luma[(y - 1) * width + (x + 1)] -
                    2f * luma[off + (x - 1)] + 2f * luma[off + (x + 1)] -
                    luma[(y + 1) * width + (x - 1)] + luma[(y + 1) * width + (x + 1)]
                val gy = -luma[(y - 1) * width + (x - 1)] - 2f * luma[(y - 1) * width + x] - luma[(y - 1) * width + (x + 1)] +
                    luma[(y + 1) * width + (x - 1)] + 2f * luma[(y + 1) * width + x] + luma[(y + 1) * width + (x + 1)]
                val grad = abs(gx) + abs(gy)
                val uiPixel = grad >= 130f || isUiBright[off + x]
                if (uiPixel) {
                    rowHits++
                    if (y in lowerStart until lowerEnd) {
                        colRightScore[x] += 1f
                    }
                }
            }
            rowScore[y] = rowHits.toFloat() / width.toFloat()
        }

        val lowerSpan = (lowerEnd - lowerStart).coerceAtLeast(1).toFloat()
        for (x in 0 until width) {
            colRightScore[x] /= lowerSpan
        }

        // Scan inward within conservative social-app bounds
        var detectedTop = 0.115f
        val topMax = (height * 0.22f).toInt()
        val topMin = (height * 0.08f).toInt()
        for (y in topMax downTo topMin) {
            if (rowScore[y] >= 0.24f) {
                detectedTop = (y + 1).toFloat() / height.toFloat()
                break
            }
        }

        var detectedBottom = 0.72f
        val botMin = (height * 0.60f).toInt()
        val botMax = (height * 0.80f).toInt()
        for (y in botMin..botMax) {
            if (rowScore[y] >= 0.24f) {
                detectedBottom = y.toFloat() / height.toFloat()
                break
            }
        }

        var detectedRight = 0.83f
        val rightMin = (width * 0.76f).toInt()
        val rightMax = (width * 0.90f).toInt()
        for (x in rightMin..rightMax) {
            if (colRightScore[x] >= 0.26f) {
                detectedRight = x.toFloat() / width.toFloat()
                break
            }
        }

        val safeRect = clampSafeRect(
            NormalizedRect(
                left = DEFAULT_LEFT_MARGIN,
                top = detectedTop.coerceIn(0.08f, 0.22f),
                right = detectedRight.coerceIn(0.76f, 0.88f),
                bottom = detectedBottom.coerceIn(0.60f, 0.80f),
            ),
        )
        val rightColTop = 0.42f.coerceIn(safeRect.top, safeRect.bottom)
        val confidence = 56
        val topPx = (safeRect.top * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val bottomPx = ((1f - safeRect.bottom) * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
        val rightPx = ((1f - safeRect.right) * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()

        return CalibrationResult(
            mode = CalibrationMode.SINGLE_SCREENSHOT_HEURISTIC,
            safeRect = safeRect,
            rightColumnTop = rightColTop,
            confidence = confidence,
            summary = "1-shot heuristic: T ${topPx}px · B ${bottomPx}px · R ${rightPx}px ($confidence% conf.)",
        )
    }

    fun calibrateBitmaps(a: Bitmap, b: Bitmap): CalibrationResult {
        val scaledA = scaleToTarget(a)
        val scaledB = scaleToTarget(b)
        return try {
            val count = TARGET_WIDTH * TARGET_HEIGHT
            val bufA = IntArray(count)
            val bufB = IntArray(count)
            scaledA.getPixels(bufA, 0, TARGET_WIDTH, 0, 0, TARGET_WIDTH, TARGET_HEIGHT)
            scaledB.getPixels(bufB, 0, TARGET_WIDTH, 0, 0, TARGET_WIDTH, TARGET_HEIGHT)
            calibrateFromRgbPair(bufA, bufB, TARGET_WIDTH, TARGET_HEIGHT)
        } finally {
            if (scaledA !== a && !scaledA.isRecycled) scaledA.recycle()
            if (scaledB !== b && !scaledB.isRecycled) scaledB.recycle()
        }
    }

    fun calibrateSingleBitmap(a: Bitmap): CalibrationResult {
        val scaledA = scaleToTarget(a)
        return try {
            val count = TARGET_WIDTH * TARGET_HEIGHT
            val bufA = IntArray(count)
            scaledA.getPixels(bufA, 0, TARGET_WIDTH, 0, 0, TARGET_WIDTH, TARGET_HEIGHT)
            calibrateFromSingleRgb(bufA, TARGET_WIDTH, TARGET_HEIGHT)
        } finally {
            if (scaledA !== a && !scaledA.isRecycled) scaledA.recycle()
        }
    }

    private fun scaleToTarget(bitmap: Bitmap): Bitmap {
        if (bitmap.width == TARGET_WIDTH && bitmap.height == TARGET_HEIGHT) return bitmap
        return Bitmap.createScaledBitmap(bitmap, TARGET_WIDTH, TARGET_HEIGHT, true)
    }
}
