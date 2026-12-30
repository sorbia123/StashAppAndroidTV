package com.github.damontecres.stashapp.mobile.navigation

import android.os.Parcelable
import com.github.damontecres.stashapp.mobile.api.fragment.SlimSceneData
import com.github.damontecres.stashapp.mobile.ui.home.PlaylistUiItem
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.RawValue

sealed interface MobileDestination : Parcelable {
    @Parcelize
    data object ServerSetup : MobileDestination

    @Parcelize
    data object PinSetup : MobileDestination

    @Parcelize
    data object PinUnlock : MobileDestination

    @Parcelize
    data object Home : MobileDestination

    @Parcelize
    data object Playlists : MobileDestination

    @Parcelize
    data class PlaylistDetails(val playlist: @RawValue PlaylistUiItem) : MobileDestination

    @Parcelize
    data object OAnalytics : MobileDestination

    @Parcelize
    data object TagManager : MobileDestination

    @Parcelize
    data class TagScenes(val tagId: String, val tagName: String) : MobileDestination

    @Parcelize
    data object PerformerManager : MobileDestination

    @Parcelize
    data class PerformerScenes(val performerId: String, val performerName: String) : MobileDestination

    @Parcelize
    data object StudioManager : MobileDestination

    @Parcelize
    data class StudioScenes(val studioId: String, val studioName: String) : MobileDestination

    @Parcelize
    data object GroupManager : MobileDestination

    @Parcelize
    data class GroupScenes(val groupId: String, val groupName: String) : MobileDestination

    @Parcelize
    data object Settings : MobileDestination

    @Parcelize
    data class ScenePlayer(
        val scene: @RawValue SlimSceneData,
        val playQueue: @RawValue List<SlimSceneData> = emptyList(),
        val initialIndex: Int = 0
    ) : MobileDestination
}
