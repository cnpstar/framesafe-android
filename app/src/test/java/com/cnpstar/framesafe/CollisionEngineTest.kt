package com.cnpstar.framesafe

import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.CollisionType
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.SafeZoneProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionEngineTest {

    @Test
    fun `box strictly inside tiktokAd safe zone reports zero collisions`() {
        val safe = SafeZoneProfiles.tiktokAd.safeRect
        val box = PlacementTestBox(
            id = "b1",
            kind = PlacementBoxKind.HOOK_TITLE,
            rect = NormalizedRect(
                left = safe.left + 0.04f,
                top = safe.top + 0.04f,
                right = safe.right - 0.04f,
                bottom = safe.bottom - 0.04f,
            ),
        )
        val result = CollisionEngine.evaluate(
            box = box,
            profile = SafeZoneProfiles.tiktokAd,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showDeviceCrop = false,
        )
        assertTrue(result.isSafe)
        assertTrue(result.collisions.isEmpty())
    }

    @Test
    fun `detects top bar bottom cta right rail and left margin collisions on tiktokAd`() {
        val box = PlacementTestBox(
            id = "hit_all",
            kind = PlacementBoxKind.CAPTION_BLOCK,
            rect = NormalizedRect(0.01f, 0.02f, 0.96f, 0.90f),
        )
        val result = CollisionEngine.evaluate(
            box = box,
            profile = SafeZoneProfiles.tiktokAd,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showDeviceCrop = false,
        )
        assertFalse(result.isSafe)
        assertTrue(result.collisions.contains(CollisionType.TOP_BAR))
        assertTrue(result.collisions.contains(CollisionType.BOTTOM_CTA))
        assertTrue(result.collisions.contains(CollisionType.RIGHT_ACTION_RAIL))
        assertTrue(result.collisions.contains(CollisionType.LEFT_MARGIN))
    }

    @Test
    fun `detects bottom caption on organic platform without sponsored CTA`() {
        val box = PlacementTestBox(
            id = "cap",
            kind = PlacementBoxKind.CAPTION_BLOCK,
            rect = NormalizedRect(0.15f, 0.50f, 0.70f, 0.90f),
        )
        val result = CollisionEngine.evaluate(
            box = box,
            profile = SafeZoneProfiles.instagramReels,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showDeviceCrop = false,
        )
        assertTrue(result.collisions.contains(CollisionType.BOTTOM_CAPTION))
        assertFalse(result.collisions.contains(CollisionType.BOTTOM_CTA))
    }

    @Test
    fun `detects 4_5 feed 3_4 grid and 20_9 cutout collisions when guides enabled`() {
        val topCutoutBox = PlacementTestBox(
            id = "logo",
            kind = PlacementBoxKind.BRAND_LOGO,
            rect = NormalizedRect(0.36f, 0.02f, 0.64f, 0.14f),
        )
        val result = CollisionEngine.evaluate(
            box = topCutoutBox,
            profile = SafeZoneProfiles.commonAll,
            showFeed45Guide = true,
            showGrid34Guide = true,
            showDeviceCrop = true,
        )
        assertTrue(result.collisions.contains(CollisionType.FEED_4_5_CROP))
        assertTrue(result.collisions.contains(CollisionType.GRID_3_4_CROP))
        assertTrue(result.collisions.contains(CollisionType.DEVICE_CUTOUT))
    }

    @Test
    fun `magnetic drag snaps box horizontally and vertically to center axis`() {
        val rect = NormalizedRect(0.29f, 0.39f, 0.69f, 0.59f) // center = (0.49, 0.49)
        val snapped = CollisionEngine.applyDragWithSnap(rect, deltaX = 0.005f, deltaY = 0.005f)
        assertTrue(snapped.snappedCenterX)
        assertTrue(snapped.snappedCenterY)
        assertEquals(0.5f, (snapped.rect.left + snapped.rect.right) / 2f, 0.0001f)
        assertEquals(0.5f, (snapped.rect.top + snapped.rect.bottom) / 2f, 0.0001f)
    }

    @Test
    fun `resize enforces minimum box dimensions and unit bounds`() {
        val rect = NormalizedRect(0.20f, 0.20f, 0.50f, 0.40f)
        val shrunk = CollisionEngine.applyResize(rect, deltaW = -1.0f, deltaH = -1.0f)
        assertEquals(0.14f, shrunk.width, 0.0001f)
        assertEquals(0.05f, shrunk.height, 0.0001f)

        val grown = CollisionEngine.applyResize(rect, deltaW = 2.0f, deltaH = 2.0f)
        assertEquals(1.0f, grown.right, 0.0001f)
        assertEquals(1.0f, grown.bottom, 0.0001f)
    }

    @Test
    fun `computePixelMetrics calculates exact 1080x1920 HUD coordinates and clipboard text`() {
        val box = PlacementTestBox(
            id = "hud",
            kind = PlacementBoxKind.HOOK_TITLE,
            rect = NormalizedRect(0.10f, 0.25f, 0.60f, 0.50f),
        )
        val metrics = CollisionEngine.computePixelMetrics(box, SafeZoneProfiles.tiktokOrganic)
        assertEquals(108, metrics.xPx)
        assertEquals(480, metrics.yPx)
        assertEquals(540, metrics.wPx)
        assertEquals(480, metrics.hPx)

        val clip = CollisionEngine.formatClipboardCoordinates("Hook", "TikTok", metrics, "SAFE")
        assertTrue(clip.contains("FrameSafe 1080x1920"))
        assertTrue(clip.contains("X=108px Y=480px W=540px H=480px"))
    }
}
