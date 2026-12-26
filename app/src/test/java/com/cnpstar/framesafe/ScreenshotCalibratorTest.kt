package com.cnpstar.framesafe

import com.cnpstar.framesafe.model.CalibrationMode
import com.cnpstar.framesafe.model.ScreenshotCalibrator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScreenshotCalibratorTest {

    @Test
    fun `calibrateFromRgbPair detects static top bottom and right chrome within tolerance and high confidence`() {
        val width = 180
        val height = 320
        val topChromeEnd = (height * 0.12f).toInt()
        val bottomChromeStart = (height * 0.70f).toInt()
        val rightRailStart = (width * 0.82f).toInt()
        val rightRailTop = (height * 0.42f).toInt()

        val rngA = Random(101)
        val rngB = Random(202)
        val rgbA = IntArray(width * height)
        val rgbB = IntArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val isTopChrome = y < topChromeEnd
                val isBottomChrome = y >= bottomChromeStart
                val isRightChrome = x >= rightRailStart && y >= rightRailTop && y < bottomChromeStart

                if (isTopChrome || isBottomChrome || isRightChrome) {
                    val chromeColor = 0xFF20242A.toInt()
                    rgbA[idx] = chromeColor
                    rgbB[idx] = chromeColor
                } else {
                    // Distinct dynamic video frames
                    val rA = rngA.nextInt(0, 140)
                    val gA = rngA.nextInt(0, 140)
                    val bA = rngA.nextInt(0, 140)
                    val rB = rngB.nextInt(140, 255)
                    val gB = rngB.nextInt(140, 255)
                    val bB = rngB.nextInt(140, 255)
                    rgbA[idx] = (0xFF shl 24) or (rA shl 16) or (gA shl 8) or bA
                    rgbB[idx] = (0xFF shl 24) or (rB shl 16) or (gB shl 8) or bB
                }
            }
        }

        val result = ScreenshotCalibrator.calibrateFromRgbPair(rgbA, rgbB, width, height)
        assertEquals(CalibrationMode.TWO_SCREENSHOT_DIFF, result.mode)
        assertEquals(0.12f, result.safeRect.top, 0.05f)
        assertEquals(0.70f, result.safeRect.bottom, 0.05f)
        assertEquals(0.82f, result.safeRect.right, 0.05f)
        assertTrue("Expected confidence >= 70 but got ${result.confidence}", result.confidence >= 70)
        assertTrue(result.rightColumnTop in result.safeRect.top..result.safeRect.bottom)
    }

    @Test
    fun `calibrateFromRgbPair returns low confidence when screenshots are identical`() {
        val width = 180
        val height = 320
        val identical = IntArray(width * height) { 0xFF334455.toInt() }
        val result = ScreenshotCalibrator.calibrateFromRgbPair(identical, identical.copyOf(), width, height)
        assertEquals(CalibrationMode.TWO_SCREENSHOT_DIFF, result.mode)
        assertTrue("Expected low confidence for identical shots, got ${result.confidence}", result.confidence <= 30)
    }

    @Test
    fun `calibrateFromSingleRgb returns bounded safe heuristic rectangle`() {
        val width = 180
        val height = 320
        val rgb = IntArray(width * height) { idx ->
            val y = idx / width
            val x = idx % width
            if (y in 20..36 || y in 230..290 || (x > 152 && y in 140..230)) {
                0xFFFAFAFA.toInt()
            } else {
                0xFF182230.toInt()
            }
        }
        val result = ScreenshotCalibrator.calibrateFromSingleRgb(rgb, width, height)
        assertEquals(CalibrationMode.SINGLE_SCREENSHOT_HEURISTIC, result.mode)
        assertTrue(result.safeRect.top in 0.08f..0.22f)
        assertTrue(result.safeRect.bottom in 0.60f..0.80f)
        assertTrue(result.safeRect.right in 0.76f..0.88f)
        assertTrue(result.safeRect.left in 0f..0.20f)
        assertTrue(result.confidence in 1..100)
    }
}
