package com.lumina.camera.model

import android.net.Uri

enum class AppLanguage(val code: String) {
    EN("en"),
    AR("ar")
}

enum class CaptureMode {
    VIDEO,
    PHOTO,
    PORTRAIT,
    NIGHT,
    PRO
}

enum class FlashMode {
    AUTO,
    ON,
    OFF,
    TORCH
}

enum class AspectRatioMode(val label: String, val ratio: Float) {
    RATIO_4_3("4:3", 3f / 4f),
    RATIO_16_9("16:9", 9f / 16f),
    RATIO_1_1("1:1", 1f)
}

enum class TimerMode(val seconds: Int, val label: String) {
    OFF(0, "OFF"),
    THREE(3, "3s"),
    TEN(10, "10s")
}

enum class VideoQualityOption(val label: String) {
    HD_1080P("HD"),
    UHD_4K("4K")
}

enum class PhotographicStyle(
    val id: String,
    val labelEn: String,
    val labelAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,       // -1..+1 (positive = warm amber/gold)
    val shadowLift: Float,   // 0..0.25
    val highlightRoll: Float,// 0..0.25
    val brightness: Float,   // -0.2..+0.2
    val tintGreenMagenta: Float = 0f,
    val monochrome: Boolean = false
) {
    NATURAL(
        id = "natural",
        labelEn = "Natural",
        labelAr = "طبيعي آيفون",
        descriptionEn = "Balanced highlights, lifted shadows & natural skin warmth",
        descriptionAr = "إضاءة متوازنة وتفاصيل ناعمة وألوان بشرة طبيعية زي الآيفون",
        contrast = 1.04f,
        saturation = 1.05f,
        warmth = 0.06f,
        shadowLift = 0.08f,
        highlightRoll = 0.09f,
        brightness = 0.015f
    ),
    RICH_CONTRAST(
        id = "rich_contrast",
        labelEn = "Rich",
        labelAr = "تباين غني",
        descriptionEn = "Deeper blacks, sculpted depth and dramatic skies",
        descriptionAr = "ألوان أعمق وتباين قوي وسماء أوضح",
        contrast = 1.18f,
        saturation = 1.10f,
        warmth = 0.02f,
        shadowLift = 0.01f,
        highlightRoll = 0.08f,
        brightness = -0.02f
    ),
    VIBRANT(
        id = "vibrant",
        labelEn = "Vibrant",
        labelAr = "حيوي",
        descriptionEn = "Bright daylight pop with crisp color separation",
        descriptionAr = "ألوان مشرقة وحيوية ومثالية لصور النهار",
        contrast = 1.08f,
        saturation = 1.24f,
        warmth = 0.03f,
        shadowLift = 0.07f,
        highlightRoll = 0.07f,
        brightness = 0.025f
    ),
    WARM_GOLD(
        id = "warm_gold",
        labelEn = "Warm",
        labelAr = "ذهبي دافئ",
        descriptionEn = "Golden-hour sunlit glow inspired by iPhone Warm style",
        descriptionAr = "لمسة شمس ذهبية دافئة مستوحاة من ستايل آيفون",
        contrast = 1.05f,
        saturation = 1.08f,
        warmth = 0.16f,
        shadowLift = 0.09f,
        highlightRoll = 0.10f,
        brightness = 0.02f
    ),
    COOL_EDITORIAL(
        id = "cool_editorial",
        labelEn = "Cool",
        labelAr = "بارد سينمائي",
        descriptionEn = "Clean editorial blues with soft matte blacks",
        descriptionAr = "طابع سينمائي بارد وأنيق",
        contrast = 1.06f,
        saturation = 0.94f,
        warmth = -0.14f,
        shadowLift = 0.07f,
        highlightRoll = 0.06f,
        brightness = 0.01f,
        tintGreenMagenta = -0.02f
    ),
    SILVERTONE(
        id = "silvertone",
        labelEn = "Mono",
        labelAr = "أبيض وأسود",
        descriptionEn = "Classic high-dynamic-range monochrome film look",
        descriptionAr = "أبيض وأسود كلاسيكي بتفاصيل عالية",
        contrast = 1.22f,
        saturation = 0f,
        warmth = 0f,
        shadowLift = 0.04f,
        highlightRoll = 0.10f,
        brightness = 0f,
        monochrome = true
    ),
    ORIGINAL(
        id = "original",
        labelEn = "Original",
        labelAr = "الأصلي",
        descriptionEn = "Unmodified camera sensor look",
        descriptionAr = "الصورة الأصلية بدون أي تعديل لوني",
        contrast = 1f,
        saturation = 1f,
        warmth = 0f,
        shadowLift = 0f,
        highlightRoll = 0f,
        brightness = 0f
    )
}

enum class WhiteBalanceMode(val labelEn: String, val labelAr: String) {
    AUTO("AWB", "تلقائي"),
    DAYLIGHT("Day", "نهار"),
    CLOUDY("Cloud", "غائم"),
    TUNGSTEN("Bulb", "دافئ"),
    FLUORESCENT("Fluor", "أبيض")
}

enum class LivePlaybackEffect(val labelEn: String, val labelAr: String) {
    LIVE("LIVE", "لايف"),
    LOOP("LOOP", "تكرار"),
    BOUNCE("BOUNCE", "ارتداد")
}

data class ProSettings(
    val iso: Int? = null,                  // null = auto
    val shutterSpeedNs: Long? = null,      // null = auto
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val focusDistanceNormalized: Float? = null, // null = AF, 0..1 manual
    val evIndex: Int = 0
)

data class DeviceCameraInfo(
    val minZoom: Float = 1f,
    val maxZoom: Float = 4f,
    val zoomStops: List<Float> = listOf(1f, 2f),
    val hasFlash: Boolean = true,
    val hasFrontCamera: Boolean = true,
    val hasUltrawide: Boolean = false,
    val supportsHdrExtension: Boolean = false,
    val supportsBokehExtension: Boolean = false,
    val supportsNightExtension: Boolean = false,
    val supports4kVideo: Boolean = false,
    val supportsVideoStabilization: Boolean = false,
    val minEv: Int = -6,
    val maxEv: Int = 6,
    val evStep: Float = 1f / 3f,
    val minIso: Int = 50,
    val maxIso: Int = 3200,
    val minExposureNs: Long = 1_000_000L / 4,
    val maxExposureNs: Long = 1_000_000_000L,
    val supportsManualSensor: Boolean = false,
    val supportsManualFocus: Boolean = false,
    val minFocusDiopter: Float = 0f
)

data class CapturedMedia(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val isLivePhoto: Boolean = false,
    val liveVideoPath: String? = null
)

data class MediaExifInfo(
    val width: Int,
    val height: Int,
    val iso: String?,
    val shutter: String?,
    val aperture: String?,
    val focalLength: String?,
    val dateTime: String?,
    val device: String?,
    val sizeBytes: Long,
    val isLivePhoto: Boolean
)
