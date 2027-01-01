package com.github.damontecres.stashapp.mobile.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.FindSavedFiltersQuery
import com.github.damontecres.stashapp.mobile.api.FindSceneCountQuery
import com.github.damontecres.stashapp.mobile.api.type.FilterMode
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import com.github.damontecres.stashapp.mobile.net.requireData
import com.github.damontecres.stashapp.mobile.net.toGraphQLUserMessage
import com.github.damontecres.stashapp.mobile.util.FilterParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

enum class PlaylistSortField {
    NAME,
    SCENE_COUNT
}

data class PlaylistUiItem(
    val id: String,
    val name: String,
    val isPinned: Boolean,
    val isPermanentPinned: Boolean = false,
    val isUserPinned: Boolean = false,
    val sceneCount: Int? = null,
    val savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null
)

data class SceneHomeState(
    val isLoading: Boolean = false,
    val playlists: List<PlaylistUiItem> = emptyList(),
    val activeSortField: PlaylistSortField = PlaylistSortField.NAME,
    val activeDirection: SortDirectionEnum = SortDirectionEnum.ASC,
    val error: String? = null
)

class SceneHomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(SceneHomeState(isLoading = true))
    val state: StateFlow<SceneHomeState> = _state.asStateFlow()

    private var currentServerUrl = ""
    private var currentApiKey = ""
    private var currentUsername = ""
    private var currentPassword = ""
    private var sharedPrefsContext: Context? = null
    private var loadPlaylistsJob: Job? = null
    private var sceneCountsJob: Job? = null

    fun init(
        context: Context,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = ""
    ) {
        sharedPrefsContext = context.applicationContext
        val serverChanged = currentServerUrl != serverUrl ||
            currentApiKey != apiKey ||
            currentUsername != username ||
            currentPassword != password
        currentServerUrl = serverUrl
        currentApiKey = apiKey
        currentUsername = username
        currentPassword = password

        if (serverChanged || _state.value.playlists.isEmpty()) {
            loadPlaylists()
        }
    }

    fun refresh() {
        loadPlaylists()
    }

    fun setSortField(field: PlaylistSortField) {
        _state.update { curr ->
            curr.copy(
                activeSortField = field,
                playlists = sortPlaylists(curr.playlists, field, curr.activeDirection)
            )
        }
    }

    fun toggleSortDirection() {
        _state.update { curr ->
            val newDirection = if (curr.activeDirection == SortDirectionEnum.DESC) SortDirectionEnum.ASC else SortDirectionEnum.DESC
            curr.copy(
                activeDirection = newDirection,
                playlists = sortPlaylists(curr.playlists, curr.activeSortField, newDirection)
            )
        }
    }

    private fun sortPlaylists(
        items: List<PlaylistUiItem>,
        field: PlaylistSortField,
        direction: SortDirectionEnum
    ): List<PlaylistUiItem> {
        val comparator = when (field) {
            PlaylistSortField.NAME -> {
                if (direction == SortDirectionEnum.ASC) {
                    compareBy<PlaylistUiItem> { it.name.lowercase() }
                } else {
                    compareByDescending<PlaylistUiItem> { it.name.lowercase() }
                }
            }
            PlaylistSortField.SCENE_COUNT -> {
                if (direction == SortDirectionEnum.DESC) {
                    compareByDescending<PlaylistUiItem> { it.sceneCount ?: 0 }
                        .thenBy { it.name.lowercase() }
                } else {
                    compareBy<PlaylistUiItem> { it.sceneCount ?: 0 }
                        .thenBy { it.name.lowercase() }
                }
            }
        }

        // Pinned items ALWAYS stay on top
        return items.sortedWith(
            compareByDescending<PlaylistUiItem> { it.isPinned }
                .thenComparing(comparator)
        )
    }

    private fun getPinnedIds(): Set<String> {
        val ctx = sharedPrefsContext ?: return emptySet()
        val prefs = ctx.getSharedPreferences("stash_mobile_prefs", Context.MODE_PRIVATE)
        return prefs.getStringSet("pinned_playlists", emptySet()) ?: emptySet()
    }

    fun togglePin(playlistId: String) {
        val ctx = sharedPrefsContext ?: return
        val prefs = ctx.getSharedPreferences("stash_mobile_prefs", Context.MODE_PRIVATE)
        val currentPinned = getPinnedIds().toMutableSet()

        if (currentPinned.contains(playlistId)) {
            currentPinned.remove(playlistId)
        } else {
            currentPinned.add(playlistId)
        }

        prefs.edit().putStringSet("pinned_playlists", currentPinned).apply()

        _state.update { curr ->
            val updated = curr.playlists.map { item ->
                if (item.id == playlistId) {
                    val isUserPinned = currentPinned.contains(playlistId)
                    item.copy(
                        isUserPinned = isUserPinned,
                        isPinned = item.isPermanentPinned || isUserPinned
                    )
                } else {
                    item
                }
            }
            curr.copy(playlists = sortPlaylists(updated, curr.activeSortField, curr.activeDirection))
        }
    }

    private fun loadPlaylists() {
        if (currentServerUrl.isBlank()) return

        loadPlaylistsJob?.cancel()
        sceneCountsJob?.cancel()
        loadPlaylistsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isLoading = true, error = null) }
                val apolloClient = StashMobileClient.createApolloClient(
                    currentServerUrl,
                    currentApiKey,
                    currentUsername,
                    currentPassword
                )

                val response = apolloClient.query(
                    FindSavedFiltersQuery(mode = FilterMode.SCENES)
                ).execute()

                val savedFilters = response.requireData("Failed to load playlists").findSavedFilters
                val pinnedSet = getPinnedIds()

                val allScenesItem = PlaylistUiItem(
                    id = "all_scenes",
                    name = "All Scenes",
                    isPinned = true,
                    isPermanentPinned = true,
                    savedFilter = null
                )

                val filterItems = savedFilters.map { saved ->
                    val isUserPinned = pinnedSet.contains(saved.savedFilter.id)
                    PlaylistUiItem(
                        id = saved.savedFilter.id,
                        name = saved.savedFilter.name,
                        isPinned = isUserPinned,
                        isUserPinned = isUserPinned,
                        savedFilter = saved
                    )
                }

                val combined = listOf(allScenesItem) + filterItems
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        error = null,
                        playlists = sortPlaylists(combined, curr.activeSortField, curr.activeDirection)
                    )
                }

                // Fetch total scene counts concurrently using a lightweight count-only query
                fetchSceneCounts(apolloClient, combined)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load playlists")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        error = e.toGraphQLUserMessage("Failed to load playlists")
                    )
                }
            }
        }
    }

    private fun fetchSceneCounts(
        apolloClient: ApolloClient,
        items: List<PlaylistUiItem>
    ) {
        sceneCountsJob?.cancel()
        sceneCountsJob = viewModelScope.launch(Dispatchers.IO) {
            val semaphore = Semaphore(MAX_CONCURRENT_COUNT_QUERIES)
            val countsById = coroutineScope {
                items.map { item ->
                    async {
                        semaphore.withPermit {
                            try {
                                val savedFind = item.savedFilter?.savedFilter?.find_filter
                                val objectFilter = item.savedFilter?.savedFilter?.object_filter
                                val sceneFilter = FilterParser.convertSceneFilterType(objectFilter)

                                val findFilter = FindFilterType(
                                    q = if (!savedFind?.q.isNullOrBlank()) Optional.present(savedFind.q) else Optional.absent(),
                                    per_page = Optional.present(1)
                                )

                                val response = apolloClient.query(
                                    FindSceneCountQuery(
                                        filter = findFilter,
                                        scene_filter = sceneFilter,
                                        ids = null
                                    )
                                ).execute()

                                val count = response.requireData("Failed to load count").findScenes.count
                                item.id to count
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.w(e, "Failed to fetch scene count for playlist ${item.id}")
                                item.id to null
                            }
                        }
                    }
                }.awaitAll()
            }.toMap()

            _state.update { curr ->
                val merged = curr.playlists.map { item ->
                    val count = countsById[item.id]
                    if (count != null) item.copy(sceneCount = count) else item
                }
                curr.copy(
                    playlists = sortPlaylists(merged, curr.activeSortField, curr.activeDirection)
                )
            }
        }
    }

    companion object {
        private const val MAX_CONCURRENT_COUNT_QUERIES = 4
    }
}
