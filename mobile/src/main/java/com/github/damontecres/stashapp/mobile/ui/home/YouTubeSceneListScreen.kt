@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.media3.common.util.UnstableApi::class
)

package com.github.damontecres.stashapp.mobile.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.util.fixStashMediaUrl
import com.github.damontecres.stashapp.mobile.util.formatDuration
import com.github.damontecres.stashapp.mobile.util.titleOrFilename
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.github.damontecres.stashapp.mobile.ui.player.formatBytes
import com.github.damontecres.stashapp.mobile.util.formatResolution
import com.videoplayer.model.VideoListItem
import com.videoplayer.model.VideoListPagination
import com.videoplayer.model.VideoListFastScroll
import com.videoplayer.model.VideoListThumbnailOverlays
import com.videoplayer.model.VideoListDefaults
import com.videoplayer.rememberVideoListState
import com.videoplayer.screen.VideoListScreen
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
    studioId: String? = null,
    groupId: String? = null,
    refreshSceneId: String? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onBack: () -> Unit,
    onSceneClick: (SlimSceneData) -> Unit,
    onPlayAll: (List<SlimSceneData>) -> Unit,
    onPlayRandom: (List<SlimSceneData>) -> Unit,
    viewModel: SceneListViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var searchQueryText by rememberSaveable { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }
    var advancedFilter by remember { mutableStateOf(AdvancedFilterState()) }

    val currentKey = remember(playlist?.savedFilter?.savedFilter?.id, playlist?.id, tagId, performerId, studioId, groupId) {
        "${playlist?.savedFilter?.savedFilter?.id ?: playlist?.id}_${tagId}_${performerId}_${studioId}_${groupId}"
    }

    LaunchedEffect(currentKey) {
        if (state.activeKey != currentKey || state.scenes.isEmpty()) {
            viewModel.refresh(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId)
        }
    }

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                if (idx > 0 || off > 0) {
                    viewModel.savedScrollIndex = idx
                    viewModel.savedScrollOffset = off
                }
            }
    }

    LaunchedEffect(state.scenes, viewModel.savedScrollIndex) {
        if (state.scenes.isNotEmpty() && viewModel.savedScrollIndex > 0) {
            val targetIdx = viewModel.savedScrollIndex.coerceAtMost(state.scenes.size - 1)
            gridState.scrollToItem(targetIdx, viewModel.savedScrollOffset)
        }
    }

    LaunchedEffect(refreshSceneId) {
        if (!refreshSceneId.isNullOrBlank()) {
            viewModel.refreshSingleScene(refreshSceneId, serverUrl, apiKey, username, password)
        }
    }

    var isInitialSearch by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(searchQueryText) {
        if (isInitialSearch) {
            isInitialSearch = false
            return@LaunchedEffect
        }
        delay(400.milliseconds)
        viewModel.searchScenes(searchQueryText, serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId)
    }

    val videoListItems = remember(state.scenes, serverUrl, apiKey) {
        state.scenes.map { scene ->
            val rawPreview = scene.paths.preview ?: ""
            val previewUrl = if (rawPreview.isNotBlank()) fixStashMediaUrl(rawPreview, serverUrl, apiKey) else null
            val rawThumb = scene.paths.screenshot ?: ""
            val thumbUrl = if (rawThumb.isNotBlank()) fixStashMediaUrl(rawThumb, serverUrl, apiKey) else null
            val durationSec = com.github.damontecres.stashapp.mobile.util.parseDurationSeconds(scene.files.firstOrNull()?.videoFile?.duration)
            val studioName = scene.studio?.name
            val dateStr = formatSceneDate(scene.date ?: scene.files.firstOrNull()?.videoFile?.mod_time?.toString())

            val subtitleText = when {
                !studioName.isNullOrBlank() && dateStr.isNotBlank() -> "$studioName • $dateStr"
                !studioName.isNullOrBlank() -> studioName
                else -> dateStr
            }

            VideoListItem(
                id = scene.id,
                title = scene.titleOrFilename,
                subtitle = subtitleText,
                thumbnailUri = thumbUrl,
                previewUri = previewUrl,
                durationLabel = formatDuration(durationSec),
                aspectRatio = 16f / 9f
            )
        }
    }

    val listState = rememberVideoListState(
        gridState = gridState,
        config = VideoListDefaults.config()
    )

    Box(modifier = Modifier.fillMaxSize()) {
        VideoListScreen(
            items = videoListItems,
            state = listState,
            pagination = VideoListPagination(
                totalItemCount = state.totalCount,
                hasMore = state.canLoadMore,
                isLoadingMore = state.isFetchingNextPage,
                onLoadMore = {
                    if (state.canLoadMore && !state.isFetchingNextPage) {
                        viewModel.loadNextPage(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId)
                    }
                }
            ),
            fastScroll = VideoListFastScroll(
                onJumpToIndex = { targetIndex: Int -> }
            ),
            thumbnailOverlays = VideoListThumbnailOverlays(
                topStart = { item, _ ->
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
                topEnd = { item, _ ->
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
                bottomStart = { item, _ ->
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
                bottomEnd = { item, _ ->
                    val scene = state.scenes.find { it.id == item.id }
                    val resumeSec = scene?.resume_time ?: 0.0
                    val totalSec = scene?.files?.firstOrNull()?.videoFile?.duration ?: 0.0
                    val watchProgress = if (totalSec > 0.0 && resumeSec > 5.0 && resumeSec < totalSec - 10.0) {
                        (resumeSec / totalSec).toFloat().coerceIn(0f, 1f)
                    } else 0f

                    Column(horizontalAlignment = Alignment.End) {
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
                        if (watchProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { watchProgress },
                                modifier = Modifier
                                    .width(60.dp)
                                    .height(3.dp)
                                    .padding(end = 6.dp, bottom = 2.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = Color.Black.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            ),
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showFilterSheet = true }) {
                        FilterIcon()
                    }
                    IconButton(
                        onClick = {
                            viewModel.toggleSortDirection(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId)
                        }
                    ) {
                        DirectionArrowIcon(isDescending = state.activeDirection == SortDirectionEnum.DESC)
                    }
                }
            },
            overflowMenuSlot = { dismiss ->
                DropdownMenuItem(
                    text = { Text("Play All") },
                    onClick = {
                        dismiss()
                        viewModel.fetchAllMatchingScenes(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId) { allScenes ->
                            onPlayAll(allScenes)
                        }
                    }
                )
                DropdownMenuItem(
                    text = { Text("Shuffle") },
                    onClick = {
                        dismiss()
                        viewModel.fetchAllMatchingScenes(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId) { allScenes ->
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
                    "rating" to "Rating",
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
                            viewModel.selectSortField(optionKey, serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId)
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
            onItemClick = { item ->
                val scene = state.scenes.find { it.id == item.id }
                if (scene != null) {
                    onSceneClick(scene)
                }
            },
            bottomOverlaySlot = { scrollInfo ->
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
                                text = "Item ${scrollInfo.currentVisibleItemIndex + 1} of ${state.totalCount} scenes",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (showFilterSheet) {
            SceneFilterBottomSheet(
                initialFilter = advancedFilter,
                onApplyFilter = { newFilter ->
                    advancedFilter = newFilter
                    viewModel.refresh(serverUrl, apiKey, username, password, playlist?.savedFilter, tagId, performerId, studioId, groupId, advancedFilter)
                },
                onDismiss = { showFilterSheet = false }
            )
        }
    }
}

private fun formatYearMonthLabel(rawDateStr: String?): String {
    if (rawDateStr.isNullOrBlank()) return "N/A"
    return try {
        val clean = rawDateStr.take(10)
        val parts = clean.split("-")
        if (parts.size >= 2) {
            val year = parts[0]
            val monthNum = parts[1].toIntOrNull() ?: 1
            val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val monthName = monthNames.getOrElse((monthNum - 1).coerceIn(0, 11)) { "Jan" }
            "$monthName $year"
        } else {
            rawDateStr.take(7)
        }
    } catch (_: Exception) {
        rawDateStr.take(7)
    }
}

private fun formatFastScrollbarLabel(
    item: VideoListItem,
    scene: SlimSceneData?,
    activeSort: String,
    index: Int
): String {
    return when (activeSort) {
        "title", "path" -> {
            val firstChar = item.title.trimStart().firstOrNull()?.uppercaseChar() ?: '#'
            if (firstChar in 'A'..'Z') "$firstChar" else "#"
        }
        "date", "file_mod_time", "created_at", "updated_at", "last_played_at" -> {
            val rawDate = when (activeSort) {
                "file_mod_time" -> scene?.files?.firstOrNull()?.videoFile?.mod_time?.toString()
                "date" -> scene?.date
                else -> scene?.files?.firstOrNull()?.videoFile?.mod_time?.toString() ?: scene?.date
            }
            formatYearMonthLabel(rawDate)
        }
        "rating", "rating100" -> {
            val rating = scene?.rating100
            if (rating != null && rating > 0) "${rating / 10 * 10}s" else "Unrated"
        }
        "o_counter" -> {
            val oCount = scene?.o_counter ?: scene?.o_history?.size ?: 0
            when {
                oCount == 0 -> "0 Os"
                oCount in 1..5 -> "1-5 Os"
                oCount in 6..9 -> "6-9 Os"
                else -> "10+ Os"
            }
        }
        "play_count" -> {
            val plays = scene?.play_count ?: scene?.play_history?.size ?: 0
            when {
                plays == 0 -> "0 plays"
                plays in 1..5 -> "1-5 plays"
                plays in 6..9 -> "6-9 plays"
                else -> "10+ plays"
            }
        }
        "duration" -> {
            val durSec = com.github.damontecres.stashapp.mobile.util.parseDurationSeconds(scene?.files?.firstOrNull()?.videoFile?.duration)
            when {
                durSec < 300 -> "< 5m"
                durSec < 900 -> "5-15m"
                durSec < 1800 -> "15-30m"
                durSec < 3600 -> "30-60m"
                else -> "> 1h"
            }
        }
        "filesize" -> {
            val rawSize = scene?.files?.firstOrNull()?.videoFile?.size
            val bytes = when (rawSize) {
                is Number -> rawSize.toLong()
                is String -> rawSize.toLongOrNull() ?: 0L
                else -> 0L
            }
            val mb = bytes / (1024 * 1024)
            when {
                mb < 500 -> "< 500MB"
                mb < 1000 -> "500MB-1GB"
                mb < 2000 -> "1GB-2GB"
                else -> "> 2GB"
            }
        }
        else -> "${index + 1}"
    }
}
