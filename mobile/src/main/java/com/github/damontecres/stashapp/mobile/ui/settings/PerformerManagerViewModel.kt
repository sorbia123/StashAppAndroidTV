package com.github.damontecres.stashapp.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.FindPerformersQuery
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.api.type.SortDirectionEnum
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import com.github.damontecres.stashapp.mobile.net.requireData
import com.github.damontecres.stashapp.mobile.net.toGraphQLUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class PerformerManagerState(
    val isLoading: Boolean = false,
    val isFetchingNextPage: Boolean = false,
    val canLoadMore: Boolean = true,
    val currentPage: Int = 1,
    val totalCount: Int = 0,
    val activeSort: String = "name",
    val activeDirection: SortDirectionEnum = SortDirectionEnum.ASC,
    val searchQuery: String = "",
    val performers: List<FindPerformersQuery.Performer> = emptyList(),
    val error: String? = null
)

class PerformerManagerViewModel : ViewModel() {
    private val _state = MutableStateFlow(PerformerManagerState())
    val state: StateFlow<PerformerManagerState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun refresh(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        query: String = _state.value.searchQuery,
        sort: String = _state.value.activeSort,
        direction: SortDirectionEnum = _state.value.activeDirection
    ) {
        loadJob?.cancel()
        _state.value = PerformerManagerState(
            isLoading = true,
            currentPage = 1,
            canLoadMore = true,
            totalCount = 0,
            activeSort = sort,
            activeDirection = direction,
            searchQuery = query,
            performers = emptyList(),
            error = null
        )
        loadNextPage(serverUrl, apiKey, username, password)
    }

    fun updateSearchQuery(
        query: String,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = ""
    ) {
        refresh(serverUrl, apiKey, username, password, query = query)
    }

    fun updateSort(
        sort: String,
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = ""
    ) {
        val newDirection = if (_state.value.activeSort == sort && _state.value.activeDirection == SortDirectionEnum.ASC) {
            SortDirectionEnum.DESC
        } else {
            SortDirectionEnum.ASC
        }
        refresh(serverUrl, apiKey, username, password, query = _state.value.searchQuery, sort = sort, direction = newDirection)
    }

    fun loadNextPage(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = ""
    ) {
        val snapshot = _state.value
        if (snapshot.isFetchingNextPage || !snapshot.canLoadMore) return

        loadJob?.cancel()
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isFetchingNextPage = true, error = null) }
                val current = _state.value
                val nextPage = current.currentPage
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val findFilter = FindFilterType(
                    q = if (current.searchQuery.isNotBlank()) Optional.present(current.searchQuery) else Optional.absent(),
                    sort = Optional.present(current.activeSort),
                    direction = Optional.present(current.activeDirection),
                    page = Optional.present(nextPage),
                    per_page = Optional.present(30)
                )

                val response = apolloClient.query(
                    FindPerformersQuery(
                        filter = findFilter,
                        performer_filter = null,
                        ids = null
                    )
                ).execute()

                val data = response.requireData("Failed to load performers")
                val newPerformers = data.findPerformers.performers
                val totalCount = data.findPerformers.count

                _state.update { curr ->
                    val combined = (curr.performers + newPerformers).distinctBy { it.id }
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        currentPage = nextPage + 1,
                        canLoadMore = newPerformers.isNotEmpty() && combined.size < totalCount,
                        totalCount = totalCount,
                        performers = combined,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load performers page")
                _state.update { curr ->
                    curr.copy(
                        isLoading = false,
                        isFetchingNextPage = false,
                        error = e.toGraphQLUserMessage("Failed to load performers")
                    )
                }
            }
        }
    }
}
