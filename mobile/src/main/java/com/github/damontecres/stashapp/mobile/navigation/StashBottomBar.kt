package com.github.damontecres.stashapp.mobile.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun HomeNavIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2f.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.45f)
            lineTo(w * 0.85f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.45f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun PlaylistsNavIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2f.dp.toPx()
        drawLine(color = color, start = Offset(w * 0.15f, h * 0.25f), end = Offset(w * 0.85f, h * 0.25f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.15f, h * 0.5f), end = Offset(w * 0.85f, h * 0.5f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.15f, h * 0.75f), end = Offset(w * 0.55f, h * 0.75f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    }
}

@Composable
fun TagNavIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2f.dp.toPx()
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.15f)
            lineTo(w * 0.55f, h * 0.15f)
            lineTo(w * 0.85f, h * 0.45f)
            lineTo(w * 0.45f, h * 0.85f)
            lineTo(w * 0.15f, h * 0.55f)
            close()
        }
        drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color = color, radius = 2.5f.dp.toPx(), center = Offset(w * 0.3f, h * 0.3f))
    }
}

@Composable
fun PerformerNavIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2f.dp.toPx()
        drawCircle(color = color, radius = w * 0.2f, center = Offset(w * 0.5f, h * 0.3f), style = Stroke(width = strokeWidth))
        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.85f)
            cubicTo(w * 0.2f, h * 0.6f, w * 0.8f, h * 0.6f, w * 0.8f, h * 0.85f)
        }
        drawPath(path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
    }
}

@Composable
fun AnalyticsNavIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        drawRect(color = color, topLeft = Offset(w * 0.1f, h * 0.5f), size = Size(w * 0.2f, h * 0.4f))
        drawRect(color = color, topLeft = Offset(w * 0.4f, h * 0.2f), size = Size(w * 0.2f, h * 0.7f))
        drawRect(color = color, topLeft = Offset(w * 0.7f, h * 0.35f), size = Size(w * 0.2f, h * 0.55f))
    }
}

@Composable
fun StashBottomBar(
    currentDestination: MobileDestination,
    onNavigateToTab: (MobileDestination) -> Unit
) {
    NavigationBar {
        val primaryColor = MaterialTheme.colorScheme.primary

        NavigationBarItem(
            selected = currentDestination is MobileDestination.Home,
            onClick = { onNavigateToTab(MobileDestination.Home) },
            icon = { HomeNavIcon(color = primaryColor) },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = currentDestination is MobileDestination.Playlists || currentDestination is MobileDestination.PlaylistDetails,
            onClick = { onNavigateToTab(MobileDestination.Playlists) },
            icon = { PlaylistsNavIcon(color = primaryColor) },
            label = { Text("Playlists") }
        )
        NavigationBarItem(
            selected = currentDestination is MobileDestination.TagManager || currentDestination is MobileDestination.TagScenes,
            onClick = { onNavigateToTab(MobileDestination.TagManager) },
            icon = { TagNavIcon(color = primaryColor) },
            label = { Text("Tags") }
        )
        NavigationBarItem(
            selected = currentDestination is MobileDestination.PerformerManager || currentDestination is MobileDestination.PerformerScenes,
            onClick = { onNavigateToTab(MobileDestination.PerformerManager) },
            icon = { PerformerNavIcon(color = primaryColor) },
            label = { Text("Performers") }
        )
        NavigationBarItem(
            selected = currentDestination is MobileDestination.OAnalytics,
            onClick = { onNavigateToTab(MobileDestination.OAnalytics) },
            icon = { AnalyticsNavIcon(color = primaryColor) },
            label = { Text("Analytics") }
        )
    }
}
