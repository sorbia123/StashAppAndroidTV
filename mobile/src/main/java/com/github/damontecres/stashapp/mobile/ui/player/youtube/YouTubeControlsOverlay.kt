package com.github.damontecres.stashapp.mobile.ui.player.youtube

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.damontecres.stashapp.mobile.ui.home.BackArrowIcon
import com.github.damontecres.stashapp.mobile.ui.player.FullscreenIcon

@Composable
fun SettingsGearIcon(
    modifier: Modifier = Modifier,
    color: Color = Color.White
) {
    Text(
        text = "⚙",
        color = color,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier
    )
}

@Composable
fun YouTubeControlsOverlay(
    isVisible: Boolean,
    title: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isEnded: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    currentIndex: Int,
    queueSize: Int,
    isFullscreen: Boolean,
    onPlayPauseToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.7f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.8f)
                        )
                    )
                )
        ) {
            // 1. Top Bar Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFullscreen) {
                    IconButton(onClick = onBack) {
                        BackArrowIcon(color = Color.White)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = title ?: "Video Player",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (queueSize > 1) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "${currentIndex + 1} / $queueSize",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(onClick = onOpenSettings) {
                    SettingsGearIcon()
                }
            }

            // 2. Center Transport Controls (Play / Pause / Previous / Next / Buffering)
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (queueSize > 1) {
                    IconButton(
                        onClick = onPrevious,
                        enabled = currentIndex > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.4f), shape = CircleShape)
                    ) {
                        Text("⏮", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                }

                Surface(
                    onClick = onPlayPauseToggle,
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = Color.White,
                                strokeWidth = 3.dp
                            )
                        } else {
                            val iconText = when {
                                isEnded -> "↻"
                                isPlaying -> "❚❚"
                                else -> "▶"
                            }
                            Text(
                                text = iconText,
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                    }
                }

                if (queueSize > 1) {
                    IconButton(
                        onClick = onNext,
                        enabled = currentIndex < queueSize - 1,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.4f), shape = CircleShape)
                    ) {
                        Text("⏭", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // 3. Bottom Bar Controls (Timestamp, YouTube Seekbar, Fullscreen Toggle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatDurationMs(currentPositionMs)} / ${formatDurationMs(durationMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )

                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(36.dp)
                    ) {
                        FullscreenIcon(isFullscreen = isFullscreen, color = Color.White)
                    }
                }

                YouTubeSeekBar(
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    bufferedPositionMs = bufferedPositionMs,
                    onSeek = onSeek,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
