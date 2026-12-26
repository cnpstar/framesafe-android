package com.cnpstar.framesafe.export

import android.graphics.Bitmap
import androidx.annotation.VisibleForTesting
import com.cnpstar.framesafe.model.SafeZoneProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Java ZipOutputStream batch exporter (zero external libraries).
 * Exports all 5 1080x1920 transparent PNG safe-zone templates
 * (TikTok Organic, TikTok Ads, IG Reels, YT Shorts, Common Safe Box)
 * either as a single ZIP bundle or as individual PNG files in Pictures/FrameSafe.
 */
class ZipBundleExporter(
    private val pngRepository: PngExportRepository,
) {

    private val allBundleProfiles = listOf(
        SafeZoneProfiles.tiktokOrganic,
        SafeZoneProfiles.tiktokAd,
        SafeZoneProfiles.instagramReels,
        SafeZoneProfiles.youtubeShorts,
        SafeZoneProfiles.commonAll,
    )

    suspend fun exportAllPlatformsZip(configTemplate: ExportOverlayConfig): ExportResult =
        withContext(Dispatchers.IO) {
            val now = Date()
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
            val zipFileName = "framesafe_all_platforms_1080x1920_$timestamp.zip"
            val zipBytes = buildZipBytes(configTemplate, now)

            val shareUri = pngRepository.writeShareCacheBytes(zipBytes, zipFileName)
            val galleryUri = pngRepository.writeMediaStoreDownload(
                bytes = zipBytes,
                fileName = zipFileName,
                mimeType = ExportFormat.BUNDLE_ALL_ZIP.mimeType,
            ) ?: throw IllegalStateException("Failed to write ZIP bundle to Downloads/FrameSafe")

            ExportResult(
                fileName = zipFileName,
                mimeType = ExportFormat.BUNDLE_ALL_ZIP.mimeType,
                destination = ExportDestination.DOWNLOADS_FRAMESAFE,
                galleryUri = galleryUri,
                shareUri = shareUri,
                format = ExportFormat.BUNDLE_ALL_ZIP,
            )
        }

    suspend fun exportAllPlatformsBatchGallery(configTemplate: ExportOverlayConfig): ExportResult =
        withContext(Dispatchers.IO) {
            val now = Date()
            var lastResult: ExportResult? = null
            for (profile in allBundleProfiles) {
                val perConfig = configTemplate.copy(
                    profile = profile,
                    showDangerHeatmap = false,
                    placementBoxes = emptyList(),
                    customProfileSlug = null,
                    customProfileLabel = null,
                )
                val fileName = PngExportRepository.buildStandardFileName(
                    profile.mode.fileSlug,
                    ExportFormat.TEMPLATE_PNG,
                    now,
                )
                val bitmap = pngRepository.renderTransparentTemplateBitmap(perConfig)
                try {
                    val shareUri = pngRepository.writeShareCacheBitmap(bitmap, fileName, ExportFormat.TEMPLATE_PNG)
                    val galleryUri = pngRepository.writeMediaStoreImage(bitmap, fileName, ExportFormat.TEMPLATE_PNG)
                        ?: throw IllegalStateException("Failed to save batch PNG: $fileName")
                    lastResult = ExportResult(
                        fileName = fileName,
                        mimeType = ExportFormat.TEMPLATE_PNG.mimeType,
                        destination = ExportDestination.PICTURES_FRAMESAFE,
                        galleryUri = galleryUri,
                        shareUri = shareUri,
                        format = ExportFormat.TEMPLATE_PNG,
                    )
                } finally {
                    bitmap.recycle()
                }
            }
            lastResult ?: throw IllegalStateException("Batch export produced no files")
        }

    @VisibleForTesting
    internal fun buildZipBytes(configTemplate: ExportOverlayConfig, now: Date = Date()): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for (profile in allBundleProfiles) {
                val perConfig = configTemplate.copy(
                    profile = profile,
                    showDangerHeatmap = false,
                    placementBoxes = emptyList(),
                    customProfileSlug = null,
                    customProfileLabel = null,
                )
                val entryName = PngExportRepository.buildStandardFileName(
                    profile.mode.fileSlug,
                    ExportFormat.TEMPLATE_PNG,
                    now,
                )
                val bitmap = pngRepository.renderTransparentTemplateBitmap(perConfig)
                try {
                    val pngBytes = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, pngBytes)
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(pngBytes.toByteArray())
                    zos.closeEntry()
                } finally {
                    bitmap.recycle()
                }
            }
        }
        return out.toByteArray()
    }
}
