@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.media3.common.util.UnstableApi::class
)

package com.github.damontecres.stashapp.mobile.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.util.fixStashMediaUrl
import com.github.damontecres.stashapp.mobile.util.formatDuration
import com.github.damontecres.stashapp.mobile.util.titleOrFilename
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.github.damontecres.stashapp.mobile.ui.player.formatBytes
import com.github.damontecres.stashapp.mobile.util.formatResolution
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
    var searchQueryText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(playlist?.id, tagId, performerId) {
        viewModel.refresh(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId)
    }

    LaunchedEffect(refreshSceneId) {
        if (!refreshSceneId.isNullOrBlank()) {
            viewModel.refreshSingleScene(refreshSceneId, serverUrl, apiKey, username, password)
        }
    }

    var isInitialSearch by remember { mutableStateOf(true) }
    LaunchedEffect(searchQueryText) {
        if (isInitialSearch) {
            isInitialSearch = false
            return@LaunchedEffect
        }
        delay(400.milliseconds)
        viewModel.searchScenes(searchQueryText, serverUrl, apiKey, username, password, playlist?.savedFilter)
    }

    val videoListItems = remember(state.scenes, serverUrl, apiKey) {
        state.scenes.map { scene ->
            val rawStream = scene.paths.stream ?: ""
            val streamUrl = if (rawStream.isNotBlank()) fixStashMediaUrl(rawStream, serverUrl, apiKey) else ""
            val rawThumb = scene.paths.screenshot ?: scene.paths.preview ?: ""
            val thumbUrl = if (rawThumb.isNotBlank()) fixStashMediaUrl(rawThumb, serverUrl, apiKey) else ""
            val durationSec = (scene.files.firstOrNull()?.videoFile?.duration ?: 0.0)

            val studioName = scene.studio?.name ?: ""
            val dateStr = formatSceneDate(scene.date ?: scene.files.firstOrNull()?.videoFile?.mod_time?.toString())
            val subtitleText = when {
                studioName.isNotBlank() && dateStr.isNotBlank() -> "$studioName • $dateStr"
                studioName.isNotBlank() -> studioName
                else -> dateStr
            }

            VideoListItem(
                id = scene.id,
                title = scene.titleOrFilename ?: "Untitled Scene",
                subtitle = subtitleText,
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
        isLoadingMore = state.isFetchingNextPage,
        hasMore = state.canLoadMore,
        onLoadMore = {
            viewModel.loadNextPage(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId)
        },
        isRefreshing = state.isLoading,
        onRefresh = {
            viewModel.refresh(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId)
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
        headerSlot = remember(searchQueryText) {
            {
                OutlinedTextField(
                    value = searchQueryText,
                    onValueChange = { searchQueryText = it },
                    label = { Text("Search scenes...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        },
        thumbnailTopStartOverlay = { item, _ ->
            val scene = state.scenes.find { it.id == item.id }
            val playCount = scene?.play_count ?: scene?.play_history?.size ?: 0
            if (playCount > 0) {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EyeIcon(color = Color.White)
                        Text(
                            text = "$playCount",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        },
        thumbnailTopEndOverlay = { item, _ ->
            val scene = state.scenes.find { it.id == item.id }
            val rating = scene?.rating100
            val oCount = scene?.o_counter ?: scene?.o_history?.size ?: 0
            if (rating != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Text(
                        text = "★ $rating",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else if (oCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Text(
                        text = "$oCount Os",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        thumbnailBottomStartOverlay = { item, _ ->
            val scene = state.scenes.find { it.id == item.id }
            val height = scene?.files?.firstOrNull()?.videoFile?.height
            val res = formatResolution(height)
            if (res.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Text(
                        text = res,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        thumbnailBottomEndOverlay = { item, _ ->
            if (item.durationLabel.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Text(
                        text = item.durationLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        },
        itemBottomSlot = { item ->
            val scene = state.scenes.find { it.id == item.id }
            if (scene != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val studioName = scene.studio?.name
                    val formattedDate = formatSceneDate(scene.date ?: scene.files.firstOrNull()?.videoFile?.mod_time?.toString())

                    if (!studioName.isNullOrBlank() || formattedDate.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!studioName.isNullOrBlank()) {
                                Text(
                                    text = studioName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            if (formattedDate.isNotBlank()) {
                                Text(
                                    text = formattedDate,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    if (scene.performers.isNotEmpty() || scene.tags.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            scene.performers.forEach { performer ->
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text(performer.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            scene.tags.forEach { tag ->
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text(tag.slimTagData.name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomOverlaySlot = {
            if (state.scenes.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Showing ${state.scenes.size} of ${state.totalCount} scenes",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
