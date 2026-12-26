package com.cnpstar.framesafe

import com.cnpstar.framesafe.export.ExportOverlayConfig
import com.cnpstar.framesafe.export.SvgOverlayLabels
import com.cnpstar.framesafe.export.SvgTemplateGenerator
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.SafeZoneProfiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SvgTemplateGeneratorTest {

    private val testLabels = SvgOverlayLabels(
        safeLabel = "SAFE & CLEAR <832x979px>",
        watermarkLabel = "FRAMESAFE • TIKTOK AD • 1080x1920",
        feed45Label = "4:5 FEED",
        grid34Label = "3:4 GRID",
        sponsoredCtaLabel = "SPONSORED \"CTA\"",
    )

    @Test
    fun `generates valid SVG markup with viewBox xml escaping and US decimal dots under TR locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val config = ExportOverlayConfig(
                profile = SafeZoneProfiles.tiktokAd,
                showUiSimulation = true,
                visualMode = OverlayVisualMode.STANDARD,
                showFeed45Guide = true,
                showGrid34Guide = true,
                showCenterAxis = true,
            )
            val svg = SvgTemplateGenerator.generate(config, testLabels)

            assertTrue(svg.contains("""<svg xmlns="http://www.w3.org/2000/svg" width="1080" height="1920" viewBox="0 0 1080 1920">"""))
            assertTrue(svg.trimEnd().endsWith("</svg>"))
            assertTrue(svg.contains("SAFE &amp; CLEAR &lt;832x979px&gt;"))
            assertTrue(svg.contains("SPONSORED &quot;CTA&quot;"))
            assertTrue(svg.contains("""id="crop-guide-4-5""""))
            assertTrue(svg.contains("""id="crop-guide-3-4""""))
            assertTrue(svg.contains("""id="center-axis""""))
            assertTrue(svg.contains("""x1="540.00""""))
            assertFalse("Decimal commas must never appear in SVG coordinates", svg.contains("""x1="540,00""""))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `outline only mode omits filled danger rects and optional layers`() {
        val config = ExportOverlayConfig(
            profile = SafeZoneProfiles.instagramReels,
            showUiSimulation = false,
            visualMode = OverlayVisualMode.OUTLINE_ONLY,
            showFeed45Guide = false,
            showGrid34Guide = false,
            showCenterAxis = false,
        )
        val svg = SvgTemplateGenerator.generate(config, testLabels)

        assertFalse(svg.contains("""id="ui-chrome-simulation""""))
        assertFalse(svg.contains("""id="crop-guide-4-5""""))
        assertFalse(svg.contains("""id="crop-guide-3-4""""))
        assertFalse(svg.contains("""id="center-axis""""))
        assertFalse(svg.contains("""fill="#FF4D6D""""))
        assertTrue(svg.contains("""stroke-dasharray="14 10""""))
    }
}
