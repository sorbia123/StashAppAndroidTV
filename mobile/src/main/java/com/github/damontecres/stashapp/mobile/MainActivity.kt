package com.github.damontecres.stashapp.mobile

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.github.damontecres.stashapp.mobile.navigation.MobileDestination
import com.github.damontecres.stashapp.mobile.navigation.StashBottomBar
import com.github.damontecres.stashapp.mobile.ui.dashboard.OCountDashboardScreen
import com.github.damontecres.stashapp.mobile.ui.home.AppHomeScreen
import com.github.damontecres.stashapp.mobile.ui.home.SceneHomeScreen
import com.github.damontecres.stashapp.mobile.ui.home.SceneListScreen
import com.github.damontecres.stashapp.mobile.ui.home.YouTubeSceneListScreen
import com.github.damontecres.stashapp.mobile.ui.onboarding.PinSetupScreen
import com.github.damontecres.stashapp.mobile.ui.onboarding.PinUnlockScreen
import com.github.damontecres.stashapp.mobile.ui.onboarding.ServerSetupScreen
import com.github.damontecres.stashapp.mobile.ui.player.ScenePlayerScreen
import com.github.damontecres.stashapp.mobile.ui.player.YouTubeScenePlayerScreen
import com.github.damontecres.stashapp.mobile.ui.settings.GroupManagerScreen
import com.github.damontecres.stashapp.mobile.ui.settings.PerformerManagerScreen
import com.github.damontecres.stashapp.mobile.ui.settings.SettingsScreen
import com.github.damontecres.stashapp.mobile.ui.settings.StudioManagerScreen
import com.github.damontecres.stashapp.mobile.ui.settings.TagManagerScreen
import dev.olshevski.navigation.reimagined.NavBackHandler
import dev.olshevski.navigation.reimagined.NavHost
import dev.olshevski.navigation.reimagined.navigate
import dev.olshevski.navigation.reimagined.pop
import dev.olshevski.navigation.reimagined.popUpTo
import dev.olshevski.navigation.reimagined.rememberNavController
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val isAppLockedState = mutableStateOf(false)
    private val pinCodeState = mutableStateOf<String?>(null)
    private lateinit var mobilePrefs: SharedPreferences
    private val pinPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key == "pin_code") {
            val updatedPin = prefs.getString("pin_code", null)
            pinCodeState.value = updatedPin
            if (updatedPin.isNullOrBlank()) {
                isAppLockedState.value = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mobilePrefs = getSharedPreferences("stash_mobile_prefs", Context.MODE_PRIVATE)
        mobilePrefs.registerOnSharedPreferenceChangeListener(pinPrefListener)
        val allowScreenshots = mobilePrefs.getBoolean("allow_screenshots", false)
        if (allowScreenshots) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }

        lockIfPinConfigured()

        setContent {
            val sharedPrefs = remember { getSharedPreferences("stash_mobile_prefs", Context.MODE_PRIVATE) }
            var allowScreenshots by remember {
                mutableStateOf(sharedPrefs.getBoolean("allow_screenshots", false))
            }

            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000)
                    val currentAllow = sharedPrefs.getBoolean("allow_screenshots", false)
                    if (currentAllow) {
                        val enabledAt = sharedPrefs.getLong("allow_screenshots_timestamp", System.currentTimeMillis())
                        val elapsed = System.currentTimeMillis() - enabledAt
                        if (elapsed >= 10 * 60 * 1000L) {
                            sharedPrefs.edit()
                                .putBoolean("allow_screenshots", false)
                                .remove("allow_screenshots_timestamp")
                                .apply()
                            allowScreenshots = false
                            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                }
            }

            val systemInDark = isSystemInDarkTheme()
            var currentThemeMode by remember {
                mutableStateOf(sharedPrefs.getString("app_theme", "system") ?: "system")
            }

            val isDark = when (currentThemeMode) {
                "light" -> false
                "dark" -> true
                else -> systemInDark
            }

            val colorScheme = if (isDark) darkColorScheme() else lightColorScheme()

            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var serverUrl by remember {
                        mutableStateOf(sharedPrefs.getString("server_url", "") ?: "")
                    }
                    var apiKey by remember {
                        mutableStateOf(sharedPrefs.getString("api_key", "") ?: "")
                    }
                    var username by remember {
                        mutableStateOf(sharedPrefs.getString("username", "") ?: "")
                    }
                    var password by remember {
                        mutableStateOf(sharedPrefs.getString("password", "") ?: "")
                    }
                    var isServerConfigured by remember {
                        mutableStateOf(serverUrl.isNotBlank())
                    }
                    val currentPin by pinCodeState
                    var isPinConfigured by remember {
                        mutableStateOf(!currentPin.isNullOrBlank())
                    }
                    val isLocked by isAppLockedState
                    val shouldShowPinUnlock = isServerConfigured && isLocked && !currentPin.isNullOrBlank()

                    val tagListState = rememberLazyListState()
                    val performerListState = rememberLazyListState()
                    val playlistListState = rememberLazyListState()
                    val tagGridState = rememberLazyGridState()
                    val performerGridState = rememberLazyGridState()
                    val playlistGridState = rememberLazyGridState()

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (shouldShowPinUnlock) {
                            PinUnlockScreen(
                                correctPin = currentPin.orEmpty(),
                                onPinUnlocked = {
                                    isAppLockedState.value = false
                                }
                            )
                        } else {
                            val initialDestination = remember(isServerConfigured, isPinConfigured) {
                                when {
                                    !isServerConfigured -> MobileDestination.ServerSetup
                                    !isPinConfigured -> MobileDestination.PinSetup
                                    else -> MobileDestination.Home
                                }
                            }

                            val navController = rememberNavController<MobileDestination>(startDestination = initialDestination)
                            NavBackHandler(navController)

                            NavHost(controller = navController) { destination ->
                                when (destination) {
                                    is MobileDestination.ServerSetup -> {
                                        ServerSetupScreen(
                                            initialServerUrl = serverUrl,
                                            initialApiKey = apiKey,
                                            initialUsername = username,
                                            initialPassword = password,
                                            onServerConfigured = { newUrl, newKey, newUsername, newPassword ->
                                                serverUrl = newUrl
                                                apiKey = newKey
                                                username = newUsername
                                                password = newPassword
                                                sharedPrefs.edit()
                                                    .putString("server_url", newUrl)
                                                    .putString("api_key", newKey)
                                                    .putString("username", newUsername)
                                                    .putString("password", newPassword)
                                                    .apply()
                                                isServerConfigured = true
                                                isPinConfigured = !currentPin.isNullOrBlank()
                                                navController.popUpTo { true }
                                                val nextDest = if (!currentPin.isNullOrBlank()) MobileDestination.Home else MobileDestination.PinSetup
                                                navController.navigate(nextDest)
                                            }
                                        )
                                    }
                                    is MobileDestination.PinSetup -> {
                                        PinSetupScreen(
                                            onPinConfigured = { pin ->
                                                pinCodeState.value = pin
                                                sharedPrefs.edit()
                                                    .putString("pin_code", pin)
                                                    .putBoolean("pin_setup_done", true)
                                                    .apply()
                                                isPinConfigured = true
                                                isAppLockedState.value = false
                                                navController.popUpTo { true }
                                                navController.navigate(MobileDestination.Home)
                                            }
                                        )
                                    }
                                    is MobileDestination.PinUnlock -> {
                                        PinUnlockScreen(
                                            correctPin = currentPin.orEmpty(),
                                            onPinUnlocked = {
                                                isAppLockedState.value = false
                                                navController.popUpTo { true }
                                                navController.navigate(MobileDestination.Home)
                                            }
                                        )
                                    }
                                    is MobileDestination.Home -> {
                                        AppHomeScreen(
                                            serverUrl = serverUrl,
                                            onNavigateToPlaylists = { navController.navigate(MobileDestination.Playlists) },
                                            onNavigateToOAnalytics = { navController.navigate(MobileDestination.OAnalytics) },
                                            onNavigateToTags = { navController.navigate(MobileDestination.TagManager) },
                                            onNavigateToPerformers = { navController.navigate(MobileDestination.PerformerManager) },
                                            onNavigateToStudios = { navController.navigate(MobileDestination.StudioManager) },
                                            onNavigateToGroups = { navController.navigate(MobileDestination.GroupManager) },
                                            onNavigateToSettings = { navController.navigate(MobileDestination.Settings) }
                                        )
                                    }
                                    is MobileDestination.Playlists -> {
                                        SceneHomeScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onBack = { navController.pop() },
                                            onPlaylistSelected = { playlist ->
                                                navController.navigate(MobileDestination.PlaylistDetails(playlist))
                                            }
                                        )
                                    }
                                    is MobileDestination.PlaylistDetails -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeSceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = destination.playlist,
                                                gridState = playlistGridState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = shuffled, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        } else {
                                            SceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = destination.playlist,
                                                listState = playlistListState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = shuffled, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    is MobileDestination.TagManager -> {
                                        TagManagerScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onBack = { navController.pop() },
                                            onTagClick = { tagId, tagName ->
                                                navController.navigate(MobileDestination.TagScenes(tagId, tagName))
                                            }
                                        )
                                    }
                                    is MobileDestination.TagScenes -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeSceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                tagId = destination.tagId,
                                                gridState = tagGridState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = shuffled, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        } else {
                                            SceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                tagId = destination.tagId,
                                                listState = tagListState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    is MobileDestination.PerformerManager -> {
                                        PerformerManagerScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onBack = { navController.pop() },
                                            onPerformerClick = { performerId, performerName ->
                                                navController.navigate(MobileDestination.PerformerScenes(performerId, performerName))
                                            }
                                        )
                                    }
                                    is MobileDestination.PerformerScenes -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeSceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                performerId = destination.performerId,
                                                gridState = performerGridState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        } else {
                                            SceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                performerId = destination.performerId,
                                                listState = performerListState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    is MobileDestination.StudioManager -> {
                                        StudioManagerScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onBack = { navController.pop() },
                                            onStudioClick = { studioId, studioName ->
                                                navController.navigate(MobileDestination.StudioScenes(studioId, studioName))
                                            }
                                        )
                                    }
                                    is MobileDestination.StudioScenes -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeSceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                studioId = destination.studioId,
                                                gridState = playlistGridState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        } else {
                                            SceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                studioId = destination.studioId,
                                                listState = playlistListState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    is MobileDestination.GroupManager -> {
                                        GroupManagerScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onBack = { navController.pop() },
                                            onGroupClick = { groupId, groupName ->
                                                navController.navigate(MobileDestination.GroupScenes(groupId, groupName))
                                            }
                                        )
                                    }
                                    is MobileDestination.GroupScenes -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeSceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                groupId = destination.groupId,
                                                gridState = playlistGridState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        } else {
                                            SceneListScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                playlist = null,
                                                groupId = destination.groupId,
                                                listState = playlistListState,
                                                onBack = { navController.pop() },
                                                onSceneClick = { scene ->
                                                    navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                                },
                                                onPlayAll = { scenes ->
                                                    scenes.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                },
                                                onPlayRandom = { scenes ->
                                                    val shuffled = scenes.shuffled()
                                                    shuffled.firstOrNull()?.let { firstScene ->
                                                        navController.navigate(MobileDestination.ScenePlayer(scene = firstScene, playQueue = scenes, initialIndex = 0))
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    is MobileDestination.OAnalytics -> {
                                        OCountDashboardScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            onNavigateBack = { navController.pop() },
                                            onSceneClick = { scene ->
                                                navController.navigate(MobileDestination.ScenePlayer(scene = scene, playQueue = listOf(scene), initialIndex = 0))
                                            }
                                        )
                                    }
                                    is MobileDestination.Settings -> {
                                        SettingsScreen(
                                            serverUrl = serverUrl,
                                            apiKey = apiKey,
                                            username = username,
                                            password = password,
                                            currentTheme = currentThemeMode,
                                            onThemeSelected = { newMode ->
                                                currentThemeMode = newMode
                                            },
                                            onBack = { navController.pop() },
                                            onServerReconfigured = { _, _, _, _ ->
                                                isServerConfigured = false
                                                navController.popUpTo { true }
                                                navController.navigate(MobileDestination.ServerSetup)
                                            }
                                        )
                                    }
                                    is MobileDestination.ScenePlayer -> {
                                        val useYouTubePlayer = sharedPrefs.getBoolean("use_youtube_player", true)
                                        if (useYouTubePlayer) {
                                            YouTubeScenePlayerScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                scene = destination.scene,
                                                playQueue = destination.playQueue,
                                                initialIndex = destination.initialIndex,
                                                onBack = { navController.pop() }
                                            )
                                        } else {
                                            ScenePlayerScreen(
                                                serverUrl = serverUrl,
                                                apiKey = apiKey,
                                                username = username,
                                                password = password,
                                                scene = destination.scene,
                                                playQueue = destination.playQueue,
                                                initialIndex = destination.initialIndex,
                                                onBack = { navController.pop() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        lockIfPinConfigured()
        super.onPause()
    }

    override fun onStop() {
        lockIfPinConfigured()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        val allowScreenshots = mobilePrefs.getBoolean("allow_screenshots", false)
        if (allowScreenshots) {
            val enabledAt = mobilePrefs.getLong("allow_screenshots_timestamp", System.currentTimeMillis())
            val elapsed = System.currentTimeMillis() - enabledAt
            val timeoutMs = 10 * 60 * 1000L
            if (elapsed >= timeoutMs) {
                mobilePrefs.edit()
                    .putBoolean("allow_screenshots", false)
                    .remove("allow_screenshots_timestamp")
                    .apply()
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        } else {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        lockIfPinConfigured()
    }

    override fun onDestroy() {
        mobilePrefs.unregisterOnSharedPreferenceChangeListener(pinPrefListener)
        super.onDestroy()
    }

    private fun lockIfPinConfigured() {
        val savedPin = mobilePrefs.getString("pin_code", null)
        pinCodeState.value = savedPin
        isAppLockedState.value = !savedPin.isNullOrBlank()
    }
}
