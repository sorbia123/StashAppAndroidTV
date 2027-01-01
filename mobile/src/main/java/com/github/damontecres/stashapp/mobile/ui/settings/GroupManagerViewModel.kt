package com.github.damontecres.stashapp.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.FindGroupsQuery
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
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

data class GroupManagerState(
    val isLoading: Boolean = false,
    val groups: List<FindGroupsQuery.Group> = emptyList(),
    val error: String? = null
)

class GroupManagerViewModel : ViewModel() {
    private val _state = MutableStateFlow(GroupManagerState(isLoading = true))
    val state: StateFlow<GroupManagerState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun loadGroups(serverUrl: String, apiKey: String, username: String = "", password: String = "", query: String = "") {
        loadJob?.cancel()
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isLoading = true, error = null) }
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val filter = FindFilterType(
                    q = if (query.isNotBlank()) Optional.present(query) else Optional.absent(),
                    per_page = Optional.present(-1)
                )
                val response = apolloClient.query(FindGroupsQuery(filter = filter, group_filter = null)).execute()
                val list = response.requireData("Failed to load groups").findGroups.groups
                _state.update { it.copy(isLoading = false, groups = list, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to load groups")
                _state.update { it.copy(isLoading = false, error = e.toGraphQLUserMessage("Failed to load groups")) }
            }
        }
    }
}
