package com.github.damontecres.stashapp.mobile.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apollographql.apollo.api.Optional
import com.github.damontecres.stashapp.mobile.api.CreatePerformerMutation
import com.github.damontecres.stashapp.mobile.api.CreateTagMutation
import com.github.damontecres.stashapp.mobile.api.FindPerformersQuery
import com.github.damontecres.stashapp.mobile.api.FindTagsQuery
import com.github.damontecres.stashapp.mobile.api.SceneAddPlayCountMutation
import com.github.damontecres.stashapp.mobile.api.SceneSaveActivityMutation
import com.github.damontecres.stashapp.mobile.api.UpdateSceneMutation
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.api.type.PerformerCreateInput
import com.github.damontecres.stashapp.mobile.api.type.SceneUpdateInput
import com.github.damontecres.stashapp.mobile.api.type.TagCreateInput
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import com.github.damontecres.stashapp.mobile.net.requireData
import com.github.damontecres.stashapp.mobile.net.throwIfError
import com.github.damontecres.stashapp.mobile.net.toGraphQLUserMessage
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

data class ScenePlayerState(
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saveSuccess: Boolean = false,
    val tagSuggestions: List<FindTagsQuery.Tag> = emptyList(),
    val performerSuggestions: List<FindPerformersQuery.Performer> = emptyList()
)

class ScenePlayerViewModel : ViewModel() {
    private val _state = MutableStateFlow(ScenePlayerState())
    val state: StateFlow<ScenePlayerState> = _state.asStateFlow()

    private var tagSearchJob: Job? = null
    private var performerSearchJob: Job? = null

    fun recordSceneActivity(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        sceneId: String,
        positionMs: Long,
        durationMs: Long
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val resumeTimeSec = (positionMs / 1000.0).coerceAtLeast(0.0)
                val playDurationSec = if (durationMs > 0) durationMs / 1000.0 else null

                val response = apolloClient.mutation(
                    SceneSaveActivityMutation(
                        scene_id = sceneId,
                        resume_time = resumeTimeSec,
                        play_duration = playDurationSec
                    )
                ).execute()
                response.throwIfError("Failed to record scene activity")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to record scene activity")
            }
        }
    }

    fun incrementPlayCount(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        sceneId: String,
        timestampIso: String? = null,
        onSuccess: (Int) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val nowIso = timestampIso ?: java.time.Instant.now().toString()
                val response = apolloClient.mutation(
                    SceneAddPlayCountMutation(
                        scene_id = sceneId,
                        times = listOf(nowIso)
                    )
                ).execute()

                response.throwIfError("Failed to increment play count")
                val newCount = response.data?.sceneAddPlay?.count
                if (newCount != null) {
                    withContext(Dispatchers.Main) {
                        onSuccess(newCount)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to increment play count")
            }
        }
    }

    fun searchTags(serverUrl: String, apiKey: String, username: String, password: String, query: String) {
        tagSearchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(tagSuggestions = emptyList()) }
            return
        }
        tagSearchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val response = apolloClient.query(
                    FindTagsQuery(
                        filter = FindFilterType(q = Optional.present(query)),
                        tag_filter = null,
                        ids = null
                    )
                ).execute()
                val tags = response.requireData("Failed to search tags").findTags.tags
                _state.update { it.copy(tagSuggestions = tags) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to search tags")
            }
        }
    }

    fun searchPerformers(serverUrl: String, apiKey: String, username: String, password: String, query: String) {
        performerSearchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(performerSuggestions = emptyList()) }
            return
        }
        performerSearchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)
                val response = apolloClient.query(
                    FindPerformersQuery(
                        filter = FindFilterType(q = Optional.present(query)),
                        performer_filter = null,
                        ids = null
                    )
                ).execute()
                val performers = response.requireData("Failed to search performers").findPerformers.performers
                _state.update { it.copy(performerSuggestions = performers) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to search performers")
            }
        }
    }

    fun getOrCreateTag(
        serverUrl: String,
        apiKey: String,
        username: String,
        password: String,
        tagName: String,
        onResult: (String, String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val trimmed = tagName.trim()
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val searchResponse = apolloClient.query(
                    FindTagsQuery(
                        filter = FindFilterType(q = Optional.present(trimmed)),
                        tag_filter = null,
                        ids = null
                    )
                ).execute()

                val existingTags = searchResponse.requireData("Failed to search tags").findTags.tags
                val match = existingTags.find { it.name.equals(trimmed, ignoreCase = true) }

                if (match != null) {
                    withContext(Dispatchers.Main) {
                        onResult(match.id, match.name)
                    }
                    return@launch
                }

                val mutationResponse = apolloClient.mutation(
                    CreateTagMutation(
                        input = TagCreateInput(name = trimmed)
                    )
                ).execute()

                if (mutationResponse.exception != null) {
                    mutationResponse.throwIfError("Failed to create tag")
                }

                if (mutationResponse.hasErrors()) {
                    val searchAgainResponse = apolloClient.query(
                        FindTagsQuery(
                            filter = FindFilterType(q = Optional.present(trimmed)),
                            tag_filter = null,
                            ids = null
                        )
                    ).execute()
                    val found = searchAgainResponse.requireData("Failed to search tags").findTags.tags
                        .find { it.name.equals(trimmed, ignoreCase = true) }
                    if (found != null) {
                        withContext(Dispatchers.Main) {
                            onResult(found.id, found.name)
                        }
                        return@launch
                    }
                    mutationResponse.throwIfError("Failed to create tag")
                }

                val created = mutationResponse.data?.tagCreate
                if (created != null) {
                    withContext(Dispatchers.Main) {
                        onResult(created.id, created.name)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get or create tag")
                _state.update { it.copy(saveError = e.toGraphQLUserMessage("Failed to create tag")) }
            }
        }
    }

    fun getOrCreatePerformer(
        serverUrl: String,
        apiKey: String,
        username: String,
        password: String,
        performerName: String,
        onResult: (String, String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val trimmed = performerName.trim()
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val searchResponse = apolloClient.query(
                    FindPerformersQuery(
                        filter = FindFilterType(q = Optional.present(trimmed)),
                        performer_filter = null,
                        ids = null
                    )
                ).execute()

                val existingPerformers = searchResponse.requireData("Failed to search performers").findPerformers.performers
                val match = existingPerformers.find { it.name.equals(trimmed, ignoreCase = true) }

                if (match != null) {
                    withContext(Dispatchers.Main) {
                        onResult(match.id, match.name)
                    }
                    return@launch
                }

                val mutationResponse = apolloClient.mutation(
                    CreatePerformerMutation(
                        input = PerformerCreateInput(name = trimmed)
                    )
                ).execute()

                if (mutationResponse.exception != null) {
                    mutationResponse.throwIfError("Failed to create performer")
                }

                if (mutationResponse.hasErrors()) {
                    val searchAgainResponse = apolloClient.query(
                        FindPerformersQuery(
                            filter = FindFilterType(q = Optional.present(trimmed)),
                            performer_filter = null,
                            ids = null
                        )
                    ).execute()
                    val found = searchAgainResponse.requireData("Failed to search performers").findPerformers.performers
                        .find { it.name.equals(trimmed, ignoreCase = true) }
                    if (found != null) {
                        withContext(Dispatchers.Main) {
                            onResult(found.id, found.name)
                        }
                        return@launch
                    }
                    mutationResponse.throwIfError("Failed to create performer")
                }

                val created = mutationResponse.data?.performerCreate
                if (created != null) {
                    withContext(Dispatchers.Main) {
                        onResult(created.id, created.name)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to get or create performer")
                _state.update { it.copy(saveError = e.toGraphQLUserMessage("Failed to create performer")) }
            }
        }
    }

    fun updateScene(
        serverUrl: String,
        apiKey: String,
        username: String = "",
        password: String = "",
        sceneId: String,
        title: String?,
        details: String?,
        rating100: Int?,
        tagIds: List<String>?,
        performerIds: List<String>?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _state.update { it.copy(isSaving = true, saveError = null, saveSuccess = false) }
                val apolloClient = StashMobileClient.createApolloClient(serverUrl, apiKey, username, password)

                val input = SceneUpdateInput(
                    id = sceneId,
                    title = Optional.presentIfNotNull(title),
                    details = Optional.presentIfNotNull(details),
                    rating100 = Optional.presentIfNotNull(rating100),
                    tag_ids = Optional.presentIfNotNull(tagIds),
                    performer_ids = Optional.presentIfNotNull(performerIds)
                )

                val response = apolloClient.mutation(UpdateSceneMutation(input)).execute()
                response.throwIfError("Failed to save scene")

                _state.update { it.copy(isSaving = false, saveSuccess = true, saveError = null) }
                withContext(Dispatchers.Main) {
                    onSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Failed to update scene")
                _state.update { it.copy(isSaving = false, saveError = e.toGraphQLUserMessage("Failed to save scene")) }
            }
        }
    }
}
