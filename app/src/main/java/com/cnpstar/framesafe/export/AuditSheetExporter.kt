package com.cnpstar.framesafe.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.annotation.VisibleForTesting
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.model.SafeZoneProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin + Android Canvas 2x2 Client Audit Contact Sheet PNG generator (1080x2040).
 * - For videos: renders 4 critical timestamps (0.0s, 1.5s, 3.0s, End CTA or user-selected).
 * - For images/sample: compares all 4 platform safe-zone profiles side by side.
 * Extracts & recycles one scaled cell bitmap at a time on Dispatchers.IO (OOM-safe).
 */
class AuditSheetExporter(
    private val context: Context,
    private val pngRepository: PngExportRepository,
) {

    suspend fun exportAuditSheet(
        source: ExportSource,
        config: ExportOverlayConfig,
        timestampsMs: List<Long>,
    ): ExportResult = withContext(Dispatchers.IO) {
        val sheetBitmap = renderAuditSheetBitmap(source, config, timestampsMs)
        try {
            val slug = config.customProfileSlug ?: config.profile.mode.fileSlug
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "framesafe_${slug}_audit_2x2_$timestamp.png"

            val shareUri = pngRepository.writeShareCacheBitmap(
                sheetBitmap,
                fileName,
                ExportFormat.AUDIT_SHEET_2X2_PNG,
            )
            val galleryUri = pngRepository.writeMediaStoreImage(
                sheetBitmap,
                fileName,
                ExportFormat.AUDIT_SHEET_2X2_PNG,
            ) ?: throw IllegalStateException("Failed to write 2x2 Audit Sheet to Pictures/FrameSafe")

            ExportResult(
                fileName = fileName,
                mimeType = ExportFormat.AUDIT_SHEET_2X2_PNG.mimeType,
                destination = ExportDestination.PICTURES_FRAMESAFE,
                galleryUri = galleryUri,
                shareUri = shareUri,
                format = ExportFormat.AUDIT_SHEET_2X2_PNG,
            )
        } finally {
            sheetBitmap.recycle()
        }
    }

    @VisibleForTesting
    internal fun renderAuditSheetBitmap(
        source: ExportSource,
        config: ExportOverlayConfig,
        timestampsMs: List<Long>,
    ): Bitmap {
        val sheetW = 1080
        val sheetH = 2040
        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.parseColor("#0B0C0E"))

        val mono = pngRepository.loadMonoTypeface()
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 229, 176)
            textSize = 30f
            typeface = mono
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(155, 163, 176)
            textSize = 22f
            typeface = mono
        }

        val platformName = (config.customProfileLabel ?: context.getString(config.profile.mode.fullNameRes))
            .uppercase(Locale.getDefault())
        val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        canvas.drawText(context.getString(R.string.audit_sheet_header), 36f, 62f, headerTitlePaint)
        canvas.drawText("$platformName  •  $dateText", 36f, 98f, metaPaint)

        val cellW = 492
        val cellH = 875
        val gutter = 24
        val startX = 36
        val startY = 128

        val cellConfigs = if (source is ExportSource.VideoFrame) {
            val safeTs = (0 until 4).map { idx -> timestampsMs.getOrElse(idx) { idx * 1500L } }
            safeTs.map { ts ->
                Triple(
                    ExportSource.VideoFrame(source.uri, ts, source.fillViewport),
                    config,
                    formatMs(ts),
                )
            }
        } else {
            val platforms = listOf(
                SafeZoneProfiles.tiktokOrganic,
                SafeZoneProfiles.tiktokAd,
                SafeZoneProfiles.instagramReels,
                SafeZoneProfiles.youtubeShorts,
            )
            platforms.map { profile ->
                Triple(
                    source,
                    config.copy(profile = profile, showDangerHeatmap = false),
                    context.getString(profile.mode.shortLabelRes).uppercase(Locale.getDefault()),
                )
            }
        }

        cellConfigs.forEachIndexed { idx, (cellSource, cellConfig, badgeLabel) ->
            val col = idx % 2
            val row = idx / 2
            val left = startX + col * (cellW + gutter)
            val top = startY + row * (cellH + gutter)

            val cellBitmap = Bitmap.createBitmap(cellW, cellH, Bitmap.Config.ARGB_8888)
            try {
                val cellCanvas = Canvas(cellBitmap)
                cellCanvas.drawColor(Color.parseColor("#14161A"))
                drawCellMedia(cellCanvas, cellSource, cellW, cellH)
                pngRepository.renderOverlayOnCanvas(
                    canvas = cellCanvas,
                    w = cellW.toFloat(),
                    h = cellH.toFloat(),
                    config = cellConfig,
                    drawWatermark = false,
                )
                pngRepository.drawTagPill(
                    canvas = cellCanvas,
                    text = badgeLabel,
                    x = 14f,
                    y = 14f,
                    bgColor = Color.argb(220, 11, 12, 14),
                    textColor = Color.rgb(0, 229, 176),
                    monoTypeface = mono,
                    textSizePx = 20f,
                    padH = 12f,
                    padV = 7f,
                )

                val dest = RectF(left.toFloat(), top.toFloat(), (left + cellW).toFloat(), (top + cellH).toFloat())
                canvas.drawBitmap(cellBitmap, null, dest, null)

                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = Color.rgb(45, 50, 62)
                }
                canvas.drawRect(dest, border)
            } finally {
                cellBitmap.recycle()
            }
        }

        canvas.drawText(
            context.getString(R.string.audit_sheet_footer),
            36f,
            sheetH - 42f,
            metaPaint,
        )

        return sheet
    }

    private fun drawCellMedia(canvas: Canvas, source: ExportSource, cellW: Int, cellH: Int) {
        val raw = when (source) {
            ExportSource.TransparentOnly -> null
            ExportSource.SampleDrawable -> pngRepository.decodeSampleBitmapBounded(cellW, cellH)
            is ExportSource.Photo -> pngRepository.decodePhotoBitmapBounded(source.uri, cellW, cellH)
            is ExportSource.VideoFrame -> pngRepository.extractVideoFrameScaled(source.uri, source.positionMs, cellW, cellH)
        } ?: return
        try {
            val fill = when (source) {
                is ExportSource.Photo -> source.fillViewport
                is ExportSource.VideoFrame -> source.fillViewport
                else -> true
            }
            pngRepository.drawMediaBitmap(canvas, raw, cellW, cellH, fillViewport = fill)
        } finally {
            raw.recycle()
        }
    }

    private fun formatMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val tenths = (safe % 1000L) / 100L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d.%d", min, sec, tenths)
    }
}
