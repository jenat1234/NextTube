package com.nexttube.player

import android.app.Application
import com.nexttube.player.data.local.datastore.SettingsDataStore
import com.nexttube.player.data.local.db.NextTubeDatabase
import com.nexttube.player.data.local.mediastore.MediaStoreVideoDataSource
import com.nexttube.player.data.repository.VideoRepository
import com.nexttube.player.playback.NextTubePlayerManager

class AppContainer(application: Application) {
    val database: NextTubeDatabase = NextTubeDatabase.getInstance(application)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
    private val mediaStoreSource: MediaStoreVideoDataSource = MediaStoreVideoDataSource(application)

    val videoRepository: VideoRepository = VideoRepository(
        context = application,
        mediaStoreSource = mediaStoreSource,
        historyDao = database.videoHistoryDao(),
        favoriteDao = database.favoriteDao(),
        playlistDao = database.playlistDao(),
        searchHistoryDao = database.searchHistoryDao()
    )

    val playerManager: NextTubePlayerManager = NextTubePlayerManager(
        context = application,
        repository = videoRepository,
        settingsDataStore = settingsDataStore
    )
}

class NextTubeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
