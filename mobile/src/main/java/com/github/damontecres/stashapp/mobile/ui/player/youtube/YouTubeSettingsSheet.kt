package com.github.damontecres.stashapp.mobile.ui.player.youtube

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class SettingsMenuPage {
    MAIN,
    SPEED,
    QUALITY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeSettingsSheet(
    currentSpeed: Float,
    availableQualities: List<VideoQualityOption>,
    currentQuality: VideoQualityOption,
    isMuted: Boolean,
    onSpeedSelected: (Float) -> Unit,
    onQualitySelected: (VideoQualityOption) -> Unit,
    onMuteToggled: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPage by remember { mutableStateOf(SettingsMenuPage.MAIN) }

    val speedOptions = listOf(
        0.25f to "0.25x",
        0.5f to "0.5x",
        0.75f to "0.75x",
        1.0f to "Normal",
        1.25f to "1.25x",
        1.5f to "1.5x",
        1.75f to "1.75x",
        2.0f to "2.0x"
    )

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (currentPage) {
                SettingsMenuPage.MAIN -> {
                    Text(
                        text = "Playback Settings",
                        style = MaterialTheme.typography.titleLarge
                    )

                    HorizontalDivider()

                    // Playback Speed Setting Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentPage = SettingsMenuPage.SPEED }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Playback Speed", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (currentSpeed == 1.0f) "Normal" else "${currentSpeed}x",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge)
                    }

                    // Quality Setting Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentPage = SettingsMenuPage.QUALITY }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Quality", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = currentQuality.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge)
                    }

                    // Mute Audio Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mute Audio", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isMuted) "Audio is muted" else "Audio enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isMuted,
                            onCheckedChange = onMuteToggled
                        )
                    }
                }

                SettingsMenuPage.SPEED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { currentPage = SettingsMenuPage.MAIN }) {
                            Text("‹", style = MaterialTheme.typography.headlineMedium)
                        }
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        speedOptions.forEach { (speedValue, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSpeedSelected(speedValue)
                                        currentPage = SettingsMenuPage.MAIN
                                        onDismissRequest()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (currentSpeed == speedValue) {
                                    Text("✓", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                SettingsMenuPage.QUALITY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { currentPage = SettingsMenuPage.MAIN }) {
                            Text("‹", style = MaterialTheme.typography.headlineMedium)
                        }
                        Text(
                            text = "Video Quality",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    HorizontalDivider()

                    val qualitiesToDisplay = if (availableQualities.isNotEmpty()) availableQualities else listOf(
                        VideoQualityOption.Auto,
                        VideoQualityOption.Q1080p,
                        VideoQualityOption.Q720p,
                        VideoQualityOption.Q480p,
                        VideoQualityOption.Q360p
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        qualitiesToDisplay.forEach { quality ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onQualitySelected(quality)
                                        currentPage = SettingsMenuPage.MAIN
                                        onDismissRequest()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = quality.label,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (currentQuality.id == quality.id) {
                                    Text("✓", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
