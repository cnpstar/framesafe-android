package com.cnpstar.framesafe

import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.SafeZoneProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFixAndVariantTest {

    @Test
    fun `autoFixBoxToSafeZone resolves collisions across all profiles guides variants and RTL`() {
        val testBoxes = listOf(
            PlacementTestBox("oversized", PlacementBoxKind.HOOK_TITLE, NormalizedRect(0.0f, 0.0f, 1.0f, 1.0f), customText = "Full bleed"),
            PlacementTestBox("top_left", PlacementBoxKind.BRAND_LOGO, NormalizedRect(0.01f, 0.01f, 0.28f, 0.12f)),
            PlacementTestBox("bottom_right", PlacementBoxKind.CAPTION_BLOCK, NormalizedRect(0.55f, 0.78f, 0.99f, 0.98f)),
            PlacementTestBox("cutout", PlacementBoxKind.BRAND_LOGO, NormalizedRect(0.36f, 0.02f, 0.64f, 0.09f)),
        )
        val guideCombos = listOf(
            Triple(false, false, false),
            Triple(true, false, false),
            Triple(false, true, false),
            Triple(false, false, true),
            Triple(true, true, true),
        )
        val profiles = SafeZoneProfiles.individualProfiles + SafeZoneProfiles.commonAll

        for (base in profiles) {
            for (variant in DeviceVariant.entries) {
                for (isRtl in listOf(false, true)) {
                    val profile = SafeZoneProfiles.applyRtlMirror(
                        SafeZoneProfiles.applyDeviceVariant(base, variant),
                        isRtl,
                    )
                    for ((f45, g34, dev) in guideCombos) {
                        for (box in testBoxes) {
                            val fixedRect = CollisionEngine.autoFixBoxToSafeZone(
                                box = box,
                                profile = profile,
                                showFeed45Guide = f45,
                                showGrid34Guide = g34,
                                showDeviceCrop = dev,
                            )
                            val eval = CollisionEngine.evaluate(
                                box = box.copy(rect = fixedRect),
                                profile = profile,
                                showFeed45Guide = f45,
                                showGrid34Guide = g34,
                                showDeviceCrop = dev,
                            )
                            assertTrue(
                                "Expected safe after autoFix for ${base.mode}/$variant/rtl=$isRtl/($f45,$g34,$dev)/${box.id}, got ${eval.collisions} rect=$fixedRect safe=${profile.safeRect}",
                                eval.isSafe,
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `all five DeviceVariant transforms produce valid clamped coherent profiles`() {
        val base = SafeZoneProfiles.tiktokOrganic

        val standard = SafeZoneProfiles.applyDeviceVariant(base, DeviceVariant.STANDARD_9_16)
        assertEquals(base, standard)

        val iphone = SafeZoneProfiles.applyDeviceVariant(base, DeviceVariant.IPHONE_19_5_9)
        assertTrue(iphone.safeRect.left > base.safeRect.left)
        assertTrue(iphone.safeRect.right < base.safeRect.right)
        assertTrue(iphone.safeRect.top >= 0.125f)
        assertTrue(iphone.safeRect.bottom < base.safeRect.bottom)
        assertEquals(iphone.safeRect.top, iphone.topDangerBottom, 0.0001f)
        assertEquals(iphone.safeRect.bottom, iphone.bottomDangerTop, 0.0001f)
        assertEquals(iphone.safeRect.left, iphone.leftMarginRight, 0.0001f)
        assertEquals(iphone.safeRect.right, iphone.rightDangerLeft, 0.0001f)

        val android = SafeZoneProfiles.applyDeviceVariant(base, DeviceVariant.ANDROID_20_9)
        assertTrue(android.safeRect.left > iphone.safeRect.left)
        assertTrue(android.safeRect.right < iphone.safeRect.right)
        assertTrue(android.safeRect.bottom < base.safeRect.bottom)

        val expanded = SafeZoneProfiles.applyDeviceVariant(base, DeviceVariant.EXPANDED_CAPTION)
        assertEquals(base.safeRect.left, expanded.safeRect.left, 0.0001f)
        assertEquals(base.safeRect.right, expanded.safeRect.right, 0.0001f)
        assertEquals(base.safeRect.top, expanded.safeRect.top, 0.0001f)
        assertEquals(base.safeRect.bottom - 0.08f, expanded.safeRect.bottom, 0.0001f)

        val clean = SafeZoneProfiles.applyDeviceVariant(base, DeviceVariant.CLEAN_MODE)
        assertEquals(0.03f, clean.safeRect.left, 0.0001f)
        assertEquals(0.06f, clean.safeRect.top, 0.0001f)
        assertEquals(0.97f, clean.safeRect.right, 0.0001f)
        assertEquals(0.92f, clean.safeRect.bottom, 0.0001f)
        assertTrue(clean.chromeElements.isEmpty())

        // Cycle wraps back cleanly after 5 steps
        var current = DeviceVariant.STANDARD_9_16
        repeat(DeviceVariant.entries.size) {
            current = current.next()
        }
        assertEquals(DeviceVariant.STANDARD_9_16, current)
    }

    @Test
    fun `applyRtlMirror is an exact involution for all profiles`() {
        val profiles = SafeZoneProfiles.individualProfiles + SafeZoneProfiles.commonAll
        for (profile in profiles) {
            assertEquals(profile, SafeZoneProfiles.applyRtlMirror(profile, false))

            val once = SafeZoneProfiles.applyRtlMirror(profile, true)
            assertFalse("Expected asymmetric profile ${profile.mode} to change when mirrored", once == profile)
            assertEquals(1f - profile.safeRect.right, once.safeRect.left, 0.0001f)
            assertEquals(1f - profile.safeRect.left, once.safeRect.right, 0.0001f)
            assertEquals(1f - profile.rightDangerLeft, once.leftMarginRight, 0.0001f)
            assertEquals(1f - profile.leftMarginRight, once.rightDangerLeft, 0.0001f)

            val twice = SafeZoneProfiles.applyRtlMirror(once, true)
            assertEquals("Expected exact double-mirror equality for ${profile.mode}", profile, twice)
        }
    }

    @Test
    fun `PlacementTestBox customText defaults to null and preserves backward compatibility`() {
        val defaultBox = PlacementTestBox("b1", PlacementBoxKind.HOOK_TITLE, NormalizedRect(0.2f, 0.2f, 0.6f, 0.3f))
        assertEquals(null, defaultBox.customText)

        val customBox = defaultBox.copy(customText = "My Custom Hook")
        assertEquals("My Custom Hook", customBox.customText)
    }
}
