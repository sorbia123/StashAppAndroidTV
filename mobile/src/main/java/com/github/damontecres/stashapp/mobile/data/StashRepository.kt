package com.github.damontecres.stashapp.mobile.data

import com.apollographql.apollo.ApolloClient
import com.github.damontecres.stashapp.mobile.api.FindSavedFiltersQuery
import com.github.damontecres.stashapp.mobile.api.FindSceneCountQuery
import com.github.damontecres.stashapp.mobile.api.FindScenesQuery
import com.github.damontecres.stashapp.mobile.api.SceneAddPlayCountMutation
import com.github.damontecres.stashapp.mobile.api.SceneSaveActivityMutation
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.api.type.FilterMode
import com.github.damontecres.stashapp.mobile.api.type.FindFilterType
import com.github.damontecres.stashapp.mobile.api.type.SceneFilterType
import com.github.damontecres.stashapp.mobile.net.StashMobileClient
import com.github.damontecres.stashapp.mobile.net.requireData
import com.github.damontecres.stashapp.mobile.net.throwIfError
import kotlinx.coroutines.flow.Flow

class StashRepository(private val userPreferencesRepository: UserPreferencesRepository) {

    val userPreferencesFlow: Flow<UserPreferences> = userPreferencesRepository.userPreferencesFlow

    private fun getApolloClient(userPrefs: UserPreferences): ApolloClient {
        require(userPrefs.serverUrl.isNotBlank()) { "Server URL is required" }
        return StashMobileClient.createApolloClient(
            serverUrl = userPrefs.serverUrl,
            apiKey = userPrefs.apiKey,
            username = userPrefs.username,
            password = userPrefs.password
        )
    }

    suspend fun fetchScenes(
        userPrefs: UserPreferences,
        filter: FindFilterType?,
        sceneFilter: SceneFilterType?,
        ids: List<String>? = null
    ): Pair<List<SlimSceneData>, Int> {
        val client = getApolloClient(userPrefs)
        val response = client.query(
            FindScenesQuery(
                filter = filter,
                scene_filter = sceneFilter,
                ids = ids
            )
        ).execute()

        val data = response.requireData("Failed to fetch scenes")
        val scenes = data.findScenes.scenes.map { it.slimSceneData }
        val count = data.findScenes.count
        return Pair(scenes, count)
    }

    suspend fun fetchSceneCount(
        userPrefs: UserPreferences,
        filter: FindFilterType?,
        sceneFilter: SceneFilterType?,
        ids: List<String>? = null
    ): Int {
        val client = getApolloClient(userPrefs)
        val response = client.query(
            FindSceneCountQuery(
                filter = filter,
                scene_filter = sceneFilter,
                ids = ids
            )
        ).execute()

        val data = response.requireData("Failed to fetch scene count")
        return data.findScenes.count
    }

    suspend fun saveSceneActivity(
        userPrefs: UserPreferences,
        sceneId: String,
        positionMs: Long,
        durationMs: Long
    ) {
        val client = getApolloClient(userPrefs)
        val resumeTimeSec = (positionMs / 1000.0).coerceAtLeast(0.0)
        val playDurationSec = if (durationMs > 0) durationMs / 1000.0 else null

        val response = client.mutation(
            SceneSaveActivityMutation(
                scene_id = sceneId,
                resume_time = resumeTimeSec,
                play_duration = playDurationSec
            )
        ).execute()
        response.throwIfError("Failed to save scene activity")
    }

    suspend fun incrementPlayCount(
        userPrefs: UserPreferences,
        sceneId: String,
        timestampIso: String? = null
    ): Int? {
        val client = getApolloClient(userPrefs)
        val nowIso = timestampIso ?: java.time.Instant.now().toString()
        val response = client.mutation(
            SceneAddPlayCountMutation(
                scene_id = sceneId,
                times = listOf(nowIso)
            )
        ).execute()
        response.throwIfError("Failed to increment play count")
        return response.data?.sceneAddPlay?.count
    }

    suspend fun fetchSavedFilters(userPrefs: UserPreferences): List<FindSavedFiltersQuery.FindSavedFilter> {
        val client = getApolloClient(userPrefs)
        val response = client.query(FindSavedFiltersQuery(mode = FilterMode.SCENES)).execute()
        val data = response.requireData("Failed to fetch saved filters")
        return data.findSavedFilters
    }
}
