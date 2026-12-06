@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.media3.common.util.UnstableApi::class
)

package com.github.damontecres.stashapp.mobile.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.util.fixStashMediaUrl
import com.github.damontecres.stashapp.mobile.util.formatDuration
import com.github.damontecres.stashapp.mobile.util.titleOrFilename
import com.youtubeplayer.VideoListItem
import com.youtubeplayer.screen.VideoListScreen
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun YouTubeSceneListScreen(
    serverUrl: String,
    apiKey: String,
    username: String = "",
    password: String = "",
    playlist: PlaylistUiItem? = null,
    tagId: String? = null,
    performerId: String? = null,
    refreshSceneId: String? = null,
    onBack: () -> Unit,
    onSceneClick: (SlimSceneData) -> Unit,
    onPlayAll: (List<SlimSceneData>) -> Unit,
    onPlayRandom: (List<SlimSceneData>) -> Unit,
    viewModel: SceneListViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var showOverflowMenu by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(playlist?.id, tagId, performerId) {
        viewModel.refresh(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId)
    }

    LaunchedEffect(refreshSceneId) {
        if (!refreshSceneId.isNullOrBlank()) {
            viewModel.refreshSingleScene(refreshSceneId, serverUrl, apiKey, username, password)
        }
    }

    var isInitialSearch by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isInitialSearch) {
            isInitialSearch = false
            return@LaunchedEffect
        }
        delay(400.milliseconds)
        viewModel.searchScenes(searchQuery, serverUrl, apiKey, username, password, playlist?.savedFilter)
    }

    val videoListItems = remember(state.scenes, serverUrl, apiKey) {
        state.scenes.map { scene ->
            val rawStream = scene.paths.stream ?: ""
            val streamUrl = if (rawStream.isNotBlank()) fixStashMediaUrl(rawStream, serverUrl, apiKey) else ""
            val rawThumb = scene.paths.screenshot ?: scene.paths.preview ?: ""
            val thumbUrl = if (rawThumb.isNotBlank()) fixStashMediaUrl(rawThumb, serverUrl, apiKey) else ""
            val durationSec = (scene.files.firstOrNull()?.videoFile?.duration ?: 0.0)

            VideoListItem(
                id = scene.id,
                title = scene.titleOrFilename ?: "Untitled Scene",
                subtitle = scene.performers.joinToString { it.name },
                thumbnailUri = thumbUrl,
                previewUri = streamUrl,
                durationLabel = formatDuration(durationSec),
                aspectRatio = 16f / 9f
            )
        }
    }

    VideoListScreen(
        items = videoListItems,
        onItemClick = { item ->
            val scene = state.scenes.find { it.id == item.id }
            if (scene != null) {
                onSceneClick(scene)
            }
        },
        thumbnailHeaders = mapOf("ApiKey" to apiKey),
        navigationIcon = {
            IconButton(onClick = onBack) {
                BackArrowIcon()
            }
        },
        titleSlot = {
            Text(
                text = playlist?.name ?: "Scenes",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        fixedMenuSlot = {
            IconButton(
                onClick = {
                    viewModel.toggleSortDirection(serverUrl, apiKey, username, password, playlist?.savedFilter)
                }
            ) {
                DirectionArrowIcon(isDescending = state.activeDirection == SortDirectionEnum.DESC)
            }
        },
        overflowMenuSlot = { dismiss ->
            DropdownMenuItem(
                text = { Text("Play All") },
                onClick = {
                    dismiss()
                    viewModel.fetchAllMatchingScenes(serverUrl, apiKey, username, password, playlist?.savedFilter) { allScenes ->
                        onPlayAll(allScenes)
                    }
                }
            )
            DropdownMenuItem(
                text = { Text("Shuffle") },
                onClick = {
                    dismiss()
                    viewModel.fetchAllMatchingScenes(serverUrl, apiKey, username, password, playlist?.savedFilter) { allScenes ->
                        onPlayRandom(allScenes)
                    }
                }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Sort By", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) },
                onClick = {}
            )
            val sortOptions = listOf(
                "date" to "Date",
                "file_mod_time" to "File Modification Time",
                "updated_at" to "Updated At",
                "created_at" to "Date Added",
                "title" to "Title",
                "rating100" to "Rating",
                "o_counter" to "O Count",
                "duration" to "Duration",
                "filesize" to "File Size",
                "play_count" to "Play Count",
                "last_played_at" to "Last Played",
                "path" to "File Path",
                "random" to "Random Order"
            )
            sortOptions.forEach { (optionKey, label) ->
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label)
                            if (state.activeSort == optionKey) {
                                Text("✓", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    },
                    onClick = {
                        dismiss()
                        viewModel.selectSortField(optionKey, serverUrl, apiKey, username, password, playlist?.savedFilter)
                    }
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
