package com.lumina.camera.data

import android.content.Context
import com.lumina.camera.model.AppLanguage
import com.lumina.camera.model.AspectRatioMode
import com.lumina.camera.model.PhotographicStyle
import com.lumina.camera.model.VideoQualityOption
import java.util.Locale

data class CameraPrefsState(
    val language: AppLanguage,
    val style: PhotographicStyle = PhotographicStyle.NATURAL,
    val toneAdjust: Float = 0f,       // -1..+1
    val warmthAdjust: Float = 0f,     // -1..+1
    val livePhotoEnabled: Boolean = true,
    val liveDurationMs: Long = 2200L,
    val liveAudioEnabled: Boolean = true,
    val smartHdrEnabled: Boolean = true,
    val gridEnabled: Boolean = true,
    val levelEnabled: Boolean = true,
    val mirrorFront: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    val videoQuality: VideoQualityOption = VideoQualityOption.HD_1080P,
    val videoStabilization: Boolean = true
)

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("lumina_camera_prefs", Context.MODE_PRIVATE)

    fun load(): CameraPrefsState {
        val defaultLang = if (Locale.getDefault().language.startsWith("ar")) AppLanguage.AR else AppLanguage.EN
        val langCode = prefs.getString("language", defaultLang.code)
        val lang = AppLanguage.entries.firstOrNull { it.code == langCode } ?: defaultLang

        val styleId = prefs.getString("style", PhotographicStyle.NATURAL.id)
        val style = PhotographicStyle.entries.firstOrNull { it.id == styleId } ?: PhotographicStyle.NATURAL

        val aspectName = prefs.getString("aspect", AspectRatioMode.RATIO_4_3.name)
        val aspect = AspectRatioMode.entries.firstOrNull { it.name == aspectName } ?: AspectRatioMode.RATIO_4_3

        val qualityName = prefs.getString("video_quality", VideoQualityOption.HD_1080P.name)
        val quality = VideoQualityOption.entries.firstOrNull { it.name == qualityName } ?: VideoQualityOption.HD_1080P

        return CameraPrefsState(
            language = lang,
            style = style,
            toneAdjust = prefs.getFloat("tone_adjust", 0f),
            warmthAdjust = prefs.getFloat("warmth_adjust", 0f),
            livePhotoEnabled = prefs.getBoolean("live_photo", true),
            liveDurationMs = prefs.getLong("live_duration_ms", 2200L),
            liveAudioEnabled = prefs.getBoolean("live_audio", true),
            smartHdrEnabled = prefs.getBoolean("smart_hdr", true),
            gridEnabled = prefs.getBoolean("grid", true),
            levelEnabled = prefs.getBoolean("level", true),
            mirrorFront = prefs.getBoolean("mirror_front", true),
            hapticsEnabled = prefs.getBoolean("haptics", true),
            aspectRatio = aspect,
            videoQuality = quality,
            videoStabilization = prefs.getBoolean("video_stab", true)
        )
    }

    fun save(state: CameraPrefsState) {
        prefs.edit()
            .putString("language", state.language.code)
            .putString("style", state.style.id)
            .putFloat("tone_adjust", state.toneAdjust)
            .putFloat("warmth_adjust", state.warmthAdjust)
            .putBoolean("live_photo", state.livePhotoEnabled)
            .putLong("live_duration_ms", state.liveDurationMs)
            .putBoolean("live_audio", state.liveAudioEnabled)
            .putBoolean("smart_hdr", state.smartHdrEnabled)
            .putBoolean("grid", state.gridEnabled)
            .putBoolean("level", state.levelEnabled)
            .putBoolean("mirror_front", state.mirrorFront)
            .putBoolean("haptics", state.hapticsEnabled)
            .putString("aspect", state.aspectRatio.name)
            .putString("video_quality", state.videoQuality.name)
            .putBoolean("video_stab", state.videoStabilization)
            .apply()
    }
}
