package com.cnpstar.framesafe.export

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val isTemplate: Boolean,
    val isVector: Boolean = false,
) {
    TEMPLATE_PNG("png", "image/png", isTemplate = true),
    TEMPLATE_WEBP("webp", "image/webp", isTemplate = true),
    TEMPLATE_SVG("svg", "image/svg+xml", isTemplate = true, isVector = true),
    FRAME_PNG("png", "image/png", isTemplate = false),
    FRAME_JPEG("jpg", "image/jpeg", isTemplate = false),
    AUDIT_SHEET_2X2_PNG("png", "image/png", isTemplate = false),
    BUNDLE_ALL_ZIP("zip", "application/zip", isTemplate = true),
}

enum class ExportDestination {
    PICTURES_FRAMESAFE,
    DOWNLOADS_FRAMESAFE,
}
