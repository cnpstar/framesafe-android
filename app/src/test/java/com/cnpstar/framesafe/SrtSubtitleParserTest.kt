package com.cnpstar.framesafe

import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.SrtSubtitleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SrtSubtitleParserTest {

    @Test
    fun `parses srt with UTF-8 BOM CRLF Turkish chars HTML and ASS tags`() {
        val raw = "\uFEFF" +
            "1\r\n" +
            "00:00:00,500 --> 00:00:03,200\r\n" +
            "{\\an8}<b>Kaydırmayı durdur!</b>\r\n" +
            "<i>Şimdi özel &amp; net ipucu</i>\r\n" +
            "\r\n" +
            "MALFORMED BLOCK\r\n" +
            "\r\n" +
            "2\r\n" +
            "00:00:04,000 --> 00:00:02,000\r\n" +
            "Invalid inverted timing\r\n" +
            "\r\n" +
            "3\r\n" +
            "00:00:03,500 --> 00:00:06,750\r\n" +
            "<font color=\"#00E5B0\">ĞÜŞİÖÇ ğüşiöç</font>\r\n"

        val cues = SrtSubtitleParser.parse(raw)
        assertEquals(2, cues.size)

        assertEquals(1, cues[0].index)
        assertEquals(500L, cues[0].startMs)
        assertEquals(3200L, cues[0].endMs)
        assertEquals("Kaydırmayı durdur!\nŞimdi özel & net ipucu", cues[0].text)

        assertEquals(3, cues[1].index)
        assertEquals(3500L, cues[1].startMs)
        assertEquals(6750L, cues[1].endMs)
        assertEquals("ĞÜŞİÖÇ ğüşiöç", cues[1].text)
    }

    @Test
    fun `parses webvtt header comments cue settings and short timestamps`() {
        val raw = """
            WEBVTT

            NOTE ignore this comment block

            00:01.200 --> 00:04.800 align:center line:82%
            <b>First hook line</b>

            intro-2
            00:00:05.000 --> 00:00:08.100
            {\pos(540,1400)}Second cue text
        """.trimIndent()

        val cues = SrtSubtitleParser.parse(raw)
        assertEquals(2, cues.size)
        assertEquals(1200L, cues[0].startMs)
        assertEquals(4800L, cues[0].endMs)
        assertEquals("First hook line", cues[0].text)

        assertEquals(5000L, cues[1].startMs)
        assertEquals(8100L, cues[1].endMs)
        assertEquals("Second cue text", cues[1].text)
    }

    @Test
    fun `activeCueAt selects active cue using half-open intervals`() {
        val cues = SrtSubtitleParser.parse(
            """
            1
            00:00:00,000 --> 00:00:02,000
            One

            2
            00:00:02,000 --> 00:00:05,000
            Two
            """.trimIndent(),
        )
        assertNull(SrtSubtitleParser.activeCueAt(cues, -10L))
        assertEquals(1, SrtSubtitleParser.activeCueAt(cues, 0L)?.index)
        assertEquals(1, SrtSubtitleParser.activeCueAt(cues, 1999L)?.index)
        assertEquals(2, SrtSubtitleParser.activeCueAt(cues, 2000L)?.index)
        assertNull(SrtSubtitleParser.activeCueAt(cues, 5000L))
    }

    @Test
    fun `scanCues detects low subtitle collision and computeSafeYBottom resolves it across profiles`() {
        val cues = SrtSubtitleParser.parse(
            """
            1
            00:00:00,000 --> 00:00:03,000
            Stop scrolling right now!
            Keep captions above every button.

            2
            00:00:03,000 --> 00:00:06,500
            Şu an güvenli bölgede mi?
            """.trimIndent(),
        )
        assertNotNull(SrtSubtitleParser.estimateCueRect(cues[0], 0.80f))

        val guideCombos = listOf(
            Triple(false, false, false),
            Triple(true, false, false),
            Triple(true, true, true),
        )
        val profiles = SafeZoneProfiles.individualProfiles + SafeZoneProfiles.commonAll

        for (profile in profiles) {
            for (variant in DeviceVariant.entries) {
                val varied = SafeZoneProfiles.applyDeviceVariant(profile, variant)
                for ((f45, g34, dev) in guideCombos) {
                    val before = SrtSubtitleParser.scanCues(
                        cues = cues,
                        yBottomNorm = 0.94f,
                        profile = varied,
                        showFeed45 = f45,
                        showGrid34 = g34,
                        showDeviceCrop = dev,
                    )
                    assertTrue(
                        "Expected collision at y=0.94 for ${profile.mode}/$variant",
                        before.any { !it.collision.isSafe },
                    )

                    val safeY = SrtSubtitleParser.computeSafeYBottom(
                        cues = cues,
                        currentYBottom = 0.94f,
                        profile = varied,
                        showFeed45 = f45,
                        showGrid34 = g34,
                        showDeviceCrop = dev,
                    )
                    val after = SrtSubtitleParser.scanCues(
                        cues = cues,
                        yBottomNorm = safeY,
                        profile = varied,
                        showFeed45 = f45,
                        showGrid34 = g34,
                        showDeviceCrop = dev,
                    )
                    assertTrue(
                        "Expected all cues safe at y=$safeY for ${profile.mode}/$variant ($f45,$g34,$dev), got ${after.map { it.collision.collisions }}",
                        after.all { it.collision.isSafe },
                    )
                }
            }
        }
    }

    @Test
    fun `computeSafeYBottom also lifts cue away from top bar collision`() {
        val cues = SrtSubtitleParser.parse(
            """
            1
            00:00:00,000 --> 00:00:02,000
            Top hook line
            """.trimIndent(),
        )
        val profile = SafeZoneProfiles.instagramReels
        val safeY = SrtSubtitleParser.computeSafeYBottom(
            cues = cues,
            currentYBottom = 0.12f,
            profile = profile,
        )
        val after = SrtSubtitleParser.scanCues(cues, safeY, profile, false, false, false)
        assertTrue(after.all { it.collision.isSafe })
    }
}
