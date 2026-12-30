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
import com.github.damontecres.stashapp.mobile.util.FilterParser
import kotlinx.coroutines.Dispatchers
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
            } else null

            val resInput = if (advancedFilter.resolution != null) {
                ResolutionCriterionInput(value = advancedFilter.resolution, modifier = CriterionModifier.EQUALS)
            } else null

            sceneFilter = SceneFilterType(
                rating100 = Optional.presentIfNotNull(ratingInput),
                resolution = Optional.presentIfNotNull(resInput),
                organized = Optional.presentIfNotNull(advancedFilter.organized),
                tags = sceneFilter?.tags ?: Optional.absent(),
                performers = sceneFilter?.performers ?: Optional.absent(),
                studios = sceneFilter?.studios ?: Optional.absent(),
                groups = sceneFilter?.groups ?: Optional.absent()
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
                currentPage = 1,
                canLoadMore = false,
                totalCount = 0,
                activeSort = effectiveSort,
                activeDirection = effectiveDirection,
                searchQuery = effectiveQuery,
                activeKey = filterKey,
                scenes = emptyList(),
                advancedFilter = advancedFilter ?: curr.advancedFilter
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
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

                val allScenes = response.data?.findScenes?.scenes?.map { it.slimSceneData }.orEmpty()
                val totalCount = response.data?.findScenes?.count ?: allScenes.size

                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = if (isExpensiveSort) 2 else 1,
                        canLoadMore = isExpensiveSort && allScenes.size < totalCount,
                        totalCount = totalCount,
                        scenes = allScenes
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to refresh scenes")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.localizedMessage ?: "Failed to load scenes"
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

                val fetched = response.data?.findScenes?.scenes?.firstOrNull()?.slimSceneData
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
        viewModelScope.launch(Dispatchers.IO) {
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

                val allScenes = response.data?.findScenes?.scenes?.map { it.slimSceneData }.orEmpty()
                withContext(Dispatchers.Main) {
                    onReady(allScenes)
                }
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

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isFetchingNextPage = true) }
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

                if (response.hasErrors()) {
                    val err = response.errors?.firstOrNull()?.message ?: "GraphQL error"
                    throw Exception(err)
                }

                val newScenes = response.data?.findScenes?.scenes?.map { it.slimSceneData }.orEmpty()
                val totalCount = response.data?.findScenes?.count ?: 0

                _state.update { curr ->
                    val combined = curr.scenes + newScenes
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = nextPage + 1,
                        canLoadMore = newScenes.isNotEmpty() && combined.size < totalCount,
                        totalCount = totalCount,
                        scenes = combined
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to load scenes page")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.localizedMessage ?: "Failed to load scenes"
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

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isFetchingNextPage = true) }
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

                val newScenes = response.data?.findScenes?.scenes?.map { it.slimSceneData }.orEmpty()
                val totalCount = response.data?.findScenes?.count ?: 0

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
                        scenes = mergedList
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to jump to page $targetPage")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false
                    )
                }
            }
        }
    }
}
