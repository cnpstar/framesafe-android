package com.cnpstar.framesafe

import com.cnpstar.framesafe.ads.InterstitialPolicyGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialPolicyGateTest {

    @Test
    fun `refuses to show when consent missing or ad not ready`() {
        val gate = InterstitialPolicyGate()
        assertFalse(gate.canShow(canRequestAds = false, isAdReady = true, nowElapsedMs = 0L))
        assertFalse(gate.canShow(canRequestAds = true, isAdReady = false, nowElapsedMs = 0L))
        assertFalse(gate.canShow(canRequestAds = false, isAdReady = false, nowElapsedMs = 0L))
    }

    @Test
    fun `enforces max 1 interstitial per session and disables preload afterwards`() {
        val gate = InterstitialPolicyGate(maxPerSession = 1, cooldownMs = 120_000L)

        assertTrue(gate.canPreload())
        assertTrue(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 10_000L))

        gate.recordShown(nowElapsedMs = 10_000L)

        assertEquals(1, gate.currentShownCount())
        assertFalse("Must not preload after session cap is reached", gate.canPreload())
        assertFalse(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 10_000L))
        assertFalse(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 500_000L))
    }

    @Test
    fun `enforces minimum 2 minute cooldown when multiple shows are allowed`() {
        val gate = InterstitialPolicyGate(maxPerSession = 2, cooldownMs = 120_000L)

        assertTrue(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 10_000L))
        gate.recordShown(nowElapsedMs = 10_000L)

        assertFalse(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 129_999L))
        assertTrue(gate.canShow(canRequestAds = true, isAdReady = true, nowElapsedMs = 130_000L))
    }
}
