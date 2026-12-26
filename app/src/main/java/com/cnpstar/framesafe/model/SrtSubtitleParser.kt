package com.cnpstar.framesafe.model

import kotlin.math.ceil
import kotlin.math.floor

data class SubtitleCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class CueAuditResult(
    val cue: SubtitleCue,
    val rect: NormalizedRect,
    val collision: BoxCollisionResult,
)

/**
 * Pure Kotlin .srt / .vtt subtitle parser, timeline lookup, normalized rect estimator,
 * and safe-zone collision scanner / vertical auto-lift solver.
 */
object SrtSubtitleParser {

    private const val DEFAULT_FONT_SIZE_PX = 46f
    private const val DEFAULT_BACKDROP_PAD_PX = 28f
    private const val DEFAULT_LINE_HEIGHT_FACTOR = 1.28f
    private const val AVG_CHAR_WIDTH_FACTOR = 0.56f
    private const val MIN_CUE_HEIGHT_NORM = 0.05f
    private const val MAX_CUE_HEIGHT_NORM = 0.80f

    private val TIMESTAMP_LINE_REGEX = Regex(
        """^\s*((?:\d{1,2}:)?\d{2}:\d{2}[,.]\d{1,3})\s*-->\s*((?:\d{1,2}:)?\d{2}:\d{2}[,.]\d{1,3})(?:\s+.*)?$""",
    )
    private val TIMESTAMP_PARTS_REGEX = Regex(
        """^(?:(\d{1,2}):)?(\d{2}):(\d{2})[,.](\d{1,3})$""",
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_TAG_REGEX = Regex("""\{[^}]*\}""")
    private val NUMERIC_INDEX_REGEX = Regex("""^\d+$""")

    fun parse(raw: String): List<SubtitleCue> {
        if (raw.isBlank()) return emptyList()

        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val blocks = normalized.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()
        var autoIndex = 1

        for (block in blocks) {
            val lines = block
                .lines()
                .map { it.trimEnd() }
                .filter { it.isNotBlank() }

            if (lines.isEmpty()) continue

            val firstTrimmed = lines.first().trim()
            if (
                firstTrimmed.startsWith("WEBVTT", ignoreCase = true) ||
                firstTrimmed.equals("NOTE", ignoreCase = true) ||
                firstTrimmed.startsWith("NOTE ", ignoreCase = true) ||
                firstTrimmed.equals("STYLE", ignoreCase = true) ||
                firstTrimmed.equals("REGION", ignoreCase = true)
            ) {
                continue
            }

            val timingLineIdx = lines.indexOfFirst { TIMESTAMP_LINE_REGEX.matches(it.trim()) }
            if (timingLineIdx < 0) continue

            val match = TIMESTAMP_LINE_REGEX.matchEntire(lines[timingLineIdx].trim()) ?: continue
            val startMs = parseTimestampMs(match.groupValues[1]) ?: continue
            val endMs = parseTimestampMs(match.groupValues[2]) ?: continue
            if (endMs <= startMs) continue

            val explicitIndex = if (timingLineIdx > 0) {
                lines[timingLineIdx - 1].trim().takeIf { NUMERIC_INDEX_REGEX.matches(it) }?.toIntOrNull()
            } else {
                null
            }

            val textLines = lines
                .drop(timingLineIdx + 1)
                .map { stripTagsAndEntities(it).trim() }
                .filter { it.isNotEmpty() }

            if (textLines.isEmpty()) continue

            val cleanedText = textLines.joinToString("\n")
            cues += SubtitleCue(
                index = explicitIndex ?: autoIndex,
                startMs = startMs,
                endMs = endMs,
                text = cleanedText,
            )
            autoIndex++
        }

        return cues.sortedWith(compareBy<SubtitleCue> { it.startMs }.thenBy { it.endMs }.thenBy { it.index })
    }

    fun activeCueAt(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? =
        cues.firstOrNull { cue -> positionMs >= cue.startMs && positionMs < cue.endMs }

    fun estimateCueRect(
        cue: SubtitleCue,
        yBottomNorm: Float,
        maxWidthNorm: Float = 0.76f,
    ): NormalizedRect {
        val width = maxWidthNorm.coerceIn(0.14f, 0.96f)
        val canvasWidth = SafeZoneProfiles.EXPORT_WIDTH.toFloat()
        val canvasHeight = SafeZoneProfiles.EXPORT_HEIGHT.toFloat()
        val charsPerLine = maxOf(6, floor((width * canvasWidth) / (DEFAULT_FONT_SIZE_PX * AVG_CHAR_WIDTH_FACTOR)).toInt())

        val lineCount = cue.text
            .split('\n')
            .sumOf { line ->
                val trimmedLen = line.trim().length
                if (trimmedLen == 0) 1 else ceil(trimmedLen.toFloat() / charsPerLine.toFloat()).toInt()
            }
            .coerceAtLeast(1)

        val height = ((lineCount * DEFAULT_FONT_SIZE_PX * DEFAULT_LINE_HEIGHT_FACTOR + DEFAULT_BACKDROP_PAD_PX) / canvasHeight)
            .coerceIn(MIN_CUE_HEIGHT_NORM, MAX_CUE_HEIGHT_NORM)

        val bottom = yBottomNorm.coerceIn(height, 1f)
        val top = (bottom - height).coerceAtLeast(0f)
        val left = ((1f - width) / 2f).coerceIn(0f, 1f - width)

        return NormalizedRect(
            left = left,
            top = top,
            right = left + width,
            bottom = bottom,
        )
    }

    fun scanCues(
        cues: List<SubtitleCue>,
        yBottomNorm: Float,
        profile: SafeZoneProfile,
        showFeed45: Boolean,
        showGrid34: Boolean,
        showDeviceCrop: Boolean,
    ): List<CueAuditResult> {
        if (cues.isEmpty()) return emptyList()

        val safeLeft = maxOf(
            profile.safeRect.left,
            profile.leftMarginRight,
            if (showDeviceCrop) SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN else 0f,
        )
        val safeRight = minOf(
            profile.safeRect.right,
            profile.rightDangerLeft,
            if (showDeviceCrop) 1f - SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN else 1f,
        )
        val availW = (safeRight - safeLeft).coerceAtLeast(0.14f)
        val maxCueWidth = minOf(0.76f, availW)

        return cues.map { cue ->
            val rawRect = estimateCueRect(cue, yBottomNorm, maxWidthNorm = maxCueWidth)
            // Keep realistic horizontal centering when safe, otherwise clamp inside horizontal safe band
            // so vertical subtitle scanning evaluates vertical safe-zone clearance accurately.
            val clampedLeft = rawRect.left.coerceIn(safeLeft, (safeRight - rawRect.width).coerceAtLeast(safeLeft))
            val rect = NormalizedRect(
                left = clampedLeft,
                top = rawRect.top,
                right = clampedLeft + rawRect.width,
                bottom = rawRect.bottom,
            )
            val box = PlacementTestBox(
                id = "cue_${cue.index}",
                kind = PlacementBoxKind.CAPTION_BLOCK,
                rect = rect,
                customText = cue.text,
            )
            val collision = CollisionEngine.evaluate(
                box = box,
                profile = profile,
                showFeed45Guide = showFeed45,
                showGrid34Guide = showGrid34,
                showDeviceCrop = showDeviceCrop,
            )
            CueAuditResult(cue = cue, rect = rect, collision = collision)
        }
    }

    fun computeSafeYBottom(
        cues: List<SubtitleCue>,
        currentYBottom: Float,
        profile: SafeZoneProfile,
        showFeed45: Boolean = false,
        showGrid34: Boolean = false,
        showDeviceCrop: Boolean = false,
    ): Float {
        var minTop = maxOf(profile.safeRect.top, profile.topDangerBottom)
        var maxBottom = minOf(profile.safeRect.bottom, profile.bottomDangerTop)

        if (showFeed45) {
            minTop = maxOf(minTop, SafeZoneProfiles.FEED_4_5_RECT.top)
            maxBottom = minOf(maxBottom, SafeZoneProfiles.FEED_4_5_RECT.bottom)
        }
        if (showGrid34) {
            minTop = maxOf(minTop, SafeZoneProfiles.GRID_3_4_RECT.top)
            maxBottom = minOf(maxBottom, SafeZoneProfiles.GRID_3_4_RECT.bottom)
        }
        if (showDeviceCrop && minTop < SafeZoneProfiles.DEVICE_CUTOUT_RECT.bottom) {
            minTop = SafeZoneProfiles.DEVICE_CUTOUT_RECT.bottom
        }

        val safeLeft = maxOf(
            profile.safeRect.left,
            profile.leftMarginRight,
            if (showDeviceCrop) SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN else 0f,
        )
        val safeRight = minOf(
            profile.safeRect.right,
            profile.rightDangerLeft,
            if (showDeviceCrop) 1f - SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN else 1f,
        )
        val maxCueWidth = minOf(0.76f, (safeRight - safeLeft).coerceAtLeast(0.14f))
        val tallestHeight = cues.maxOfOrNull { cue ->
            estimateCueRect(cue, currentYBottom, maxWidthNorm = maxCueWidth).height
        } ?: MIN_CUE_HEIGHT_NORM

        val minSafeBottom = (minTop + tallestHeight).coerceAtMost(maxBottom)
        return currentYBottom.coerceIn(minSafeBottom, maxBottom)
    }

    private fun parseTimestampMs(rawTs: String): Long? {
        val m = TIMESTAMP_PARTS_REGEX.matchEntire(rawTs.trim()) ?: return null
        val hours = m.groupValues[1].toLongOrNull() ?: 0L
        val minutes = m.groupValues[2].toLongOrNull() ?: return null
        val seconds = m.groupValues[3].toLongOrNull() ?: return null
        val millisRaw = m.groupValues[4].padEnd(3, '0').take(3)
        val millis = millisRaw.toLongOrNull() ?: return null
        if (minutes >= 60L || seconds >= 60L) return null
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun stripTagsAndEntities(line: String): String = line
        .replace(ASS_TAG_REGEX, "")
        .replace(HTML_TAG_REGEX, "")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&amp;", "&")
}
