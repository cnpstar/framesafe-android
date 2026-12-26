package com.cnpstar.framesafe.model

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class ReadabilityRating {
    EXCELLENT,
    GOOD_WITH_SHADOW,
    POOR,
}

data class ContrastResult(
    val avgLuminance: Double,
    val whiteContrast: Double,
    val blackContrast: Double,
    val recommendedTextIsWhite: Boolean,
    val rating: ReadabilityRating,
) {
    val bestContrast: Double
        get() = max(whiteContrast, blackContrast)
}

/**
 * Pure WCAG 2.1 relative luminance and text-readability contrast analyzer.
 * Zero ML dependencies, zero allocations per pixel, safe to run on Dispatchers.IO.
 */
object ContrastAnalyzer {

    fun analyzeRgb(r: Int, g: Int, b: Int): ContrastResult =
        buildResult(relativeLuminance(r, g, b))

    fun analyzeBitmapRegion(bitmap: Bitmap, normRect: NormalizedRect): ContrastResult {
        val bw = bitmap.width
        val bh = bitmap.height
        if (bw <= 0 || bh <= 0) return buildResult(0.0)

        val x0 = (normRect.left * bw).toInt().coerceIn(0, bw - 1)
        val x1 = (normRect.right * bw).toInt().coerceIn(x0, bw - 1)
        val y0 = (normRect.top * bh).toInt().coerceIn(0, bh - 1)
        val y1 = (normRect.bottom * bh).toInt().coerceIn(y0, bh - 1)

        val stepsX = min(24, (x1 - x0 + 1).coerceAtLeast(1))
        val stepsY = min(24, (y1 - y0 + 1).coerceAtLeast(1))

        var lumSum = 0.0
        var count = 0
        for (iy in 0 until stepsY) {
            val y = if (stepsY == 1) y0 else y0 + ((y1 - y0) * iy) / (stepsY - 1)
            for (ix in 0 until stepsX) {
                val x = if (stepsX == 1) x0 else x0 + ((x1 - x0) * ix) / (stepsX - 1)
                val pixel = bitmap.getPixel(x, y)
                lumSum += relativeLuminance(
                    Color.red(pixel),
                    Color.green(pixel),
                    Color.blue(pixel),
                )
                count++
            }
        }

        val avgLum = if (count > 0) lumSum / count else 0.0
        return buildResult(avgLum)
    }

    internal fun relativeLuminance(r: Int, g: Int, b: Int): Double {
        val rl = linearizeChannel(r.coerceIn(0, 255) / 255.0)
        val gl = linearizeChannel(g.coerceIn(0, 255) / 255.0)
        val bl = linearizeChannel(b.coerceIn(0, 255) / 255.0)
        return 0.2126 * rl + 0.7152 * gl + 0.0722 * bl
    }

    internal fun contrastRatio(l1: Double, l2: Double): Double {
        val bright = max(l1, l2)
        val dark = min(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    private fun linearizeChannel(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun buildResult(avgLum: Double): ContrastResult {
        val white = contrastRatio(1.0, avgLum)
        val black = contrastRatio(avgLum, 0.0)
        val best = max(white, black)
        val rating = when {
            best >= 4.5 -> ReadabilityRating.EXCELLENT
            best >= 3.0 -> ReadabilityRating.GOOD_WITH_SHADOW
            else -> ReadabilityRating.POOR
        }
        return ContrastResult(
            avgLuminance = avgLum,
            whiteContrast = white,
            blackContrast = black,
            recommendedTextIsWhite = white >= black,
            rating = rating,
        )
    }
}
