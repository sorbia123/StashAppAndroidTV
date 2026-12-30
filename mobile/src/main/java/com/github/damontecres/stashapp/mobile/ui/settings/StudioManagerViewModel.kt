package com.github.damontecres.stashapp.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.FindStudiosQuery
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class StudioManagerState(
    val isLoading: Boolean = false,
    val studios: List<FindStudiosQuery.Studio> = emptyList(),
    val error: String? = null
)

class StudioManagerViewModel : ViewModel() {
    private val _state = MutableStateFlow(StudioManagerState(isLoading = true))
    val state: StateFlow<StudioManagerState> = _state.asStateFlow()

    fun loadStudios(serverUrl: String, apiKey: String, username: String = "", password: String = "", query: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isLoading = true) }
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val filter = FindFilterType(
                    q = if (query.isNotBlank()) Optional.present(query) else Optional.absent(),
                    per_page = Optional.present(-1)
                )
                val response = apolloClient.query(FindStudiosQuery(filter = filter, studio_filter = null)).execute()
                val list = response.data?.findStudios?.studios.orEmpty()
                _state.update { it.copy(isLoading = false, studios = list) }
            } catch (e: Exception) {
                Timber.e(e, "Failed to load studios")
                _state.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Failed to load studios") }
            }
        }
    }
}
