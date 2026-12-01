package com.github.damontecres.stashapp.mobile.ui.player.youtube

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.github.damontecres.stashapp.mobile.ui.scene.parseTimeToString
import java.util.Locale
import kotlin.math.roundToInt

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}

@Composable
fun YouTubeSeekBar(
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFF0000),
    trackColor: Color = Color.White.copy(alpha = 0.3f),
    bufferedColor: Color = Color.White.copy(alpha = 0.5f)
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableStateOf(currentPositionMs) }
    var widthPx by remember { mutableStateOf(0f) }

    val effectivePositionMs = if (isDragging) dragPositionMs else currentPositionMs
    val progress = if (durationMs > 0) (effectivePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val bufferedProgress = if (durationMs > 0) (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onGloballyPositioned { coordinates ->
                widthPx = coordinates.size.width.toFloat()
            }
            .pointerInput(durationMs) {
                detectTapGestures(
                    onPress = { offset ->
                        if (widthPx > 0 && durationMs > 0) {
                            val tapFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            val targetMs = (tapFraction * durationMs).toLong()
                            onSeek(targetMs)
                        }
                    }
                )
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        if (widthPx > 0 && durationMs > 0) {
                            val dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                            dragPositionMs = (dragFraction * durationMs).toLong()
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeek(dragPositionMs)
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (widthPx > 0 && durationMs > 0) {
                            val dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            dragPositionMs = (dragFraction * durationMs).toLong()
                        }
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Scrubbing Preview Floating Pill
        if (isDragging && widthPx > 0) {
            val thumbX = progress * widthPx
            val pillOffset = (thumbX - 35.dp.value).coerceIn(0f, (widthPx - 70.dp.value).coerceAtLeast(0f))

            Surface(
                modifier = Modifier
                    .offset { IntOffset(pillOffset.roundToInt(), (-24).dp.roundToPx()) },
                color = Color.Black.copy(alpha = 0.85f),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = formatDurationMs(dragPositionMs),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Draw seekbar Canvas
        Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
            val barHeight = if (isDragging) 6.dp.toPx() else 4.dp.toPx()
            val thumbRadius = if (isDragging) 8.dp.toPx() else 6.dp.toPx()
            val centerY = size.height / 2f
            val barTop = centerY - barHeight / 2f

            // 1. Background Track
            drawRect(
                color = trackColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight)
            )

            // 2. Buffered Progress Track
            drawRect(
                color = bufferedColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width * bufferedProgress, barHeight)
            )

            // 3. Played Progress Track (YouTube Red)
            drawRect(
                color = accentColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width * progress, barHeight)
            )

            // 4. Scrub Thumb (YouTube Red Circle)
            val thumbX = progress * size.width
            drawCircle(
                color = accentColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
fun YouTubeMiniProgressBar(
    currentPositionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFFFF0000),
    trackColor: Color = Color.White.copy(alpha = 0.2f)
) {
    val progress = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = Size(size.width, size.height)
        )
        drawRect(
            color = accentColor,
            topLeft = Offset(0f, 0f),
            size = Size(size.width * progress, size.height)
        )
    }
}
