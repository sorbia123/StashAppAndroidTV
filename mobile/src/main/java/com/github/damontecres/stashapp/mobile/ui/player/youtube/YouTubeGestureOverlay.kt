package com.github.damontecres.stashapp.mobile.ui.player.youtube

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun YouTubeGestureOverlay(
    onToggleControls: () -> Unit,
    onDoubleTapSeekLeft: (Long) -> Unit,
    onDoubleTapSeekRight: (Long) -> Unit,
    onDoubleTapCenter: () -> Unit,
    isFullscreen: Boolean = false,
    onSwipeUpToFullscreen: () -> Unit = {},
    onSwipeDownToExitFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier,
    seekStepMs: Long = 10000L
) {
    var rewindSeconds by remember { mutableStateOf(0) }
    var fastForwardSeconds by remember { mutableStateOf(0) }
    var seekJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isFullscreen) {
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDragY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragY += dragAmount
                    },
                    onDragEnd = {
                        if (totalDragY < -60f && !isFullscreen) {
                            onSwipeUpToFullscreen()
                        } else if (totalDragY > 60f && isFullscreen) {
                            onSwipeDownToExitFullscreen()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        onToggleControls()
                    },
                    onDoubleTap = { offset ->
                        val width = size.width
                        val tapX = offset.x
                        when {
                            tapX < width * 0.35f -> {
                                rewindSeconds += (seekStepMs / 1000).toInt()
                                fastForwardSeconds = 0
                                onDoubleTapSeekLeft(seekStepMs)
                                seekJob?.cancel()
                                seekJob = scope.launch {
                                    delay(1000)
                                    rewindSeconds = 0
                                }
                            }
                            tapX > width * 0.65f -> {
                                fastForwardSeconds += (seekStepMs / 1000).toInt()
                                rewindSeconds = 0
                                onDoubleTapSeekRight(seekStepMs)
                                seekJob?.cancel()
                                seekJob = scope.launch {
                                    delay(1000)
                                    fastForwardSeconds = 0
                                }
                            }
                            else -> {
                                onDoubleTapCenter()
                            }
                        }
                    }
                )
            }
    ) {
        // Rewind Gesture Indicator (Left Side)
        AnimatedVisibility(
            visible = rewindSeconds > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.45f)
                .align(Alignment.CenterStart)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = MaterialTheme.shapes.extraLarge,
                    tonalElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("◀◀", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "-${rewindSeconds}s",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Fast Forward Gesture Indicator (Right Side)
        AnimatedVisibility(
            visible = fastForwardSeconds > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.45f)
                .align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = MaterialTheme.shapes.extraLarge,
                    tonalElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "+${fastForwardSeconds}s",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("▶▶", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}
