package com.cnpstar.framesafe

import com.cnpstar.framesafe.data.RemoteProfileSyncRepository
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.applyEdgeMargins
import com.cnpstar.framesafe.model.clampSafeRect
import com.cnpstar.framesafe.model.NormalizedRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteProfileSyncTest {

    private val validV3Json = """
        {
          "schemaVersion": 3,
          "registryVersion": "2026.12.1",
          "updatedAt": "2026-12-25",
          "sourceName": "FrameSafe Living Registry",
          "remoteFeedUrl": "https://example.com/registry.json",
          "changelog": ["Initial v3 release"],
          "profiles": [
            {
              "mode": "TIKTOK_ORGANIC",
              "slug": "tiktok_organic",
              "version": "2026.12.1",
              "verifiedDate": "2026-12-25",
              "confidence": 94,
              "defaultInCommon": true,
              "safeRect": { "left": 0.045, "top": 0.115, "right": 0.825, "bottom": 0.735 },
              "topDangerBottom": 0.115,
              "bottomDangerTop": 0.735,
              "rightDangerLeft": 0.825,
              "rightColumnTop": 0.42,
              "rightColumnBottom": 0.735,
              "leftMarginRight": 0.045,
              "hasSponsoredCta": false,
              "notes": "Baseline",
              "chromeElements": [
                {
                  "id": "tt_top_pill",
                  "kind": "TOP_PILL",
                  "label": "Tabs",
                  "visible": true,
                  "rect": { "left": 0.24, "top": 0.048, "right": 0.76, "bottom": 0.078 }
                },
                {
                  "id": "tt_hidden",
                  "kind": "CAPTION_LINE",
                  "label": "Hidden",
                  "visible": false,
                  "rect": { "left": 0.05, "top": 0.80, "right": 0.50, "bottom": 0.82 }
                }
              ]
            },
            {
              "mode": "INSTAGRAM_REELS",
              "slug": "ig_reels",
              "version": "2026.12.1",
              "safeRect": { "left": 0.045, "top": 0.140, "right": 0.835, "bottom": 0.650 },
              "topDangerBottom": 0.140,
              "bottomDangerTop": 0.650,
              "rightDangerLeft": 0.835,
              "rightColumnTop": 0.43,
              "rightColumnBottom": 0.650,
              "leftMarginRight": 0.045,
              "hasSponsoredCta": false,
              "chromeElements": []
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parseRegistryJson parses schema v3 profiles and filters invisible chrome elements`() {
        val snapshot = RemoteProfileSyncRepository.parseRegistryJson(validV3Json)
        assertNotNull(snapshot)
        snapshot!!
        assertEquals("2026.12.1", snapshot.registryVersion)
        assertEquals("2026-12-25", snapshot.updatedAt)
        assertEquals("https://example.com/registry.json", snapshot.remoteFeedUrl)
        assertEquals(listOf("Initial v3 release"), snapshot.changelog)

        val tiktok = snapshot.profilesByMode[PlatformMode.TIKTOK_ORGANIC]
        assertNotNull(tiktok)
        tiktok!!
        assertEquals(0.115f, tiktok.safeRect.top, 0.0001f)
        assertEquals(0.735f, tiktok.safeRect.bottom, 0.0001f)
        assertEquals(1, tiktok.chromeElements.size)

        // Fallback chrome elements kick in when JSON array is empty
        val reels = snapshot.profilesByMode[PlatformMode.INSTAGRAM_REELS]
        assertNotNull(reels)
        assertTrue(reels!!.chromeElements.isNotEmpty())
    }

    @Test
    fun `parseRegistryJson rejects malformed or unsupported json`() {
        assertNull(RemoteProfileSyncRepository.parseRegistryJson(""))
        assertNull(RemoteProfileSyncRepository.parseRegistryJson("{not valid json"))
        assertNull(RemoteProfileSyncRepository.parseRegistryJson("""{"schemaVersion": 2, "registryVersion": "1.0", "profiles": []}"""))
        assertNull(RemoteProfileSyncRepository.parseRegistryJson("""{"schemaVersion": 3, "registryVersion": "", "profiles": []}"""))
        assertNull(
            RemoteProfileSyncRepository.parseRegistryJson(
                """
                {
                  "schemaVersion": 3,
                  "registryVersion": "2026.12.2",
                  "profiles": [
                    {
                      "mode": "TIKTOK_ORGANIC",
                      "safeRect": { "left": 0.9, "top": 0.5, "right": 0.2, "bottom": 0.4 }
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `computeDiffs reports accurate 1080x1920 pixel deltas`() {
        val current = RemoteProfileSyncRepository.parseRegistryJson(validV3Json)!!
        // Move TikTok top from 0.115 -> 0.125 (+19px), bottom from 0.735 -> 0.725 (+19px margin), right 0.825 -> 0.815 (+11px margin)
        val updatedJson = validV3Json
            .replace("\"registryVersion\": \"2026.12.1\"", "\"registryVersion\": \"2026.12.2\"")
            .replace("\"version\": \"2026.12.1\"", "\"version\": \"2026.12.2\"")
            .replace(
                """{ "left": 0.045, "top": 0.115, "right": 0.825, "bottom": 0.735 }""",
                """{ "left": 0.045, "top": 0.125, "right": 0.815, "bottom": 0.725 }""",
            )
        val incoming = RemoteProfileSyncRepository.parseRegistryJson(updatedJson)!!
        val diffs = RemoteProfileSyncRepository.computeDiffs(current, incoming)

        val tiktokDiff = diffs.first { it.modeName == PlatformMode.TIKTOK_ORGANIC.name }
        assertTrue(tiktokDiff.hasChanges)
        assertEquals("2026.12.1", tiktokDiff.oldVersion)
        assertEquals("2026.12.2", tiktokDiff.newVersion)
        assertEquals(19, tiktokDiff.topDeltaPx)
        assertEquals(19, tiktokDiff.bottomDeltaPx)
        assertEquals(0, tiktokDiff.leftDeltaPx)
        assertEquals(11, tiktokDiff.rightDeltaPx)

        val reelsDiff = diffs.first { it.modeName == PlatformMode.INSTAGRAM_REELS.name }
        assertEquals(0, reelsDiff.topDeltaPx)
        assertEquals(0, reelsDiff.bottomDeltaPx)
        // Version string changed so hasChanges is true
        assertTrue(reelsDiff.hasChanges)
    }

    @Test
    fun `applyEdgeMargins clamps safely and keeps user overrides coherent`() {
        val base = SafeZoneProfiles.tiktokOrganic
        val tuned = applyEdgeMargins(base, top = 0.15f, bottom = 0.30f, left = 0.06f, right = 0.20f)
        assertEquals(0.06f, tuned.safeRect.left, 0.0001f)
        assertEquals(0.15f, tuned.safeRect.top, 0.0001f)
        assertEquals(0.80f, tuned.safeRect.right, 0.0001f)
        assertEquals(0.70f, tuned.safeRect.bottom, 0.0001f)
        assertEquals(tuned.safeRect.top, tuned.topDangerBottom, 0.0001f)
        assertEquals(tuned.safeRect.bottom, tuned.bottomDangerTop, 0.0001f)
        assertEquals(tuned.safeRect.right, tuned.rightDangerLeft, 0.0001f)
        assertEquals(tuned.safeRect.left, tuned.leftMarginRight, 0.0001f)

        val extreme = applyEdgeMargins(base, top = 0.99f, bottom = 0.90f, left = 0.95f, right = 0.90f)
        assertTrue(extreme.safeRect.left >= 0f && extreme.safeRect.right <= 1f)
        assertTrue(extreme.safeRect.width >= 0.1999f)
        assertTrue(extreme.safeRect.top >= 0f && extreme.safeRect.bottom <= 1f)
        assertTrue(extreme.safeRect.height >= 0.1499f)
        assertTrue(extreme.rightColumnTop in extreme.safeRect.top..extreme.safeRect.bottom)

        val clamped = clampSafeRect(NormalizedRect(left = -0.2f, top = Float.NaN, right = 1.4f, bottom = 0.05f))
        assertEquals(0f, clamped.left, 0.0001f)
        assertEquals(1f, clamped.right, 0.0001f)
        assertTrue(clamped.height >= 0.1499f)

        val overrides = mapOf(PlatformMode.TIKTOK_ORGANIC to tuned.safeRect)
        val roundTrip = RemoteProfileSyncRepository.deserializeOverrides(
            RemoteProfileSyncRepository.serializeOverrides(overrides),
        )
        assertFalse(roundTrip.isEmpty())
        assertEquals(tuned.safeRect.top, roundTrip[PlatformMode.TIKTOK_ORGANIC]!!.top, 0.0001f)
    }

    @Test
    fun `loadBundledSnapshot parses real assets safe_zone_registry json`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = RemoteProfileSyncRepository(context)
        val snapshot = repo.loadBundledSnapshot()
        assertNotNull(snapshot)
        snapshot!!
        assertEquals("2026.12.2", snapshot.registryVersion)
        assertNotNull(snapshot.profilesByMode[PlatformMode.TIKTOK_ORGANIC])
        assertNotNull(snapshot.profilesByMode[PlatformMode.TIKTOK_AD])
        assertNotNull(snapshot.profilesByMode[PlatformMode.INSTAGRAM_REELS])
        assertNotNull(snapshot.profilesByMode[PlatformMode.YOUTUBE_SHORTS])
        assertNotNull(snapshot.profilesByMode[PlatformMode.COMMON_ALL])
    }
}
