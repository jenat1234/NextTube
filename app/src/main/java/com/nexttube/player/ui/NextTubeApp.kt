package com.nexttube.player.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nexttube.player.AppContainer
import com.nexttube.player.domain.model.SortOption
import com.nexttube.player.domain.model.VideoItem
import com.nexttube.player.ui.screens.home.HomeScreen
import com.nexttube.player.ui.screens.library.LibraryScreen
import com.nexttube.player.ui.screens.library.PlaylistNameDialog
import com.nexttube.player.ui.screens.library.PlaylistPickerSheet
import com.nexttube.player.ui.screens.library.VideoCollectionDetailScreen
import com.nexttube.player.ui.screens.player.PlayerScreen
import com.nexttube.player.ui.screens.search.SearchScreen
import com.nexttube.player.ui.screens.settings.SettingsScreen
import com.nexttube.player.ui.screens.shorts.ShortsScreen
import com.nexttube.player.ui.theme.NextTubeTheme
import kotlinx.coroutines.launch

private sealed class BottomNavItem(val route: String, val label: String, val icon: ImageVector) {
    data object Home : BottomNavItem("home", "Home", Icons.Default.Home)
    data object Shorts : BottomNavItem("shorts", "Shorts", Icons.Default.PlayCircle)
    data object Library : BottomNavItem("library", "Library", Icons.Default.VideoLibrary)
    data object Settings : BottomNavItem("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun NextTubeApp(
    container: AppContainer,
    hasMediaPermission: Boolean,
    isInPipMode: Boolean,
    externalVideoToPlay: Uri?,
    onConsumeExternalVideo: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onEnterPip: () -> Unit
) {
    val settings by container.settingsDataStore.settingsFlow.collectAsState(initial = com.nexttube.player.domain.model.AppSettings())
    val allVideosRaw by container.videoRepository.allVideos.collectAsState(initial = emptyList())
    val folders by container.videoRepository.folders.collectAsState(initial = emptyList())
    val playlists by container.videoRepository.playlists.collectAsState(initial = emptyList())
    val searchHistory by container.videoRepository.observeSearchHistory().collectAsState(initial = emptyList())

    var sortOption by remember { mutableStateOf(SortOption.DATE_ADDED) }
    var sortAscending by remember { mutableStateOf(false) }
    val allVideos = remember(allVideosRaw, sortOption, sortAscending) {
        container.videoRepository.sortVideos(allVideosRaw, sortOption, sortAscending)
    }

    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var playlistPickerTarget by remember { mutableStateOf<VideoItem?>(null) }
    var showQuickCreatePlaylist by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomItems = listOf(
        BottomNavItem.Home,
        BottomNavItem.Shorts,
        BottomNavItem.Library,
        BottomNavItem.Settings
    )
    val showBottomBar = !isInPipMode && currentRoute in bottomItems.map { it.route }

    if (externalVideoToPlay != null) {
        val item = remember(externalVideoToPlay) {
            container.videoRepository.resolveExternalUri(externalVideoToPlay)
        }
        container.playerManager.playVideoList(listOf(item), 0)
        onConsumeExternalVideo()
        navController.navigate("player") { launchSingleTop = true }
    }

    NextTubeTheme(
        themeMode = settings.appearance.themeMode,
        accentColor = settings.appearance.accentColor
    ) {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        bottomItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            allVideos = allVideos,
                            hasMediaPermission = hasMediaPermission,
                            onRequestPermission = onRequestPermission,
                            onOpenFilePicker = onOpenFilePicker,
                            onOpenSearch = { navController.navigate("search") },
                            onPlayVideo = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            },
                            onToggleFavorite = { v ->
                                scope.launch { container.videoRepository.toggleFavorite(v.uri.toString()) }
                            },
                            onAddToPlaylist = { v -> playlistPickerTarget = v },
                            onPlayNext = { v -> container.playerManager.playNextInQueue(v) }
                        )
                    }

                    composable("shorts") {
                        ShortsScreen(
                            allVideos = allVideos,
                            onToggleFavorite = { v ->
                                scope.launch { container.videoRepository.toggleFavorite(v.uri.toString()) }
                            },
                            onOpenInFullPlayer = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            }
                        )
                    }

                    composable("library") {
                        LibraryScreen(
                            allVideos = allVideos,
                            folders = folders,
                            playlists = playlists,
                            sortOption = sortOption,
                            sortAscending = sortAscending,
                            onChangeSort = { opt, asc ->
                                sortOption = opt
                                sortAscending = asc
                            },
                            onPlayVideos = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            },
                            onOpenFolder = { folder ->
                                navController.navigate("folder/${Uri.encode(folder.id)}/${Uri.encode(folder.name)}")
                            },
                            onOpenPlaylist = { pl ->
                                navController.navigate("playlist/${pl.id}/${Uri.encode(pl.name)}")
                            },
                            onCreatePlaylist = { name ->
                                scope.launch { container.videoRepository.createPlaylist(name) }
                            },
                            onRenamePlaylist = { id, name ->
                                scope.launch { container.videoRepository.renamePlaylist(id, name) }
                            },
                            onDeletePlaylist = { id ->
                                scope.launch { container.videoRepository.deletePlaylist(id) }
                            },
                            onToggleFavorite = { v ->
                                scope.launch { container.videoRepository.toggleFavorite(v.uri.toString()) }
                            },
                            onClearHistory = {
                                scope.launch { container.videoRepository.clearHistory() }
                            }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            settings = settings,
                            dataStore = container.settingsDataStore,
                            onClearHistory = { scope.launch { container.videoRepository.clearHistory() } },
                            onClearSearchHistory = { scope.launch { container.videoRepository.clearSearchHistory() } }
                        )
                    }

                    composable("search") {
                        SearchScreen(
                            allVideos = allVideos,
                            playlists = playlists,
                            searchHistory = searchHistory,
                            onBack = { navController.popBackStack() },
                            onSubmitQuery = { q -> scope.launch { container.videoRepository.addSearchQuery(q) } },
                            onRemoveHistoryItem = { q -> scope.launch { container.videoRepository.removeSearchQuery(q) } },
                            onClearHistory = { scope.launch { container.videoRepository.clearSearchHistory() } },
                            onPlayVideo = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            },
                            onOpenPlaylist = { pl ->
                                navController.navigate("playlist/${pl.id}/${Uri.encode(pl.name)}")
                            }
                        )
                    }

                    composable(
                        route = "folder/{folderId}/{folderName}",
                        arguments = listOf(
                            navArgument("folderId") { type = NavType.StringType },
                            navArgument("folderName") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val folderId = backStack.arguments?.getString("folderId") ?: ""
                        val folderName = backStack.arguments?.getString("folderName") ?: "Folder"
                        val folderVideos = remember(allVideos, folderId) {
                            allVideos.filter { it.folderId == folderId }
                        }
                        VideoCollectionDetailScreen(
                            title = folderName,
                            videos = folderVideos,
                            onBack = { navController.popBackStack() },
                            onPlayVideos = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            }
                        )
                    }

                    composable(
                        route = "playlist/{playlistId}/{playlistName}",
                        arguments = listOf(
                            navArgument("playlistId") { type = NavType.LongType },
                            navArgument("playlistName") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val playlistId = backStack.arguments?.getLong("playlistId") ?: 0L
                        val playlistName = backStack.arguments?.getString("playlistName") ?: "Playlist"
                        val plVideos by container.videoRepository.observePlaylistVideos(playlistId)
                            .collectAsState(initial = emptyList())
                        VideoCollectionDetailScreen(
                            title = playlistName,
                            videos = plVideos,
                            onBack = { navController.popBackStack() },
                            onPlayVideos = { list, idx ->
                                container.playerManager.playVideoList(list, idx)
                                navController.navigate("player")
                            },
                            onRemoveVideo = { video ->
                                scope.launch {
                                    container.videoRepository.removeVideoFromPlaylist(playlistId, video.uri.toString())
                                }
                            }
                        )
                    }

                    composable("player") {
                        PlayerScreen(
                            playerManager = container.playerManager,
                            settings = settings,
                            isInPipMode = isInPipMode,
                            onEnterPip = onEnterPip,
                            onPickExternalSubtitle = onPickExternalSubtitle,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        playlistPickerTarget?.let { targetVideo ->
            PlaylistPickerSheet(
                playlists = playlists,
                onSelectPlaylist = { pl ->
                    scope.launch {
                        container.videoRepository.addVideoToPlaylist(pl.id, targetVideo.uri.toString())
                    }
                },
                onCreateNew = { showQuickCreatePlaylist = true },
                onDismiss = { playlistPickerTarget = null }
            )
        }

        if (showQuickCreatePlaylist) {
            PlaylistNameDialog(
                title = "New Playlist",
                initialName = "",
                onDismiss = { showQuickCreatePlaylist = false },
                onConfirm = { name ->
                    scope.launch {
                        val newId = container.videoRepository.createPlaylist(name)
                        playlistPickerTarget?.let {
                            container.videoRepository.addVideoToPlaylist(newId, it.uri.toString())
                        }
                    }
                    showQuickCreatePlaylist = false
                }
            )
        }
    }
}
