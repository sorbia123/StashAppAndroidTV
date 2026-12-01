@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.github.damontecres.stashapp.mobile.ui.player.youtube

import androidx.compose.runtime.*
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class YouTubePlayerState(
    val exoPlayer: ExoPlayer,
    val config: YouTubePlayerConfig = YouTubePlayerConfig(),
    private val coroutineScope: CoroutineScope
) {
    var isPlaying by mutableStateOf(exoPlayer.isPlaying)
        private set

    var isBuffering by mutableStateOf(exoPlayer.playbackState == Player.STATE_BUFFERING)
        private set

    var isEnded by mutableStateOf(exoPlayer.playbackState == Player.STATE_ENDED)
        private set

    var currentPositionMs by mutableLongStateOf(exoPlayer.currentPosition.coerceAtLeast(0L))
        private set

    var durationMs by mutableLongStateOf(if (exoPlayer.duration > 0) exoPlayer.duration else 0L)
        private set

    var bufferedPositionMs by mutableLongStateOf(exoPlayer.bufferedPosition.coerceAtLeast(0L))
        private set

    var playbackSpeed by mutableFloatStateOf(exoPlayer.playbackParameters.speed)
        private set

    var isMuted by mutableStateOf(exoPlayer.volume == 0f)

    fun toggleMute(muted: Boolean) {
        exoPlayer.volume = if (muted) 0f else 1f
        isMuted = muted
        resetAutoHideTimer()
    }

    var areControlsVisible by mutableStateOf(true)
        private set

    var currentQuality by mutableStateOf(VideoQualityOption.Auto)
        private set

    var availableQualities by mutableStateOf<List<VideoQualityOption>>(emptyList())
        private set

    private var autoHideJob: Job? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    resetAutoHideTimer()
                } else {
                    showControls()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                isEnded = state == Player.STATE_ENDED
                durationMs = if (exoPlayer.duration > 0) exoPlayer.duration else 0L
                if (state == Player.STATE_READY) {
                    discoverTracks()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
        })

        // Polling position & duration
        coroutineScope.launch {
            while (true) {
                delay(200)
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                durationMs = if (exoPlayer.duration > 0) exoPlayer.duration else 0L
            }
        }

        resetAutoHideTimer()
    }

    fun toggleControls() {
        if (areControlsVisible) {
            hideControls()
        } else {
            showControls()
        }
    }

    fun showControls() {
        areControlsVisible = true
        resetAutoHideTimer()
    }

    fun hideControls() {
        autoHideJob?.cancel()
        areControlsVisible = false
    }

    fun resetAutoHideTimer() {
        autoHideJob?.cancel()
        if (isPlaying && config.autoHideControlsTimeoutMs > 0) {
            autoHideJob = coroutineScope.launch {
                delay(config.autoHideControlsTimeoutMs)
                areControlsVisible = false
            }
        }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (isEnded) {
                exoPlayer.seekTo(0)
            }
            exoPlayer.play()
        }
        resetAutoHideTimer()
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
        exoPlayer.seekTo(target)
        currentPositionMs = target
        resetAutoHideTimer()
    }

    fun seekBy(deltaMs: Long) {
        val newPos = currentPositionMs + deltaMs
        seekTo(newPos)
    }

    fun setSpeed(speed: Float) {
        exoPlayer.setPlaybackSpeed(speed)
        playbackSpeed = speed
        resetAutoHideTimer()
    }

    fun selectQuality(quality: VideoQualityOption) {
        currentQuality = quality
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (quality.id == "auto") {
            builder.clearVideoSizeConstraints()
        } else if (quality.height > 0) {
            builder.setMaxVideoSize(quality.width, quality.height)
                .setMinVideoSize(quality.width, quality.height)
        }
        exoPlayer.trackSelectionParameters = builder.build()
        resetAutoHideTimer()
    }

    private fun discoverTracks() {
        val qualities = mutableListOf(VideoQualityOption.Auto)
        val currentTracks = exoPlayer.currentTracks
        for (trackGroup in currentTracks.groups) {
            if (trackGroup.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until trackGroup.length) {
                    val format = trackGroup.getTrackFormat(i)
                    if (format.height > 0) {
                        val label = "${format.height}p"
                        val opt = VideoQualityOption(
                            id = label,
                            label = label,
                            width = format.width,
                            height = format.height,
                            bitrate = format.bitrate
                        )
                        if (qualities.none { it.id == label }) {
                            qualities.add(opt)
                        }
                    }
                }
            }
        }
        availableQualities = qualities.sortedByDescending { it.height }
    }
}

@Composable
fun rememberYouTubePlayerState(
    exoPlayer: ExoPlayer,
    config: YouTubePlayerConfig = remember { YouTubePlayerConfig() }
): YouTubePlayerState {
    val coroutineScope = rememberCoroutineScope()
    return remember(exoPlayer, config) {
        YouTubePlayerState(exoPlayer, config, coroutineScope)
    }
}
