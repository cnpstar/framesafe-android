package com.cnpstar.framesafe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.export.ExportSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

data class MediaSpecInfo(
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val fps: Float?,
    val isVertical916: Boolean,
    val isLowResolution: Boolean,
) {
    val aspectRatioText: String
        get() {
            if (width <= 0 || height <= 0) return "-"
            val ratio = width.toFloat() / height.toFloat()
            return when {
                abs(ratio - (9f / 16f)) <= 0.045f -> "9:16"
                abs(ratio - (16f / 9f)) <= 0.05f -> "16:9"
                abs(ratio - (4f / 5f)) <= 0.04f -> "4:5"
                abs(ratio - (3f / 4f)) <= 0.04f -> "3:4"
                abs(ratio - 1f) <= 0.04f -> "1:1"
                else -> String.format(Locale.US, "%.2f:1", ratio)
            }
        }
}

/**
 * Rotation-aware media specification inspector and OOM-safe thumbnail sampler
 * for WCAG contrast checks. Always executes on Dispatchers.IO with safe release().
 */
class MediaSpecInspector(private val context: Context) {

    fun inspectSample(): MediaSpecInfo {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_creator_9x16_1797794478880, bounds)
        val w = bounds.outWidth.coerceAtLeast(1080)
        val h = bounds.outHeight.coerceAtLeast(1920)
        return buildSpec(w, h, durationMs = null, fps = null)
    }

    suspend fun inspectImage(uri: Uri): MediaSpecInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return@withContext null
            buildSpec(w, h, durationMs = null, fps = null)
        }.getOrNull()
    }

    suspend fun inspectVideo(uri: Uri): MediaSpecInfo? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val fps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
            } else {
                null
            }
            if (rawW <= 0 || rawH <= 0) return@withContext null
            val rotated = rotation == 90 || rotation == 270
            val w = if (rotated) rawH else rawW
            val h = if (rotated) rawW else rawH
            buildSpec(w, h, durationMs, fps)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Extracts a lightweight 270x480 bitmap strictly on Dispatchers.IO for WCAG luminance checks.
     * Uses getScaledFrameAtTime on API 27+ and safe getFrameAtTime + scale fallback on API 24-26.
     */
    suspend fun sampleSmallBitmapForContrast(source: ExportSource): Bitmap? = withContext(Dispatchers.IO) {
        when (source) {
            ExportSource.TransparentOnly -> null
            ExportSource.SampleDrawable -> {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_creator_9x16_1797794478880, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, SAMPLE_W, SAMPLE_H)
                }
                BitmapFactory.decodeResource(context.resources, R.drawable.img_sample_creator_9x16_1797794478880, opts)
            }

            is ExportSource.Photo -> runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val imgSource = ImageDecoder.createSource(context.contentResolver, source.uri)
                    ImageDecoder.decodeBitmap(imgSource) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val srcW = info.size.width.coerceAtLeast(1)
                        val srcH = info.size.height.coerceAtLeast(1)
                        val scale = min(1f, min(SAMPLE_W.toFloat() / srcW, SAMPLE_H.toFloat() / srcH))
                        decoder.setTargetSize(
                            (srcW * scale).roundToInt().coerceAtLeast(1),
                            (srcH * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(source.uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, SAMPLE_W, SAMPLE_H)
                    }
                    context.contentResolver.openInputStream(source.uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }
            }.getOrNull()

            is ExportSource.VideoFrame -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, source.uri)
                    val timeUs = source.positionMs.coerceAtLeast(0L) * 1000L
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            SAMPLE_W,
                            SAMPLE_H,
                        )
                    } else {
                        val full = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: return@withContext null
                        if (full.width > SAMPLE_W || full.height > SAMPLE_H) {
                            val scale = min(SAMPLE_W.toFloat() / full.width, SAMPLE_H.toFloat() / full.height)
                            val scaled = Bitmap.createScaledBitmap(
                                full,
                                (full.width * scale).roundToInt().coerceAtLeast(1),
                                (full.height * scale).roundToInt().coerceAtLeast(1),
                                true,
                            )
                            if (scaled !== full) full.recycle()
                            scaled
                        } else {
                            full
                        }
                    }
                } catch (_: Throwable) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
    }

    private fun buildSpec(w: Int, h: Int, durationMs: Long?, fps: Float?): MediaSpecInfo {
        val ratio = w.toFloat() / h.toFloat()
        val is916 = abs(ratio - (9f / 16f)) <= 0.045f
        val isLowRes = min(w, h) < 720
        return MediaSpecInfo(
            width = w,
            height = h,
            durationMs = durationMs,
            fps = fps,
            isVertical916 = is916,
            isLowResolution = isLowRes,
        )
    }

    private fun computeSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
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

    companion object {
        private const val SAMPLE_W = 270
        private const val SAMPLE_H = 480
    }
}
