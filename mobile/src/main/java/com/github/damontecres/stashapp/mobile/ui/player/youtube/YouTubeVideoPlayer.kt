@file:OptIn(
    androidx.media3.common.util.UnstableApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.github.damontecres.stashapp.mobile.ui.player.youtube

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun YouTubeVideoPlayer(
    exoPlayer: ExoPlayer,
    title: String?,
    currentIndex: Int = 0,
    queueSize: Int = 1,
    isFullscreen: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onToggleFullscreen: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    playerState: YouTubePlayerState = rememberYouTubePlayerState(exoPlayer = exoPlayer)
) {
    var showSettingsSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Media3 PlayerView Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false // Custom YouTube Compose controls overlay is used
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)

                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                playerView.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Gesture Overlay (Tap controls, Double-tap seek ±10s, Vertical drag fullscreen swipe)
        YouTubeGestureOverlay(
            onToggleControls = { playerState.toggleControls() },
            onDoubleTapSeekLeft = { deltaMs -> playerState.seekBy(-deltaMs) },
            onDoubleTapSeekRight = { deltaMs -> playerState.seekBy(deltaMs) },
            onDoubleTapCenter = { playerState.togglePlayPause() },
            isFullscreen = isFullscreen,
            onSwipeUpToFullscreen = { if (!isFullscreen) onToggleFullscreen() },
            onSwipeDownToExitFullscreen = { if (isFullscreen) onToggleFullscreen() },
            seekStepMs = playerState.config.seekStepMs,
            modifier = Modifier.fillMaxSize()
        )

        // 3. YouTube Controls Overlay (Top Bar, Transport Pill Controls, Bottom Bar)
        YouTubeControlsOverlay(
            isVisible = playerState.areControlsVisible,
            title = title,
            isPlaying = playerState.isPlaying,
            isBuffering = playerState.isBuffering,
            isEnded = playerState.isEnded,
            currentPositionMs = playerState.currentPositionMs,
            durationMs = playerState.durationMs,
            bufferedPositionMs = playerState.bufferedPositionMs,
            currentIndex = currentIndex,
            queueSize = queueSize,
            isFullscreen = isFullscreen,
            onPlayPauseToggle = { playerState.togglePlayPause() },
            onSeek = { positionMs -> playerState.seekTo(positionMs) },
            onPrevious = onPrevious,
            onNext = onNext,
            onOpenSettings = { showSettingsSheet = true },
            onToggleFullscreen = onToggleFullscreen,
            onBack = onBack,
            modifier = Modifier.fillMaxSize()
        )

        // 4. Mini Red Progress Bar when Overlay Controls are Hidden
        if (!playerState.areControlsVisible) {
            YouTubeMiniProgressBar(
                currentPositionMs = playerState.currentPositionMs,
                durationMs = playerState.durationMs,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            )
        }

        // 5. YouTube Settings Bottom Sheet (Speed & Quality Controls)
        if (showSettingsSheet) {
            YouTubeSettingsSheet(
                currentSpeed = playerState.playbackSpeed,
                availableQualities = playerState.availableQualities,
                currentQuality = playerState.currentQuality,
                isMuted = playerState.isMuted,
                onSpeedSelected = { speed -> playerState.setSpeed(speed) },
                onQualitySelected = { quality -> playerState.selectQuality(quality) },
                onMuteToggled = { muted -> playerState.toggleMute(muted) },
                onDismissRequest = { showSettingsSheet = false }
            )
        }
    }
}
