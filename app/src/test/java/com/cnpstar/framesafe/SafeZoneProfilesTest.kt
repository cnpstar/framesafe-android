package com.cnpstar.framesafe

import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeZoneProfilesTest {

    @Test
    fun `all four platform profiles stay within normalized 0 to 1 bounds`() {
        val profiles = SafeZoneProfiles.individualProfiles + SafeZoneProfiles.commonAll
        for (profile in profiles) {
            val rect = profile.safeRect
            assertTrue("${profile.mode} left >= 0", rect.left >= 0f)
            assertTrue("${profile.mode} top >= 0", rect.top >= 0f)
            assertTrue("${profile.mode} right <= 1", rect.right <= 1f)
            assertTrue("${profile.mode} bottom <= 1", rect.bottom <= 1f)
            assertTrue("${profile.mode} left < right", rect.left < rect.right)
            assertTrue("${profile.mode} top < bottom", rect.top < rect.bottom)
            assertTrue("${profile.mode} has tipRes", profile.mode.tipRes != 0)

            assertFalse("${profile.mode} has chrome elements", profile.chromeElements.isEmpty())
            for (elem in profile.chromeElements) {
                val er = elem.rect
                assertTrue("${profile.mode}/${elem.kind} x bounds", er.left in 0f..1f && er.right in 0f..1f)
                assertTrue("${profile.mode}/${elem.kind} y bounds", er.top in 0f..1f && er.bottom in 0f..1f)
                assertTrue("${profile.mode}/${elem.kind} non-empty", er.width > 0f && er.height > 0f)
            }
        }
    }

    @Test
    fun `tiktokAd and instagramReels match 2026-2027 report specifications`() {
        val ttAd = SafeZoneProfiles.tiktokAd
        assertEquals(240, (ttAd.topDangerBottom * SafeZoneProfiles.EXPORT_HEIGHT).toInt())
        assertEquals(660, ((1f - ttAd.bottomDangerTop) * SafeZoneProfiles.EXPORT_HEIGHT).toInt())
        assertTrue(ttAd.hasSponsoredCta)

        val reels = SafeZoneProfiles.instagramReels
        assertEquals(0.140f, reels.topDangerBottom, 0.001f)
        assertEquals(672, ((1f - reels.bottomDangerTop) * SafeZoneProfiles.EXPORT_HEIGHT).toInt())
    }

    @Test
    fun `commonAll equals exact mathematical intersection of the four platforms`() {
        val individual = SafeZoneProfiles.individualProfiles
        val expectedLeft = individual.maxOf { it.safeRect.left }
        val expectedTop = individual.maxOf { it.safeRect.top }
        val expectedRight = individual.minOf { it.safeRect.right }
        val expectedBottom = individual.minOf { it.safeRect.bottom }

        val common = SafeZoneProfiles.commonAll
        assertEquals(PlatformMode.COMMON_ALL, common.mode)
        assertEquals(expectedLeft, common.safeRect.left, 0.0001f)
        assertEquals(expectedTop, common.safeRect.top, 0.0001f)
        assertEquals(expectedRight, common.safeRect.right, 0.0001f)
        assertEquals(expectedBottom, common.safeRect.bottom, 0.0001f)
        assertTrue(common.mode.requiresRewardedUnlock)
        assertTrue(common.safeRect.pixelWidth() > 0)
        assertTrue(common.safeRect.pixelHeight() > 0)
    }

    @Test
    fun `crop guide rectangles produce exact 1080x1350 and 1080x1440 dimensions`() {
        assertEquals(1080, SafeZoneProfiles.FEED_4_5_RECT.pixelWidth())
        assertEquals(1350, SafeZoneProfiles.FEED_4_5_RECT.pixelHeight())
        assertEquals(1080, SafeZoneProfiles.GRID_3_4_RECT.pixelWidth())
        assertEquals(1440, SafeZoneProfiles.GRID_3_4_RECT.pixelHeight())
    }

    @Test
    fun `overlay visual mode cycles through standard high contrast and outline`() {
        assertEquals(OverlayVisualMode.HIGH_CONTRAST, OverlayVisualMode.STANDARD.next())
        assertEquals(OverlayVisualMode.OUTLINE_ONLY, OverlayVisualMode.HIGH_CONTRAST.next())
        assertEquals(OverlayVisualMode.STANDARD, OverlayVisualMode.OUTLINE_ONLY.next())
    }
}
