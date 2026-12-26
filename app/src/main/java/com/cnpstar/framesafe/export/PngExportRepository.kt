package com.cnpstar.framesafe.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.VisibleForTesting
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.cnpstar.framesafe.BuildConfig
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.model.ChromeElementKind
import com.cnpstar.framesafe.model.CollisionEngine
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlacementBoxKind
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed interface ExportSource {
    data object TransparentOnly : ExportSource
    data object SampleDrawable : ExportSource
    data class Photo(val uri: Uri, val fillViewport: Boolean) : ExportSource
    data class VideoFrame(val uri: Uri, val positionMs: Long, val fillViewport: Boolean) : ExportSource
}

data class ExportOverlayConfig(
    val profile: SafeZoneProfile,
    val showUiSimulation: Boolean,
    val visualMode: OverlayVisualMode,
    val showFeed45Guide: Boolean,
    val showGrid34Guide: Boolean,
    val showCenterAxis: Boolean,
    val showRuleOfThirds: Boolean = false,
    val showSplit5050: Boolean = false,
    val showDeviceCrop: Boolean = false,
    val showDangerHeatmap: Boolean = false,
    val placementBoxes: List<PlacementTestBox> = emptyList(),
    val customProfileSlug: String? = null,
    val customProfileLabel: String? = null,
)

data class ExportResult(
    val fileName: String,
    val mimeType: String,
    val destination: ExportDestination,
    val galleryUri: Uri,
    val shareUri: Uri,
    val format: ExportFormat,
)

class FrameCaptureException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Pure Kotlin + Android Canvas + MediaMetadataRetriever + MediaStore multi-format export engine.
 * Supports 1080x1920 transparent PNG / WebP, vector SVG, marked-frame PNG / JPEG
 * (with optional Before/After split), and reusable overlay rendering for Audit Sheets & ZIP packs.
 * Zero NDK, zero FFmpeg, zero broad storage permissions.
 */
class PngExportRepository(private val context: Context) {

    suspend fun exportAsset(
        source: ExportSource,
        config: ExportOverlayConfig,
        format: ExportFormat,
        beforeAfterSplit: Boolean = false,
    ): ExportResult = withContext(Dispatchers.IO) {
        val slug = config.customProfileSlug ?: config.profile.mode.fileSlug
        val fileName = buildStandardFileName(slug, format)

        if (format == ExportFormat.TEMPLATE_SVG) {
            val svgContent = generateSvgContent(config)
            val bytes = svgContent.toByteArray(Charsets.UTF_8)
            val shareUri = writeShareCacheBytes(bytes, fileName)
            val galleryUri = writeMediaStoreDownload(bytes, fileName, format.mimeType)
                ?: throw IllegalStateException("Failed to write SVG to Downloads/FrameSafe")

            return@withContext ExportResult(
                fileName = fileName,
                mimeType = format.mimeType,
                destination = ExportDestination.DOWNLOADS_FRAMESAFE,
                galleryUri = galleryUri,
                shareUri = shareUri,
                format = format,
            )
        }

        val effectiveSource = if (format.isTemplate) ExportSource.TransparentOnly else source
        val outputBitmap = renderExportBitmap(
            source = effectiveSource,
            config = config,
            beforeAfterSplit = !format.isTemplate && beforeAfterSplit,
        )

        try {
            val shareUri = writeShareCacheBitmap(outputBitmap, fileName, format)
            val galleryUri = writeMediaStoreImage(outputBitmap, fileName, format)
                ?: throw IllegalStateException("Failed to write image to Pictures/FrameSafe")

            ExportResult(
                fileName = fileName,
                mimeType = format.mimeType,
                destination = ExportDestination.PICTURES_FRAMESAFE,
                galleryUri = galleryUri,
                shareUri = shareUri,
                format = format,
            )
        } finally {
            outputBitmap.recycle()
        }
    }

    @VisibleForTesting
    internal fun renderTransparentTemplateBitmap(config: ExportOverlayConfig): Bitmap =
        renderExportBitmap(ExportSource.TransparentOnly, config, beforeAfterSplit = false)

    @VisibleForTesting
    internal fun renderMarkedFrameBitmap(
        source: ExportSource,
        config: ExportOverlayConfig,
        beforeAfterSplit: Boolean,
    ): Bitmap = renderExportBitmap(source, config, beforeAfterSplit = beforeAfterSplit)

    @VisibleForTesting
    internal fun generateSvgContent(config: ExportOverlayConfig): String {
        val profile = config.profile
        val safeW = profile.safeRect.pixelWidth()
        val safeH = profile.safeRect.pixelHeight()
        val labelRes = if (profile.mode == PlatformMode.COMMON_ALL) {
            R.string.label_common_safe_zone
        } else {
            R.string.label_safe_zone_box
        }
        val platformName = (config.customProfileLabel ?: context.getString(profile.mode.fullNameRes))
            .uppercase(Locale.getDefault())
        val labels = SvgOverlayLabels(
            safeLabel = context.getString(labelRes, safeW, safeH),
            watermarkLabel = context.getString(R.string.label_canvas_watermark, platformName),
            feed45Label = context.getString(R.string.label_feed_4_5),
            grid34Label = context.getString(R.string.label_grid_3_4),
            sponsoredCtaLabel = context.getString(R.string.label_sponsored_cta),
        )
        return SvgTemplateGenerator.generate(config, labels)
    }

    private fun renderExportBitmap(
        source: ExportSource,
        config: ExportOverlayConfig,
        beforeAfterSplit: Boolean,
    ): Bitmap {
        val width = SafeZoneProfiles.EXPORT_WIDTH
        val height = SafeZoneProfiles.EXPORT_HEIGHT
        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        try {
            val canvas = Canvas(outputBitmap)

            when (source) {
                ExportSource.TransparentOnly -> {
                    canvas.drawColor(Color.TRANSPARENT)
                }

                ExportSource.SampleDrawable -> {
                    canvas.drawColor(Color.parseColor("#0B0C0E"))
                    val sampleBitmap = decodeSampleBitmapBounded(width, height)
                        ?: throw FrameCaptureException("Failed to decode sample scene")
                    try {
                        drawMediaBitmap(canvas, sampleBitmap, width, height, fillViewport = true)
                    } finally {
                        sampleBitmap.recycle()
                    }
                }

                is ExportSource.Photo -> {
                    canvas.drawColor(Color.parseColor("#0B0C0E"))
                    val photoBitmap = decodePhotoBitmapBounded(source.uri, width, height)
                        ?: throw FrameCaptureException("Failed to decode selected photo")
                    try {
                        drawMediaBitmap(canvas, photoBitmap, width, height, source.fillViewport)
                    } finally {
                        photoBitmap.recycle()
                    }
                }

                is ExportSource.VideoFrame -> {
                    canvas.drawColor(Color.parseColor("#0B0C0E"))
                    val frameBitmap = extractVideoFrameScaled(source.uri, source.positionMs, width, height)
                        ?: throw FrameCaptureException("Failed to extract video frame")
                    try {
                        drawMediaBitmap(canvas, frameBitmap, width, height, source.fillViewport)
                    } finally {
                        frameBitmap.recycle()
                    }
                }
            }

            if (beforeAfterSplit) {
                val splitX = width / 2f
                canvas.save()
                canvas.clipRect(splitX, 0f, width.toFloat(), height.toFloat())
                renderOverlayOnCanvas(canvas, width.toFloat(), height.toFloat(), config, drawWatermark = true)
                canvas.restore()

                drawBeforeAfterDivider(canvas, width.toFloat(), height.toFloat(), splitX)
            } else {
                renderOverlayOnCanvas(canvas, width.toFloat(), height.toFloat(), config, drawWatermark = true)
            }

            return outputBitmap
        } catch (t: Throwable) {
            outputBitmap.recycle()
            throw t
        }
    }

    private fun drawBeforeAfterDivider(
        canvas: Canvas,
        w: Float,
        h: Float,
        splitX: Float,
    ) {
        val monoTypeface = loadMonoTypeface()
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 11, 12, 14)
            strokeWidth = 10f
            style = Paint.Style.STROKE
        }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 229, 176)
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(splitX, 0f, splitX, h, halo)
        canvas.drawLine(splitX, 0f, splitX, h, divider)

        val beforeLabel = context.getString(R.string.label_split_before).uppercase(Locale.getDefault())
        val afterLabel = context.getString(R.string.label_split_after).uppercase(Locale.getDefault())
        val textSize = 24f

        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = monoTypeface
        }
        val beforePillW = measurePaint.measureText(beforeLabel) + TAG_PILL_PAD_H * 2
        val labelY = h - 96f

        drawTagPill(
            canvas = canvas,
            text = beforeLabel,
            x = (splitX - beforePillW - 20f).coerceAtLeast(20f),
            y = labelY,
            bgColor = Color.argb(215, 11, 12, 14),
            textColor = Color.rgb(244, 246, 249),
            monoTypeface = monoTypeface,
            textSizePx = textSize,
        )
        drawTagPill(
            canvas = canvas,
            text = afterLabel,
            x = (splitX + 20f).coerceAtMost(w - 20f),
            y = labelY,
            bgColor = Color.argb(215, 11, 12, 14),
            textColor = Color.rgb(0, 229, 176),
            monoTypeface = monoTypeface,
            textSizePx = textSize,
        )
    }

    internal fun decodeSampleBitmapBounded(maxW: Int, maxH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_creator_9x16_1797794478880, bounds)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxW, maxH)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_creator_9x16_1797794478880, decodeOpts)
    }

    internal fun decodePhotoBitmapBounded(uri: Uri, maxW: Int, maxH: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    val scale = min(1f, min(maxW.toFloat() / srcW, maxH.toFloat() / srcH))
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (srcW * scale).roundToInt().coerceAtLeast(1),
                            (srcH * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxW, maxH)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * OOM-safe video frame extraction on Dispatchers.IO.
     * Uses getScaledFrameAtTime(..., maxW, maxH) on API 27+ and safe scale fallback on API 24-26.
     */
    internal fun extractVideoFrameScaled(
        uri: Uri,
        positionMs: Long,
        maxW: Int,
        maxH: Int,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val timeUs = (positionMs.coerceAtLeast(0L)) * 1000L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    maxW,
                    maxH,
                ) ?: retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    maxW,
                    maxH,
                )
            } else {
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (frame != null && (frame.width > maxW || frame.height > maxH)) {
                    val scale = min(maxW.toFloat() / frame.width, maxH.toFloat() / frame.height)
                    val scaled = Bitmap.createScaledBitmap(
                        frame,
                        (frame.width * scale).roundToInt().coerceAtLeast(1),
                        (frame.height * scale).roundToInt().coerceAtLeast(1),
                        true,
                    )
                    if (scaled !== frame) frame.recycle()
                    scaled
                } else {
                    frame
                }
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    internal fun drawMediaBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        canvasW: Int,
        canvasH: Int,
        fillViewport: Boolean,
    ) {
        val srcW = bitmap.width.toFloat().coerceAtLeast(1f)
        val srcH = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = if (fillViewport) {
            max(canvasW / srcW, canvasH / srcH)
        } else {
            min(canvasW / srcW, canvasH / srcH)
        }
        val dstW = srcW * scale
        val dstH = srcH * scale
        val left = (canvasW - dstW) / 2f
        val top = (canvasH - dstH) / 2f
        val destRect = RectF(left, top, left + dstW, top + dstH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, destRect, paint)
    }

    internal fun renderOverlayOnCanvas(
        canvas: Canvas,
        w: Float,
        h: Float,
        config: ExportOverlayConfig,
        drawWatermark: Boolean = true,
    ) {
        val scaleFactor = (w / SafeZoneProfiles.EXPORT_WIDTH.toFloat()).coerceIn(0.35f, 1.5f)
        val profile = config.profile
        val isOutlineOnly = config.visualMode == OverlayVisualMode.OUTLINE_ONLY
        val isHighContrast = config.visualMode == OverlayVisualMode.HIGH_CONTRAST
        val monoTypeface = loadMonoTypeface()

        val dangerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(if (isHighContrast) 115 else 72, 255, 77, 109)
        }
        val dangerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (isHighContrast) 4f else 2.5f) * scaleFactor
            color = Color.argb(if (isHighContrast) 235 else 175, 255, 77, 109)
            pathEffect = DashPathEffect(floatArrayOf(14f * scaleFactor, 10f * scaleFactor), 0f)
        }

        if (config.showDangerHeatmap) {
            val heatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(44, 255, 77, 109)
            }
            SafeZoneProfiles.individualProfiles.forEach { p ->
                canvas.drawRect(0f, 0f, w, p.topDangerBottom * h, heatPaint)
                canvas.drawRect(0f, p.bottomDangerTop * h, w, h, heatPaint)
                canvas.drawRect(p.rightDangerLeft * w, p.rightColumnTop * h, w, p.rightColumnBottom * h, heatPaint)
                canvas.drawRect(0f, p.topDangerBottom * h, p.leftMarginRight * w, p.bottomDangerTop * h, heatPaint)
            }
        } else {
            val topRect = RectF(0f, 0f, w, profile.topDangerBottom * h)
            val bottomRect = RectF(0f, profile.bottomDangerTop * h, w, h)
            val rightRect = RectF(
                profile.rightDangerLeft * w,
                profile.rightColumnTop * h,
                w,
                profile.rightColumnBottom * h,
            )
            val leftRect = RectF(
                0f,
                profile.topDangerBottom * h,
                profile.leftMarginRight * w,
                profile.bottomDangerTop * h,
            )

            if (!isOutlineOnly) {
                canvas.drawRect(topRect, dangerFillPaint)
                canvas.drawRect(bottomRect, dangerFillPaint)
                canvas.drawRect(rightRect, dangerFillPaint)
                canvas.drawRect(leftRect, dangerFillPaint)
            } else {
                canvas.drawLine(0f, topRect.bottom, w, topRect.bottom, dangerBorderPaint)
                canvas.drawLine(0f, bottomRect.top, w, bottomRect.top, dangerBorderPaint)
                canvas.drawRect(rightRect, dangerBorderPaint)
            }
        }

        if (config.showUiSimulation && profile.chromeElements.isNotEmpty()) {
            val chromeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(if (isHighContrast) 135 else 88, 244, 246, 249)
            }
            val chromeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * scaleFactor
                color = Color.argb(if (isHighContrast) 210 else 145, 255, 255, 255)
            }
            val ctaFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(if (isHighContrast) 185 else 130, 255, 77, 109)
            }

            profile.chromeElements.forEach { elem ->
                val r = RectF(elem.rect.left * w, elem.rect.top * h, elem.rect.right * w, elem.rect.bottom * h)
                when (elem.kind) {
                    ChromeElementKind.ACTION_CIRCLE,
                    ChromeElementKind.AVATAR_CIRCLE,
                    ChromeElementKind.AUDIO_DISC,
                    ChromeElementKind.TOP_ICON_CIRCLE,
                    -> {
                        val radius = min(r.width(), r.height()) / 2f
                        canvas.drawCircle(r.centerX(), r.centerY(), radius, chromeFill)
                        canvas.drawCircle(r.centerX(), r.centerY(), radius, chromeStroke)
                    }

                    ChromeElementKind.CTA_BANNER -> {
                        canvas.drawRoundRect(r, 20f * scaleFactor, 20f * scaleFactor, ctaFill)
                        canvas.drawRoundRect(r, 20f * scaleFactor, 20f * scaleFactor, chromeStroke)
                        if (scaleFactor >= 0.7f) {
                            val ctaLabel = context.getString(R.string.label_sponsored_cta)
                            val ctaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.WHITE
                                textSize = 26f * scaleFactor
                                typeface = monoTypeface
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.drawText(ctaLabel, r.centerX(), r.centerY() + 9f * scaleFactor, ctaTextPaint)
                        }
                    }

                    ChromeElementKind.TOP_PILL,
                    ChromeElementKind.SUBSCRIBE_PILL,
                    ChromeElementKind.CAPTION_LINE,
                    -> {
                        val corner = r.height() / 2f
                        canvas.drawRoundRect(r, corner, corner, chromeFill)
                    }
                }
            }
        }

        if (config.showRuleOfThirds) {
            val thirdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * scaleFactor
                color = Color.argb(120, 255, 255, 255)
                pathEffect = DashPathEffect(floatArrayOf(10f * scaleFactor, 10f * scaleFactor), 0f)
            }
            canvas.drawLine(w / 3f, 0f, w / 3f, h, thirdPaint)
            canvas.drawLine(2f * w / 3f, 0f, 2f * w / 3f, h, thirdPaint)
            canvas.drawLine(0f, h / 3f, w, h / 3f, thirdPaint)
            canvas.drawLine(0f, 2f * h / 3f, w, 2f * h / 3f, thirdPaint)
        }

        if (config.showSplit5050) {
            val splitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * scaleFactor
                color = Color.argb(230, 125, 211, 252)
                pathEffect = DashPathEffect(floatArrayOf(16f * scaleFactor, 12f * scaleFactor), 0f)
            }
            canvas.drawLine(0f, h / 2f, w, h / 2f, splitPaint)
        }

        if (config.showDeviceCrop) {
            val sideX = SafeZoneProfiles.DEVICE_20_9_SIDE_MARGIN * w
            val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f * scaleFactor
                color = Color.argb(165, 244, 246, 249)
                pathEffect = DashPathEffect(floatArrayOf(10f * scaleFactor, 10f * scaleFactor), 0f)
            }
            canvas.drawLine(sideX, 0f, sideX, h, cropPaint)
            canvas.drawLine(w - sideX, 0f, w - sideX, h, cropPaint)
            val c = SafeZoneProfiles.DEVICE_CUTOUT_RECT
            val cr = RectF(c.left * w, c.top * h, c.right * w, c.bottom * h)
            val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * scaleFactor
                color = Color.argb(220, 255, 77, 109)
                pathEffect = DashPathEffect(floatArrayOf(8f * scaleFactor, 8f * scaleFactor), 0f)
            }
            canvas.drawRoundRect(cr, cr.height() / 2f, cr.height() / 2f, cutoutPaint)
        }

        if (config.showFeed45Guide) {
            drawCropGuide(
                canvas = canvas,
                rect = RectF(
                    SafeZoneProfiles.FEED_4_5_RECT.left * w,
                    SafeZoneProfiles.FEED_4_5_RECT.top * h,
                    SafeZoneProfiles.FEED_4_5_RECT.right * w,
                    SafeZoneProfiles.FEED_4_5_RECT.bottom * h,
                ),
                label = context.getString(R.string.label_feed_4_5),
                monoTypeface = monoTypeface,
                isHighContrast = isHighContrast,
                labelOnRight = false,
                scaleFactor = scaleFactor,
            )
        }

        if (config.showGrid34Guide) {
            drawCropGuide(
                canvas = canvas,
                rect = RectF(
                    SafeZoneProfiles.GRID_3_4_RECT.left * w,
                    SafeZoneProfiles.GRID_3_4_RECT.top * h,
                    SafeZoneProfiles.GRID_3_4_RECT.right * w,
                    SafeZoneProfiles.GRID_3_4_RECT.bottom * h,
                ),
                label = context.getString(R.string.label_grid_3_4),
                monoTypeface = monoTypeface,
                isHighContrast = isHighContrast,
                labelOnRight = true,
                scaleFactor = scaleFactor,
            )
        }

        if (config.showCenterAxis) {
            val centerX = w / 2f
            if (isHighContrast) {
                val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 7f * scaleFactor
                    color = Color.argb(190, 11, 12, 14)
                }
                canvas.drawLine(centerX, 0f, centerX, h, haloPaint)
            }
            val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (if (isHighContrast) 3.5f else 2.5f) * scaleFactor
                color = Color.argb(235, 125, 211, 252)
                pathEffect = DashPathEffect(floatArrayOf(18f * scaleFactor, 12f * scaleFactor), 0f)
            }
            canvas.drawLine(centerX, 0f, centerX, h, axisPaint)
        }

        val safeRect = RectF(
            profile.safeRect.left * w,
            profile.safeRect.top * h,
            profile.safeRect.right * w,
            profile.safeRect.bottom * h,
        )

        if (isHighContrast) {
            val outerHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f * scaleFactor
                color = Color.argb(215, 11, 12, 14)
            }
            canvas.drawRect(safeRect, outerHalo)
        }

        val safeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (isHighContrast) 5.5f else 4f) * scaleFactor
            color = Color.rgb(0, 229, 176)
        }
        canvas.drawRect(safeRect, safeBorderPaint)

        val bracketLen = 44f * scaleFactor
        val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (isHighContrast) 9f else 7.5f) * scaleFactor
            strokeCap = Paint.Cap.SQUARE
            color = Color.rgb(0, 229, 176)
        }
        canvas.drawLine(safeRect.left, safeRect.top, safeRect.left + bracketLen, safeRect.top, bracketPaint)
        canvas.drawLine(safeRect.left, safeRect.top, safeRect.left, safeRect.top + bracketLen, bracketPaint)
        canvas.drawLine(safeRect.right - bracketLen, safeRect.top, safeRect.right, safeRect.top, bracketPaint)
        canvas.drawLine(safeRect.right, safeRect.top, safeRect.right, safeRect.top + bracketLen, bracketPaint)
        canvas.drawLine(safeRect.left, safeRect.bottom - bracketLen, safeRect.left, safeRect.bottom, bracketPaint)
        canvas.drawLine(safeRect.left, safeRect.bottom, safeRect.left + bracketLen, safeRect.bottom, bracketPaint)
        canvas.drawLine(safeRect.right - bracketLen, safeRect.bottom, safeRect.right, safeRect.bottom, bracketPaint)
        canvas.drawLine(safeRect.right, safeRect.bottom - bracketLen, safeRect.right, safeRect.bottom, bracketPaint)

        // Draw active Placement Test Boxes (for Marked Frame & 2x2 Audit Sheet exports)
        if (config.placementBoxes.isNotEmpty()) {
            config.placementBoxes.forEach { box ->
                val result = CollisionEngine.evaluate(
                    box = box,
                    profile = profile,
                    showFeed45Guide = config.showFeed45Guide,
                    showGrid34Guide = config.showGrid34Guide,
                    showDeviceCrop = config.showDeviceCrop,
                )
                val accent = if (result.isSafe) Color.rgb(0, 229, 176) else Color.rgb(255, 77, 109)
                val br = RectF(box.rect.left * w, box.rect.top * h, box.rect.right * w, box.rect.bottom * h)
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = if (result.isSafe) Color.argb(46, 0, 229, 176) else Color.argb(68, 255, 77, 109)
                }
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4f * scaleFactor
                    color = accent
                }
                canvas.drawRoundRect(br, 10f * scaleFactor, 10f * scaleFactor, fill)
                canvas.drawRoundRect(br, 10f * scaleFactor, 10f * scaleFactor, stroke)

                val kindLabel = when (box.kind) {
                    PlacementBoxKind.HOOK_TITLE -> context.getString(R.string.box_hook_sample)
                    PlacementBoxKind.CAPTION_BLOCK -> context.getString(R.string.box_caption_sample)
                    PlacementBoxKind.BRAND_LOGO -> context.getString(R.string.box_logo_sample)
                }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 24f * scaleFactor
                    typeface = monoTypeface
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(kindLabel, br.centerX(), br.centerY() + 8f * scaleFactor, tp)
            }
        }

        if (drawWatermark) {
            val safeW = profile.safeRect.pixelWidth()
            val safeH = profile.safeRect.pixelHeight()
            val labelRes = if (profile.mode == PlatformMode.COMMON_ALL) {
                R.string.label_common_safe_zone
            } else {
                R.string.label_safe_zone_box
            }
            val safeLabel = context.getString(labelRes, safeW, safeH)
            drawTagPill(
                canvas = canvas,
                text = safeLabel,
                x = safeRect.left + 16f * scaleFactor,
                y = safeRect.top + 18f * scaleFactor,
                bgColor = Color.argb(215, 11, 12, 14),
                textColor = Color.rgb(0, 229, 176),
                monoTypeface = monoTypeface,
                textSizePx = 24f * scaleFactor,
                padH = TAG_PILL_PAD_H * scaleFactor,
                padV = TAG_PILL_PAD_V * scaleFactor,
            )

            val platformName = (config.customProfileLabel ?: context.getString(profile.mode.fullNameRes))
                .uppercase(Locale.getDefault())
            val specText = context.getString(R.string.label_canvas_watermark, platformName)
            drawTagPill(
                canvas = canvas,
                text = specText,
                x = 24f * scaleFactor,
                y = 24f * scaleFactor,
                bgColor = Color.argb(195, 11, 12, 14),
                textColor = Color.rgb(244, 246, 249),
                monoTypeface = monoTypeface,
                textSizePx = 22f * scaleFactor,
                padH = TAG_PILL_PAD_H * scaleFactor,
                padV = TAG_PILL_PAD_V * scaleFactor,
            )
        }
    }

    internal fun loadMonoTypeface(): Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono)
    }.getOrNull() ?: Typeface.MONOSPACE

    private fun drawCropGuide(
        canvas: Canvas,
        rect: RectF,
        label: String,
        monoTypeface: Typeface,
        isHighContrast: Boolean,
        labelOnRight: Boolean,
        scaleFactor: Float,
    ) {
        if (isHighContrast) {
            val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 7f * scaleFactor
                color = Color.argb(190, 11, 12, 14)
            }
            canvas.drawLine(rect.left, rect.top, rect.right, rect.top, halo)
            canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, halo)
        }

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (isHighContrast) 4f else 3f) * scaleFactor
            color = Color.rgb(255, 183, 3)
            pathEffect = DashPathEffect(floatArrayOf(22f * scaleFactor, 14f * scaleFactor), 0f)
        }
        canvas.drawLine(rect.left, rect.top, rect.right, rect.top, stroke)
        canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, stroke)

        if (scaleFactor < 0.65f) return

        val textSizePx = 22f * scaleFactor
        val padH = TAG_PILL_PAD_H * scaleFactor
        val padV = TAG_PILL_PAD_V * scaleFactor
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = monoTypeface
        }
        val pillW = measurePaint.measureText(label) + padH * 2
        val xPos = if (labelOnRight) {
            (rect.right - pillW - 20f * scaleFactor).coerceAtLeast(20f * scaleFactor)
        } else {
            rect.left + 20f * scaleFactor
        }
        drawTagPill(
            canvas = canvas,
            text = label,
            x = xPos,
            y = rect.top + 12f * scaleFactor,
            bgColor = Color.argb(215, 11, 12, 14),
            textColor = Color.rgb(255, 183, 3),
            monoTypeface = monoTypeface,
            textSizePx = textSizePx,
            padH = padH,
            padV = padV,
        )
    }

    internal fun drawTagPill(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        bgColor: Int,
        textColor: Int,
        monoTypeface: Typeface,
        textSizePx: Float,
        padH: Float = TAG_PILL_PAD_H,
        padV: Float = TAG_PILL_PAD_V,
    ) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = textSizePx
            typeface = monoTypeface
        }
        val textWidth = textPaint.measureText(text)
        val fm = textPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent
        val pillRect = RectF(x, y, x + textWidth + padH * 2, y + textHeight + padV * 2)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(pillRect, 12f, 12f, bgPaint)
        canvas.drawText(text, x + padH, y + padV - fm.ascent, textPaint)
    }

    private fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    internal fun compressBitmap(bitmap: Bitmap, format: ExportFormat, out: OutputStream): Boolean =
        when (format) {
            ExportFormat.TEMPLATE_PNG,
            ExportFormat.FRAME_PNG,
            ExportFormat.AUDIT_SHEET_2X2_PNG,
            -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)

            ExportFormat.TEMPLATE_WEBP -> {
                val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSLESS
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(webpFormat, 100, out)
            }

            ExportFormat.FRAME_JPEG -> bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            ExportFormat.TEMPLATE_SVG,
            ExportFormat.BUNDLE_ALL_ZIP,
            -> false
        }

    private fun prepareExportCacheDir(): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { it.delete() }
        return exportDir
    }

    internal fun writeShareCacheBitmap(bitmap: Bitmap, fileName: String, format: ExportFormat): Uri {
        val outFile = File(prepareExportCacheDir(), fileName)
        FileOutputStream(outFile).use { stream ->
            if (!compressBitmap(bitmap, format, stream)) {
                throw IllegalStateException("Bitmap compression failed for ${format.extension}")
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile,
        )
    }

    internal fun writeShareCacheBytes(bytes: ByteArray, fileName: String): Uri {
        val outFile = File(prepareExportCacheDir(), fileName)
        FileOutputStream(outFile).use { stream ->
            stream.write(bytes)
        }
        return FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outFile,
        )
    }

    internal fun writeMediaStoreImage(bitmap: Bitmap, fileName: String, format: ExportFormat): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return null
            val targetDir = File(dir, "FrameSafe").apply { mkdirs() }
            val outFile = resolveNonCollidingFile(targetDir, fileName)
            FileOutputStream(outFile).use { stream ->
                if (!compressBitmap(bitmap, format, stream)) {
                    throw IllegalStateException("Image compression failed")
                }
            }
            return Uri.fromFile(outFile)
        }

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FrameSafe")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return null

        return try {
            resolver.openOutputStream(itemUri)?.use { out ->
                if (!compressBitmap(bitmap, format, out)) {
                    throw IllegalStateException("Image compression failed")
                }
            } ?: throw IllegalStateException("Unable to open MediaStore image output stream")

            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(itemUri, contentValues, null, null)
            itemUri
        } catch (t: Throwable) {
            resolver.delete(itemUri, null, null)
            throw t
        }
    }

    internal fun writeMediaStoreDownload(bytes: ByteArray, fileName: String, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: return null
            val targetDir = File(dir, "FrameSafe").apply { mkdirs() }
            val outFile = resolveNonCollidingFile(targetDir, fileName)
            FileOutputStream(outFile).use { it.write(bytes) }
            return Uri.fromFile(outFile)
        }

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FrameSafe")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            ?: return null

        return try {
            resolver.openOutputStream(itemUri)?.use { out ->
                out.write(bytes)
            } ?: throw IllegalStateException("Unable to open MediaStore Downloads output stream")

            contentValues.clear()
            contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, contentValues, null, null)
            itemUri
        } catch (t: Throwable) {
            resolver.delete(itemUri, null, null)
            throw t
        }
    }

    private fun resolveNonCollidingFile(dir: File, fileName: String): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dotIndex = fileName.lastIndexOf('.')
        val base = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var index = 1
        while (true) {
            val next = File(dir, "$base ($index)$ext")
            if (!next.exists()) return next
            index++
        }
    }

    companion object {
        private const val TAG_PILL_PAD_H = 16f
        private const val TAG_PILL_PAD_V = 10f
        private const val JPEG_QUALITY = 92

        fun buildStandardFileName(
            platformSlug: String,
            format: ExportFormat,
            now: Date = Date(),
        ): String {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
            return "framesafe_${platformSlug}_${SafeZoneProfiles.EXPORT_WIDTH}x${SafeZoneProfiles.EXPORT_HEIGHT}_$timestamp.${format.extension}"
        }

        fun buildStandardFileName(
            mode: PlatformMode,
            format: ExportFormat,
            now: Date = Date(),
        ): String = buildStandardFileName(mode.fileSlug, format, now)
    }
}
