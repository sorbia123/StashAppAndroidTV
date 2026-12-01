package com.github.damontecres.stashapp.mobile.ui.player.youtube

data class YouTubeVideoItem(
    val id: String,
    val title: String?,
    val subtitle: String? = null,
    val streamUrl: String,
    val durationMs: Long = 0L
)

data class VideoQualityOption(
    val id: String,
    val label: String,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0
) {
    companion object {
        val Auto = VideoQualityOption("auto", "Auto")
        val Q1080p = VideoQualityOption("1080p", "1080p HD", 1920, 1080)
        val Q720p = VideoQualityOption("720p", "720p", 1280, 720)
        val Q480p = VideoQualityOption("480p", "480p", 854, 480)
        val Q360p = VideoQualityOption("360p", "360p", 640, 360)
    }
}

data class CaptionTrackOption(
    val id: String,
    val label: String,
    val language: String? = null
) {
    companion object {
        val Off = CaptionTrackOption("off", "Off")
    }
}

data class YouTubePlayerConfig(
    val autoHideControlsTimeoutMs: Long = 3000L,
    val seekStepMs: Long = 10000L,
    val enableDoubleTapSeek: Boolean = true,
    val defaultSpeed: Float = 1.0f
)
