package com.cnpstar.framesafe

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.cnpstar.framesafe.data.CustomSafePreset
import com.cnpstar.framesafe.data.PresetRepository
import com.cnpstar.framesafe.export.AuditSheetExporter
import com.cnpstar.framesafe.export.ExportFormat
import com.cnpstar.framesafe.export.ExportOverlayConfig
import com.cnpstar.framesafe.export.ExportSource
import com.cnpstar.framesafe.export.PngExportRepository
import com.cnpstar.framesafe.export.ZipBundleExporter
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FrameSafeRobolectricTest {

    @Test
    fun `localized ad_not_ready_message matches EN and TR requirements`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        val enConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val enContext = baseContext.createConfigurationContext(enConfig)
        assertEquals(
            "Ad is not ready yet, please try again shortly",
            enContext.getString(R.string.ad_not_ready_message),
        )

        val trConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("tr"))
        }
        val trContext = baseContext.createConfigurationContext(trConfig)
        assertEquals(
            "Reklam henüz hazır değil, lütfen biraz sonra tekrar deneyin",
            trContext.getString(R.string.ad_not_ready_message),
        )
    }

    @Test
    fun `buildStandardFileName follows framesafe_platform_1080x1920_timestamp_ext format`() {
        val pattern = Regex("""^framesafe_(tiktok_organic|tiktok_ad|ig_reels|yt_shorts|common_all|custom)_1080x1920_\d{8}_\d{6}\.(png|webp|svg|jpg|zip)$""")
        val now = Date(1766260800000L)
        for (mode in PlatformMode.entries) {
            for (format in ExportFormat.entries) {
                val fileName = PngExportRepository.buildStandardFileName(mode, format, now)
                assertTrue("Invalid filename: $fileName", pattern.matches(fileName))
                assertTrue(fileName.contains("_${mode.fileSlug}_"))
                assertTrue(fileName.endsWith(".${format.extension}"))
            }
        }
    }

    @Test
    fun `audit sheet renders 1080x2040 2x2 PNG contact sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pngRepo = PngExportRepository(context)
        val exporter = AuditSheetExporter(context, pngRepo)
        val config = ExportOverlayConfig(
            profile = SafeZoneProfiles.tiktokAd,
            showUiSimulation = true,
            visualMode = OverlayVisualMode.STANDARD,
            showFeed45Guide = true,
            showGrid34Guide = false,
            showCenterAxis = true,
        )
        val bitmap = exporter.renderAuditSheetBitmap(
            source = ExportSource.SampleDrawable,
            config = config,
            timestampsMs = listOf(0L, 1500L, 3000L, 5000L),
        )
        try {
            assertEquals(1080, bitmap.width)
            assertEquals(2040, bitmap.height)
            assertEquals(Bitmap.Config.ARGB_8888, bitmap.config)
            val pngBytes = ByteArrayOutputStream()
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngBytes))
            assertTrue(pngBytes.size() > 0)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `zip bundle exporter creates archive containing 5 valid PNG templates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pngRepo = PngExportRepository(context)
        val zipExporter = ZipBundleExporter(pngRepo)
        val config = ExportOverlayConfig(
            profile = SafeZoneProfiles.tiktokOrganic,
            showUiSimulation = true,
            visualMode = OverlayVisualMode.STANDARD,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showCenterAxis = false,
        )
        val zipBytes = zipExporter.buildZipBytes(config, Date(1766260800000L))
        assertTrue(zipBytes.isNotEmpty())

        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                val data = zis.readBytes()
                assertTrue("Empty entry: ${entry.name}", data.size > 100)
                // PNG magic header: 0x89 'P' 'N' 'G'
                assertEquals(0x89.toByte(), data[0])
                assertEquals('P'.code.toByte(), data[1])
                assertEquals('N'.code.toByte(), data[2])
                assertEquals('G'.code.toByte(), data[3])
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertEquals(5, entries.size)
        assertTrue(entries.any { it.contains("tiktok_organic") })
        assertTrue(entries.any { it.contains("tiktok_ad") })
        assertTrue(entries.any { it.contains("ig_reels") })
        assertTrue(entries.any { it.contains("yt_shorts") })
        assertTrue(entries.any { it.contains("common_all") })
    }

    @Test
    fun `preset repository json round trip preserves custom preset fields`() {
        val input = listOf(
            CustomSafePreset(
                id = "c1",
                name = "Agency A",
                topPct = 0.14f,
                bottomPct = 0.36f,
                leftPct = 0.05f,
                rightPct = 0.19f,
                showSplit5050 = true,
            ),
        )
        val json = PresetRepository.serializePresets(input)
        val decoded = PresetRepository.deserializePresets(json)
        assertEquals(1, decoded.size)
        assertEquals("c1", decoded[0].id)
        assertEquals("Agency A", decoded[0].name)
        assertEquals(0.14f, decoded[0].topPct, 0.0001f)
        assertEquals(0.36f, decoded[0].bottomPct, 0.0001f)
        assertEquals(0.05f, decoded[0].leftPct, 0.0001f)
        assertEquals(0.19f, decoded[0].rightPct, 0.0001f)
        assertTrue(decoded[0].showSplit5050)
    }

    @Test
    fun `transparent template renders 1080x1920 ARGB_8888 and compresses to PNG and WebP`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = PngExportRepository(context)
        val config = ExportOverlayConfig(
            profile = SafeZoneProfiles.tiktokOrganic,
            showUiSimulation = true,
            visualMode = OverlayVisualMode.STANDARD,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showCenterAxis = false,
        )
        val bitmap = repository.renderTransparentTemplateBitmap(config)
        try {
            assertEquals(1080, bitmap.width)
            assertEquals(1920, bitmap.height)
            assertEquals(Bitmap.Config.ARGB_8888, bitmap.config)
            assertEquals(0, Color.alpha(bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)))

            val pngBytes = ByteArrayOutputStream()
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngBytes))
            assertTrue(pngBytes.size() > 0)

            val webpBytes = ByteArrayOutputStream()
            assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, webpBytes))
            assertTrue(webpBytes.size() > 0)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun `marked frame with before-after split renders opaque 1080x1920 and SVG content builds`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = PngExportRepository(context)
        val config = ExportOverlayConfig(
            profile = SafeZoneProfiles.tiktokAd,
            showUiSimulation = true,
            visualMode = OverlayVisualMode.HIGH_CONTRAST,
            showFeed45Guide = true,
            showGrid34Guide = false,
            showCenterAxis = true,
        )
        val bitmap = repository.renderMarkedFrameBitmap(
            source = ExportSource.SampleDrawable,
            config = config,
            beforeAfterSplit = true,
        )
        try {
            assertEquals(1080, bitmap.width)
            assertEquals(1920, bitmap.height)
            val jpegBytes = ByteArrayOutputStream()
            assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, jpegBytes))
            assertTrue(jpegBytes.size() > 0)
        } finally {
            bitmap.recycle()
        }

        val svg = repository.generateSvgContent(config)
        assertTrue(svg.contains("""viewBox="0 0 1080 1920""""))
        assertTrue(svg.contains("TIKTOK"))
    }

    @Test
    fun `manifest declares zero broad media or storage permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(permissions.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(permissions.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(permissions.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertTrue(permissions.contains("android.permission.INTERNET"))
    }
}
