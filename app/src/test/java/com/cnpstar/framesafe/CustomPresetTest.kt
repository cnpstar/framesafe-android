package com.cnpstar.framesafe

import com.cnpstar.framesafe.data.CustomSafePreset
import com.cnpstar.framesafe.data.PresetRepository
import com.cnpstar.framesafe.model.PlatformMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomPresetTest {

    @Test
    fun `toSafeZoneProfile clamps excessive margins and preserves valid rect`() {
        val preset = CustomSafePreset(
            id = "p1",
            name = "Client A - Heavy Caption",
            topPct = 0.80f,
            bottomPct = 0.90f,
            leftPct = 0.50f,
            rightPct = 0.90f,
            showSplit5050 = true,
        )
        val profile = preset.toSafeZoneProfile()
        assertEquals(PlatformMode.CUSTOM_PRESET, profile.mode)
        assertTrue(profile.safeRect.left in 0f..1f)
        assertTrue(profile.safeRect.top in 0f..1f)
        assertTrue(profile.safeRect.right in 0f..1f)
        assertTrue(profile.safeRect.bottom in 0f..1f)
        assertTrue(profile.safeRect.left < profile.safeRect.right)
        assertTrue(profile.safeRect.top < profile.safeRect.bottom)
        assertEquals("client_a_heavy_caption", preset.fileSlug())
    }

    @Test
    fun `blank name produces safe fallback fileSlug`() {
        val preset = CustomSafePreset(
            id = "p2",
            name = "!!!",
            topPct = 0.12f,
            bottomPct = 0.30f,
            leftPct = 0.05f,
            rightPct = 0.18f,
        )
        assertEquals("custom", preset.fileSlug())
    }

    @Test
    fun `deserializePresets handles empty and malformed json safely`() {
        assertTrue(PresetRepository.deserializePresets("").isEmpty())
        assertTrue(PresetRepository.deserializePresets("{not json").isEmpty())
    }
}
