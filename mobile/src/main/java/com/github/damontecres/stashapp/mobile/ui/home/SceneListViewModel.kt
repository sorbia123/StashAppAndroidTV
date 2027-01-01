package com.github.damontecres.stashapp.mobile.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.FindSavedFiltersQuery
import com.github.damontecres.stashapp.mobile.api.FindScenesQuery
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.api.type.CriterionModifier
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.api.type.IntCriterionInput
import com.github.damontecres.stashapp.mobile.api.type.ResolutionCriterionInput
import com.github.damontecres.stashapp.mobile.api.type.SceneFilterType
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import com.github.damontecres.stashapp.mobile.net.requireData
import com.github.damontecres.stashapp.mobile.net.toGraphQLUserMessage
import com.github.damontecres.stashapp.mobile.util.FilterParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

data class SceneListState(
    val isLoading: Boolean = false,
    val isFetchingNextPage: Boolean = false,
    val canLoadMore: Boolean = true,
    val currentPage: Int = 1,
    val totalCount: Int = 0,
    val activeSort: String = "date",
    val activeDirection: SortDirectionEnum = SortDirectionEnum.DESC,
    val searchQuery: String = "",
    val activeKey: String? = null,
    val scenes: List<SlimSceneData> = emptyList(),
    val error: String? = null,
    val advancedFilter: AdvancedFilterState? = null
)

class SceneListViewModel : ViewModel() {
    private val _state = MutableStateFlow(SceneListState(isLoading = true))
    val state: StateFlow<SceneListState> = _state.asStateFlow()

    var savedScrollIndex: Int = 0
    var savedScrollOffset: Int = 0

    private var refreshJob: Job? = null
    private var loadPageJob: Job? = null
    private var fetchAllJob: Job? = null

    private fun buildSceneFilter(
        savedFilter: FindSavedFiltersQuery.FindSavedFilter?,
        tagId: String?,
        performerId: String?,
        studioId: String?,
        groupId: String?,
        advancedFilter: AdvancedFilterState?
    ): SceneFilterType? {
        val objectFilter = savedFilter?.savedFilter?.object_filter
        var sceneFilter = when {
            performerId != null -> FilterParser.convertSceneFilterType(mapOf("performers" to mapOf("value" to listOf(performerId), "modifier" to "INCLUDES")))
            tagId != null -> FilterParser.convertSceneFilterType(mapOf("tags" to mapOf("value" to listOf(tagId), "modifier" to "INCLUDES")))
            studioId != null -> FilterParser.convertSceneFilterType(mapOf("studios" to mapOf("value" to listOf(studioId), "modifier" to "INCLUDES")))
            groupId != null -> FilterParser.convertSceneFilterType(mapOf("groups" to mapOf("value" to listOf(groupId), "modifier" to "INCLUDES")))
            else -> FilterParser.convertSceneFilterType(objectFilter)
        }

        if (advancedFilter != null) {
            val ratingInput = if (advancedFilter.minRating != null) {
                IntCriterionInput(value = advancedFilter.minRating, modifier = CriterionModifier.GREATER_THAN)
            } else sceneFilter?.rating100?.getOrNull()

            val resInput = if (advancedFilter.resolution != null) {
                ResolutionCriterionInput(value = advancedFilter.resolution, modifier = CriterionModifier.EQUALS)
            } else sceneFilter?.resolution?.getOrNull()

            val minDurSec = advancedFilter.minDurationMinutes?.times(60)
            val maxDurSec = advancedFilter.maxDurationMinutes?.times(60)
            val durationInput = when {
                (minDurSec != null) && (maxDurSec != null) -> IntCriterionInput(
                    value = minDurSec,
                    value2 = Optional.present(maxDurSec),
                    modifier = CriterionModifier.BETWEEN
                )
                minDurSec != null -> IntCriterionInput(value = minDurSec, modifier = CriterionModifier.GREATER_THAN)
                maxDurSec != null -> IntCriterionInput(value = maxDurSec, modifier = CriterionModifier.LESS_THAN)
                else -> sceneFilter?.duration?.getOrNull()
            }

            val oCounterInput = if (advancedFilter.minOCounter != null) {
                IntCriterionInput(value = advancedFilter.minOCounter, modifier = CriterionModifier.GREATER_THAN)
            } else sceneFilter?.o_counter?.getOrNull()

            val organizedValue = advancedFilter.organized ?: sceneFilter?.organized?.getOrNull()

            val hasMarkersValue = when (advancedFilter.hasMarkers) {
                true -> "true"
                false -> "false"
                null -> sceneFilter?.has_markers?.getOrNull()
            }

            val performerFavoriteValue = advancedFilter.performerFavorite ?: sceneFilter?.performer_favorite?.getOrNull()

            sceneFilter = SceneFilterType(
                AND = sceneFilter?.AND ?: Optional.absent(),
                OR = sceneFilter?.OR ?: Optional.absent(),
                NOT = sceneFilter?.NOT ?: Optional.absent(),
                performers = sceneFilter?.performers ?: Optional.absent(),
                tags = sceneFilter?.tags ?: Optional.absent(),
                studios = sceneFilter?.studios ?: Optional.absent(),
                groups = sceneFilter?.groups ?: Optional.absent(),
                movies = sceneFilter?.movies ?: Optional.absent(),
                galleries = sceneFilter?.galleries ?: Optional.absent(),
                rating100 = Optional.presentIfNotNull(ratingInput),
                o_counter = Optional.presentIfNotNull(oCounterInput),
                play_count = sceneFilter?.play_count ?: Optional.absent(),
                play_duration = sceneFilter?.play_duration ?: Optional.absent(),
                duration = Optional.presentIfNotNull(durationInput),
                date = sceneFilter?.date ?: Optional.absent(),
                created_at = sceneFilter?.created_at ?: Optional.absent(),
                updated_at = sceneFilter?.updated_at ?: Optional.absent(),
                last_played_at = sceneFilter?.last_played_at ?: Optional.absent(),
                organized = Optional.presentIfNotNull(organizedValue),
                has_markers = Optional.presentIfNotNull(hasMarkersValue),
                is_missing = sceneFilter?.is_missing ?: Optional.absent(),
                title = sceneFilter?.title ?: Optional.absent(),
                code = sceneFilter?.code ?: Optional.absent(),
                details = sceneFilter?.details ?: Optional.absent(),
                director = sceneFilter?.director ?: Optional.absent(),
                url = sceneFilter?.url ?: Optional.absent(),
                path = sceneFilter?.path ?: Optional.absent(),
                resolution = Optional.presentIfNotNull(resInput),
                orientation = sceneFilter?.orientation ?: Optional.absent(),
                framerate = sceneFilter?.framerate ?: Optional.absent(),
                bitrate = sceneFilter?.bitrate ?: Optional.absent(),
                file_count = sceneFilter?.file_count ?: Optional.absent(),
                video_codec = sceneFilter?.video_codec ?: Optional.absent(),
                audio_codec = sceneFilter?.audio_codec ?: Optional.absent(),
                oshash = sceneFilter?.oshash ?: Optional.absent(),
                checksum = sceneFilter?.checksum ?: Optional.absent(),
                phash_distance = sceneFilter?.phash_distance ?: Optional.absent(),
                duplicated = sceneFilter?.duplicated ?: Optional.absent(),
                tag_count = sceneFilter?.tag_count ?: Optional.absent(),
                performer_tags = sceneFilter?.performer_tags ?: Optional.absent(),
                performer_favorite = Optional.presentIfNotNull(performerFavoriteValue),
                performer_age = sceneFilter?.performer_age ?: Optional.absent(),
                performer_count = sceneFilter?.performer_count ?: Optional.absent()
            )
        }
        return sceneFilter
    }

    fun refresh(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null,
        advancedFilter: AdvancedFilterState? = null
    ) {
        val savedFind = savedFilter?.savedFilter?.find_filter
        val filterKey = "${savedFilter?.savedFilter?.id ?: savedFilter?.savedFilter?.name}_${tagId}_${performerId}_${studioId}_${groupId}"

        val isNewKey = _state.value.activeKey != filterKey
        val effectiveSort = if (isNewKey) (savedFind?.sort ?: "date") else _state.value.activeSort
        val effectiveDirection = if (isNewKey) (savedFind?.direction ?: SortDirectionEnum.DESC) else _state.value.activeDirection
        val effectiveQuery = if (isNewKey) (savedFind?.q ?: "") else _state.value.searchQuery

        savedScrollIndex = 0
        savedScrollOffset = 0

        _state.update { curr ->
            curr.copy(
                isLoading = true,
                isFetchingNextPage = false,
                currentPage = 1,
                canLoadMore = false,
                totalCount = 0,
                activeSort = effectiveSort,
                activeDirection = effectiveDirection,
                searchQuery = effectiveQuery,
                activeKey = filterKey,
                scenes = emptyList(),
                error = null,
                advancedFilter = advancedFilter ?: curr.advancedFilter
            )
        }

        refreshJob?.cancel()
        loadPageJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val currentAdvanced = _state.value.advancedFilter
                val sceneFilter = buildSceneFilter(savedFilter, tagId, performerId, studioId, groupId, currentAdvanced)

                val currentSort = _state.value.activeSort
                val currentDirection = _state.value.activeDirection
                val currentQuery = _state.value.searchQuery.ifBlank { savedFind?.q }

                val isExpensiveSort = currentSort in setOf("play_count", "o_counter", "last_played_at", "last_o_at", "performer_count", "tag_count")
                val perPageLimit = if (isExpensiveSort) 20 else -1

                val findFilter = FindFilterType(
                    q = if (!currentQuery.isNullOrBlank()) Optional.present(currentQuery) else Optional.absent(),
                    sort = Optional.present(currentSort),
                    direction = Optional.present(currentDirection),
                    page = if (isExpensiveSort) Optional.present(1) else Optional.absent(),
                    per_page = Optional.present(perPageLimit)
                )

                val response = apolloClient.query(
                    FindScenesQuery(
                        filter = findFilter,
                        scene_filter = sceneFilter,
                        ids = null
                    )
                ).execute()

                val data = response.requireData("Failed to load scenes")
                val allScenes = data.findScenes.scenes.map { it.slimSceneData }
                val totalCount = data.findScenes.count

                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = if (isExpensiveSort) 2 else 1,
                        canLoadMore = isExpensiveSort && allScenes.size < totalCount,
                        totalCount = totalCount,
                        scenes = allScenes,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh scenes")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.toGraphQLUserMessage("Failed to load scenes")
                    )
                }
            }
        }
    }

    fun refreshSingleScene(
        sceneId: String,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val response = apolloClient.query(
                    FindScenesQuery(
                        filter = FindFilterType(per_page = Optional.present(1)),
                        scene_filter = null,
                        ids = listOf(sceneId)
                    )
                ).execute()

                val fetched = response.requireData("Failed to refresh scene").findScenes.scenes.firstOrNull()?.slimSceneData
                if (fetched != null) {
                    _state.update { curr ->
                        val currentList = curr.scenes.toMutableList()
                        val idx = currentList.indexOfFirst { it.id == fetched.id }
                        if (idx != -1) {
                            currentList[idx] = fetched
                        }
                        curr.copy(scenes = currentList)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh single scene $sceneId")
            }
        }
    }

    fun selectSortField(
        sortField: String,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null
    ) {
        _state.update { curr ->
            curr.copy(
                activeSort = sortField,
                isLoading = true,
                scenes = emptyList()
            )
        }
        refresh(serverUrl, apiKey, username, password, savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)
    }

    fun toggleSortDirection(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null
    ) {
        val newDirection = if (_state.value.activeDirection == SortDirectionEnum.DESC) SortDirectionEnum.ASC else SortDirectionEnum.DESC
        _state.update { curr ->
            curr.copy(
                activeDirection = newDirection,
                isLoading = true,
                scenes = emptyList()
            )
        }
        refresh(serverUrl, apiKey, username, password, savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)
    }

    fun searchScenes(
        query: String,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null
    ) {
        _state.update { curr ->
            curr.copy(
                searchQuery = query,
                isLoading = true,
                scenes = emptyList()
            )
        }
        refresh(serverUrl, apiKey, username, password, savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)
    }

    fun fetchAllMatchingScenes(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null,
        onReady: (List<SlimSceneData>) -> Unit
    ) {
        fetchAllJob?.cancel()
        fetchAllJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val savedFind = savedFilter?.savedFilter?.find_filter
                val sceneFilter = buildSceneFilter(savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)

                val effectiveSort = _state.value.activeSort
                val effectiveDirection = _state.value.activeDirection
                val effectiveQuery = _state.value.searchQuery.ifBlank { savedFind?.q }

                val findFilter = FindFilterType(
                    q = if (!effectiveQuery.isNullOrBlank()) Optional.present(effectiveQuery) else Optional.absent(),
                    sort = Optional.present(effectiveSort),
                    direction = Optional.present(effectiveDirection),
                    per_page = Optional.present(-1)
                )

                val response = apolloClient.query(
                    FindScenesQuery(
                        filter = findFilter,
                        scene_filter = sceneFilter,
                        ids = null
                    )
                ).execute()

                val allScenes = response.requireData("Failed to load playback queue").findScenes.scenes.map { it.slimSceneData }
                withContext(Dispatchers.Main) {
                    onReady(allScenes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to fetch all matching scenes for playback queue")
                withContext(Dispatchers.Main) {
                    onReady(_state.value.scenes)
                }
            }
        }
    }

    fun loadNextPage(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null
    ) {
        if (_state.value.isFetchingNextPage || !_state.value.canLoadMore) return

        loadPageJob?.cancel()
        loadPageJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isFetchingNextPage = true, error = null) }
                val nextPage = _state.value.currentPage
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val savedFind = savedFilter?.savedFilter?.find_filter
                val sceneFilter = buildSceneFilter(savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)

                val effectiveSort = _state.value.activeSort
                val effectiveDirection = _state.value.activeDirection
                val effectiveQuery = _state.value.searchQuery.ifBlank { savedFind?.q }

                val findFilter = FindFilterType(
                    q = if (!effectiveQuery.isNullOrBlank()) Optional.present(effectiveQuery) else Optional.absent(),
                    sort = Optional.present(effectiveSort),
                    direction = Optional.present(effectiveDirection),
                    page = Optional.present(nextPage),
                    per_page = Optional.present(20)
                )

                val response = apolloClient.query(
                    FindScenesQuery(
                        filter = findFilter,
                        scene_filter = sceneFilter,
                        ids = null
                    )
                ).execute()

                val data = response.requireData("Failed to load scenes")
                val newScenes = data.findScenes.scenes.map { it.slimSceneData }
                val totalCount = data.findScenes.count

                _state.update { curr ->
                    val combined = (curr.scenes + newScenes).distinctBy { it.id }
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = nextPage + 1,
                        canLoadMore = newScenes.isNotEmpty() && combined.size < totalCount,
                        totalCount = totalCount,
                        scenes = combined,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load scenes page")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.toGraphQLUserMessage("Failed to load scenes")
                    )
                }
            }
        }
    }

    fun jumpToPage(
        targetPage: Int,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        savedFilter: FindSavedFiltersQuery.FindSavedFilter? = null,
        tagId: String? = null,
        performerId: String? = null,
        studioId: String? = null,
        groupId: String? = null
    ) {
        if (_state.value.isFetchingNextPage) return

        loadPageJob?.cancel()
        loadPageJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isFetchingNextPage = true, error = null) }
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val savedFind = savedFilter?.savedFilter?.find_filter
                val sceneFilter = buildSceneFilter(savedFilter, tagId, performerId, studioId, groupId, _state.value.advancedFilter)

                val effectiveSort = _state.value.activeSort
                val effectiveDirection = _state.value.activeDirection
                val effectiveQuery = _state.value.searchQuery.ifBlank { savedFind?.q }

                val findFilter = FindFilterType(
                    q = if (!effectiveQuery.isNullOrBlank()) Optional.present(effectiveQuery) else Optional.absent(),
                    sort = Optional.present(effectiveSort),
                    direction = Optional.present(effectiveDirection),
                    page = Optional.present(targetPage),
                    per_page = Optional.present(20)
                )

                val response = apolloClient.query(
                    FindScenesQuery(
                        filter = findFilter,
                        scene_filter = sceneFilter,
                        ids = null
                    )
                ).execute()

                val data = response.requireData("Failed to jump to page $targetPage")
                val newScenes = data.findScenes.scenes.map { it.slimSceneData }
                val totalCount = data.findScenes.count

                _state.update { curr ->
                    val currentMap = curr.scenes.associateBy { it.id }.toMutableMap()
                    newScenes.forEach { currentMap[it.id] = it }
                    val mergedList = currentMap.values.toList()
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = (targetPage + 1).coerceAtMost(maxOf(1, (totalCount + 19) / 20)),
                        canLoadMore = mergedList.size < totalCount,
                        totalCount = totalCount,
                        scenes = mergedList,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to jump to page $targetPage")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.toGraphQLUserMessage("Failed to load page $targetPage")
                    )
                }
            }
        }
    }
}
