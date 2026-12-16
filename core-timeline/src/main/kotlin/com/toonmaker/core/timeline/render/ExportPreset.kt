package com.toonmaker.core.timeline.render

import com.toonmaker.core.common.time.TimeUs

/** MP4 (H.264 + AAC) output presets. */
enum class ExportResolution(val label: String, val width: Int, val height: Int, val videoBitrate: Int, val premium: Boolean) {
    P480("480p", 854, 480, 2_500_000, premium = false),
    P720("720p", 1280, 720, 5_000_000, premium = false),
    P1080("1080p", 1920, 1080, 10_000_000, premium = true),
}

data class ExportSettings(
    val resolution: ExportResolution = ExportResolution.P720,
    val fps: Int = 30,
) {
    init {
        require(fps in SUPPORTED_FPS) { "Unsupported frame rate $fps" }
    }

    /** Rough output size for the confirmation screen; real size depends on content. */
    fun estimateBytes(durationUs: Long): Long {
        val seconds = durationUs.toDouble() / TimeUs.PER_SECOND
        val bitsPerSecond = resolution.videoBitrate * (fps / 30.0) + AUDIO_BITRATE
        return (bitsPerSecond * seconds / 8).toLong()
    }

    companion object {
        const val AUDIO_BITRATE = 128_000
        val SUPPORTED_FPS = listOf(24, 30)
    }
}
