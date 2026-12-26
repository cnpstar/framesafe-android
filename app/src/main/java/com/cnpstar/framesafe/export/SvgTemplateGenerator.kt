package com.cnpstar.framesafe.export

import com.cnpstar.framesafe.model.ChromeElementKind
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.SafeZoneProfiles
import java.util.Locale
import kotlin.math.min

data class SvgOverlayLabels(
    val safeLabel: String,
    val watermarkLabel: String,
    val feed45Label: String,
    val grid34Label: String,
    val sponsoredCtaLabel: String,
)

/**
 * Pure Kotlin vector SVG 1.1 safe-zone template generator (zero external libraries).
 * Generates resolution-independent 1080x1920 SVG markup ready for Figma, Canva, and Illustrator.
 * Always formats floating-point attributes with Locale.US so decimal dots remain valid in every locale.
 */
object SvgTemplateGenerator {

    fun generate(
        config: ExportOverlayConfig,
        labels: SvgOverlayLabels,
        width: Int = SafeZoneProfiles.EXPORT_WIDTH,
        height: Int = SafeZoneProfiles.EXPORT_HEIGHT,
    ): String {
        val w = width.toFloat()
        val h = height.toFloat()
        val profile = config.profile
        val isOutlineOnly = config.visualMode == OverlayVisualMode.OUTLINE_ONLY
        val isHighContrast = config.visualMode == OverlayVisualMode.HIGH_CONTRAST

        val sb = StringBuilder(4096)
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine(
            """<svg xmlns="http://www.w3.org/2000/svg" width="$width" height="$height" viewBox="0 0 $width $height">""",
        )

        // 1. Danger zones (or Multi-Platform Heatmap)
        sb.appendLine("""  <g id="danger-zones">""")
        if (config.showDangerHeatmap) {
            SafeZoneProfiles.individualProfiles.forEach { p ->
                val tH = p.topDangerBottom * h
                val bY = p.bottomDangerTop * h
                val rX = p.rightDangerLeft * w
                val rY = p.rightColumnTop * h
                val rW = (w - rX).coerceAtLeast(0f)
                val rH = (p.rightColumnBottom * h - rY).coerceAtLeast(0f)
                val lW = p.leftMarginRight * w
                sb.appendLine(svgRect(0f, 0f, w, tH, "#FF4D6D", "0.17"))
                sb.appendLine(svgRect(0f, bY, w, (h - bY).coerceAtLeast(0f), "#FF4D6D", "0.17"))
                sb.appendLine(svgRect(rX, rY, rW, rH, "#FF4D6D", "0.17"))
                sb.appendLine(svgRect(0f, tH, lW, (bY - tH).coerceAtLeast(0f), "#FF4D6D", "0.17"))
            }
        } else {
            val topH = profile.topDangerBottom * h
            val bottomY = profile.bottomDangerTop * h
            val bottomH = (h - bottomY).coerceAtLeast(0f)
            val rightX = profile.rightDangerLeft * w
            val rightY = profile.rightColumnTop * h
            val rightW = (w - rightX).coerceAtLeast(0f)
            val rightH = (profile.rightColumnBottom * h - rightY).coerceAtLeast(0f)
            val leftW = profile.leftMarginRight * w
            val leftH = (bottomY - topH).coerceAtLeast(0f)

            if (!isOutlineOnly) {
                val fillOpacity = if (isHighContrast) "0.45" else "0.28"
                sb.appendLine(svgRect(0f, 0f, w, topH, "#FF4D6D", fillOpacity))
                sb.appendLine(svgRect(0f, bottomY, w, bottomH, "#FF4D6D", fillOpacity))
                sb.appendLine(svgRect(rightX, rightY, rightW, rightH, "#FF4D6D", fillOpacity))
                sb.appendLine(svgRect(0f, topH, leftW, leftH, "#FF4D6D", fillOpacity))
            } else {
                val strokeOpacity = if (isHighContrast) "0.92" else "0.70"
                val strokeW = if (isHighContrast) "4" else "2.5"
                sb.appendLine(
                    """    <line x1="0" y1="${fmt(topH)}" x2="${fmt(w)}" y2="${fmt(topH)}" stroke="#FF4D6D" stroke-opacity="$strokeOpacity" stroke-width="$strokeW" stroke-dasharray="14 10" />""",
                )
                sb.appendLine(
                    """    <line x1="0" y1="${fmt(bottomY)}" x2="${fmt(w)}" y2="${fmt(bottomY)}" stroke="#FF4D6D" stroke-opacity="$strokeOpacity" stroke-width="$strokeW" stroke-dasharray="14 10" />""",
                )
                sb.appendLine(
                    """    <rect x="${fmt(rightX)}" y="${fmt(rightY)}" width="${fmt(rightW)}" height="${fmt(rightH)}" fill="none" stroke="#FF4D6D" stroke-opacity="$strokeOpacity" stroke-width="$strokeW" stroke-dasharray="14 10" />""",
                )
            }
        }
        sb.appendLine("""  </g>""")

        // 2. Optional UI Chrome simulation
        if (config.showUiSimulation && profile.chromeElements.isNotEmpty()) {
            val chromeOpacity = if (isHighContrast) "0.53" else "0.35"
            val strokeOpacity = if (isHighContrast) "0.82" else "0.57"
            val ctaOpacity = if (isHighContrast) "0.73" else "0.51"

            sb.appendLine("""  <g id="ui-chrome-simulation">""")
            profile.chromeElements.forEach { elem ->
                val x = elem.rect.left * w
                val y = elem.rect.top * h
                val ew = elem.rect.width * w
                val eh = elem.rect.height * h
                when (elem.kind) {
                    ChromeElementKind.ACTION_CIRCLE,
                    ChromeElementKind.AVATAR_CIRCLE,
                    ChromeElementKind.AUDIO_DISC,
                    ChromeElementKind.TOP_ICON_CIRCLE,
                    -> {
                        val cx = x + ew / 2f
                        val cy = y + eh / 2f
                        val r = min(ew, eh) / 2f
                        sb.appendLine(
                            """    <circle cx="${fmt(cx)}" cy="${fmt(cy)}" r="${fmt(r)}" fill="#F4F6F9" fill-opacity="$chromeOpacity" stroke="#FFFFFF" stroke-opacity="$strokeOpacity" stroke-width="3" />""",
                        )
                    }

                    ChromeElementKind.CTA_BANNER -> {
                        sb.appendLine(
                            """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(ew)}" height="${fmt(eh)}" rx="20" ry="20" fill="#FF4D6D" fill-opacity="$ctaOpacity" stroke="#FFFFFF" stroke-opacity="$strokeOpacity" stroke-width="3" />""",
                        )
                        sb.appendLine(
                            """    <text x="${fmt(x + ew / 2f)}" y="${fmt(y + eh / 2f + 9f)}" fill="#FFFFFF" font-family="monospace" font-size="26" font-weight="600" text-anchor="middle">${escapeXml(labels.sponsoredCtaLabel)}</text>""",
                        )
                    }

                    ChromeElementKind.TOP_PILL,
                    ChromeElementKind.SUBSCRIBE_PILL,
                    ChromeElementKind.CAPTION_LINE,
                    -> {
                        val rx = eh / 2f
                        sb.appendLine(
                            """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(ew)}" height="${fmt(eh)}" rx="${fmt(rx)}" ry="${fmt(rx)}" fill="#F4F6F9" fill-opacity="$chromeOpacity" />""",
                        )
                    }
                }
            }
            sb.appendLine("""  </g>""")
        }

        // 3. Optional 3x3 Rule of Thirds
        if (config.showRuleOfThirds) {
            sb.appendLine("""  <g id="rule-of-thirds">""")
            val x1 = w / 3f
            val x2 = 2f * w / 3f
            val y1 = h / 3f
            val y2 = 2f * h / 3f
            sb.appendLine("""    <line x1="${fmt(x1)}" y1="0" x2="${fmt(x1)}" y2="${fmt(h)}" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="2" stroke-dasharray="10 10" />""")
            sb.appendLine("""    <line x1="${fmt(x2)}" y1="0" x2="${fmt(x2)}" y2="${fmt(h)}" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="2" stroke-dasharray="10 10" />""")
            sb.appendLine("""    <line x1="0" y1="${fmt(y1)}" x2="${fmt(w)}" y2="${fmt(y1)}" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="2" stroke-dasharray="10 10" />""")
            sb.appendLine("""    <line x1="0" y1="${fmt(y2)}" x2="${fmt(w)}" y2="${fmt(y2)}" stroke="#FFFFFF" stroke-opacity="0.45" stroke-width="2" stroke-dasharray="10 10" />""")
            sb.appendLine("""  </g>""")
        }

        // 4. Optional 50/50 Split-Screen
        if (config.showSplit5050) {
            val midY = h / 2f
            sb.appendLine("""  <g id="split-50-50">""")
            sb.appendLine("""    <line x1="0" y1="${fmt(midY)}" x2="${fmt(w)}" y2="${fmt(midY)}" stroke="#7DD3FC" stroke-opacity="0.90" stroke-width="3" stroke-dasharray="16 12" />""")
            sb.appendLine("""  </g>""")
        }

        // 5. Optional 20:9 / 19.5:9 Device Crop & Cutout
        if (config.showDeviceCrop) {
            val sideX = SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN * w
            val rightSideX = w - sideX
            val c = SafeZoneProfiles.DEVICE_CUTOUT_RECT
            val cx = c.left * w
            val cy = c.top * h
            val cw = c.width * w
            val ch = c.height * h
            sb.appendLine("""  <g id="device-cutout">""")
            sb.appendLine("""    <line x1="${fmt(sideX)}" y1="0" x2="${fmt(sideX)}" y2="${fmt(h)}" stroke="#F4F6F9" stroke-opacity="0.6" stroke-width="2.5" stroke-dasharray="10 10" />""")
            sb.appendLine("""    <line x1="${fmt(rightSideX)}" y1="0" x2="${fmt(rightSideX)}" y2="${fmt(h)}" stroke="#F4F6F9" stroke-opacity="0.6" stroke-width="2.5" stroke-dasharray="10 10" />""")
            sb.appendLine("""    <rect x="${fmt(cx)}" y="${fmt(cy)}" width="${fmt(cw)}" height="${fmt(ch)}" rx="${fmt(ch / 2f)}" ry="${fmt(ch / 2f)}" fill="none" stroke="#FF4D6D" stroke-opacity="0.85" stroke-width="3" stroke-dasharray="8 8" />""")
            sb.appendLine("""  </g>""")
        }

        // 6. Optional 4:5 Feed crop guide
        if (config.showFeed45Guide) {
            appendCropGuide(
                sb = sb,
                id = "crop-guide-4-5",
                topY = SafeZoneProfiles.FEED_4_5_RECT.top * h,
                bottomY = SafeZoneProfiles.FEED_4_5_RECT.bottom * h,
                w = w,
                label = labels.feed45Label,
                isHighContrast = isHighContrast,
                alignRight = false,
            )
        }

        // 7. Optional 3:4 Profile Grid crop guide
        if (config.showGrid34Guide) {
            appendCropGuide(
                sb = sb,
                id = "crop-guide-3-4",
                topY = SafeZoneProfiles.GRID_3_4_RECT.top * h,
                bottomY = SafeZoneProfiles.GRID_3_4_RECT.bottom * h,
                w = w,
                label = labels.grid34Label,
                isHighContrast = isHighContrast,
                alignRight = true,
            )
        }

        // 8. Optional vertical center axis
        if (config.showCenterAxis) {
            val centerX = w / 2f
            sb.appendLine("""  <g id="center-axis">""")
            if (isHighContrast) {
                sb.appendLine(
                    """    <line x1="${fmt(centerX)}" y1="0" x2="${fmt(centerX)}" y2="${fmt(h)}" stroke="#0B0C0E" stroke-opacity="0.75" stroke-width="7" />""",
                )
            }
            val axisW = if (isHighContrast) "3.5" else "2.5"
            sb.appendLine(
                """    <line x1="${fmt(centerX)}" y1="0" x2="${fmt(centerX)}" y2="${fmt(h)}" stroke="#7DD3FC" stroke-opacity="0.92" stroke-width="$axisW" stroke-dasharray="18 12" />""",
            )
            sb.appendLine("""  </g>""")
        }

        // 9. Safe zone box + studio corner brackets
        val sx = profile.safeRect.left * w
        val sy = profile.safeRect.top * h
        val sw = profile.safeRect.width * w
        val sh = profile.safeRect.height * h
        val sr = sx + sw
        val sbY = sy + sh
        val bracket = 44f
        val safeStroke = if (isHighContrast) "5.5" else "4"
        val bracketStroke = if (isHighContrast) "9" else "7.5"

        sb.appendLine("""  <g id="safe-zone-box">""")
        if (isHighContrast) {
            sb.appendLine(
                """    <rect x="${fmt(sx)}" y="${fmt(sy)}" width="${fmt(sw)}" height="${fmt(sh)}" fill="none" stroke="#0B0C0E" stroke-opacity="0.84" stroke-width="10" />""",
            )
        }
        sb.appendLine(
            """    <rect x="${fmt(sx)}" y="${fmt(sy)}" width="${fmt(sw)}" height="${fmt(sh)}" fill="none" stroke="#00E5B0" stroke-width="$safeStroke" />""",
        )
        val cornerPath = buildString {
            append("M ${fmt(sx)} ${fmt(sy + bracket)} V ${fmt(sy)} H ${fmt(sx + bracket)} ")
            append("M ${fmt(sr - bracket)} ${fmt(sy)} H ${fmt(sr)} V ${fmt(sy + bracket)} ")
            append("M ${fmt(sx)} ${fmt(sbY - bracket)} V ${fmt(sbY)} H ${fmt(sx + bracket)} ")
            append("M ${fmt(sr - bracket)} ${fmt(sbY)} H ${fmt(sr)} V ${fmt(sbY - bracket)}")
        }
        sb.appendLine(
            """    <path d="$cornerPath" fill="none" stroke="#00E5B0" stroke-width="$bracketStroke" stroke-linecap="square" />""",
        )
        sb.appendLine("""  </g>""")

        // 10. Labels
        sb.appendLine("""  <g id="labels">""")
        appendTagPill(
            sb = sb,
            text = labels.safeLabel,
            x = sx + 16f,
            y = sy + 18f,
            textColor = "#00E5B0",
            fontSize = 24,
        )
        appendTagPill(
            sb = sb,
            text = labels.watermarkLabel,
            x = 24f,
            y = 24f,
            textColor = "#F4F6F9",
            fontSize = 22,
        )
        sb.appendLine("""  </g>""")
        sb.appendLine("""</svg>""")
        return sb.toString()
    }

    private fun appendCropGuide(
        sb: StringBuilder,
        id: String,
        topY: Float,
        bottomY: Float,
        w: Float,
        label: String,
        isHighContrast: Boolean,
        alignRight: Boolean,
    ) {
        val strokeW = if (isHighContrast) "4" else "3"
        sb.appendLine("""  <g id="$id">""")
        if (isHighContrast) {
            sb.appendLine(
                """    <line x1="0" y1="${fmt(topY)}" x2="${fmt(w)}" y2="${fmt(topY)}" stroke="#0B0C0E" stroke-opacity="0.75" stroke-width="7" />""",
            )
            sb.appendLine(
                """    <line x1="0" y1="${fmt(bottomY)}" x2="${fmt(w)}" y2="${fmt(bottomY)}" stroke="#0B0C0E" stroke-opacity="0.75" stroke-width="7" />""",
            )
        }
        sb.appendLine(
            """    <line x1="0" y1="${fmt(topY)}" x2="${fmt(w)}" y2="${fmt(topY)}" stroke="#FFB703" stroke-width="$strokeW" stroke-dasharray="22 14" />""",
        )
        sb.appendLine(
            """    <line x1="0" y1="${fmt(bottomY)}" x2="${fmt(w)}" y2="${fmt(bottomY)}" stroke="#FFB703" stroke-width="$strokeW" stroke-dasharray="22 14" />""",
        )
        val estWidth = estimatePillWidth(label, 22)
        val xPos = if (alignRight) (w - estWidth - 20f).coerceAtLeast(20f) else 20f
        appendTagPill(sb, label, xPos, topY + 12f, "#FFB703", 22)
        sb.appendLine("""  </g>""")
    }

    private fun appendTagPill(
        sb: StringBuilder,
        text: String,
        x: Float,
        y: Float,
        textColor: String,
        fontSize: Int,
    ) {
        val padH = 16f
        val pillW = estimatePillWidth(text, fontSize)
        val pillH = fontSize * 1.45f + 16f
        val textX = x + padH
        val textY = y + pillH / 2f + fontSize * 0.34f
        sb.appendLine(
            """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(pillW)}" height="${fmt(pillH)}" rx="12" ry="12" fill="#0B0C0E" fill-opacity="0.84" />""",
        )
        sb.appendLine(
            """    <text x="${fmt(textX)}" y="${fmt(textY)}" fill="$textColor" font-family="monospace" font-size="$fontSize" font-weight="600">${escapeXml(text)}</text>""",
        )
    }

    private fun estimatePillWidth(text: String, fontSize: Int): Float =
        text.length * fontSize * 0.62f + 32f

    private fun svgRect(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        fill: String,
        opacity: String,
    ): String =
        """    <rect x="${fmt(x)}" y="${fmt(y)}" width="${fmt(w)}" height="${fmt(h)}" fill="$fill" fill-opacity="$opacity" />"""

    private fun fmt(value: Float): String = String.format(Locale.US, "%.2f", value)

    internal fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
