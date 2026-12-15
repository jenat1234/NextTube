package com.nexttube.player.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.nexttube.player.data.local.db.FavoriteDao
import com.nexttube.player.data.local.db.FavoriteEntity
import com.nexttube.player.data.local.db.PlaylistDao
import com.nexttube.player.data.local.db.PlaylistEntity
import com.nexttube.player.data.local.db.PlaylistVideoCrossRef
import com.nexttube.player.data.local.db.SearchHistoryDao
import com.nexttube.player.data.local.db.SearchHistoryEntity
import com.nexttube.player.data.local.db.VideoHistoryDao
import com.nexttube.player.data.local.db.VideoHistoryEntity
import com.nexttube.player.data.local.mediastore.MediaStoreVideoDataSource
import com.nexttube.player.domain.model.Playlist
import com.nexttube.player.domain.model.SortOption
import com.nexttube.player.domain.model.VideoFolder
import com.nexttube.player.domain.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class VideoRepository(
    private val context: Context,
    private val mediaStoreSource: MediaStoreVideoDataSource,
    private val historyDao: VideoHistoryDao,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val searchHistoryDao: SearchHistoryDao
) {
    private val refreshTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val deviceVideosFlow: Flow<List<VideoItem>> = combine(
        mediaStoreSource.observeMediaStoreChanges(),
        refreshTrigger
    ) { _, _ -> Unit }.flatMapLatest {
        flow { emit(mediaStoreSource.queryVideos()) }
    }

    val allVideos: Flow<List<VideoItem>> = combine(
        deviceVideosFlow,
        historyDao.observeAllHistory(),
        favoriteDao.observeFavoriteUris()
    ) { deviceVideos, historyList, favUris ->
        val historyMap = historyList.associateBy { it.videoUri }
        val favSet = favUris.toSet()

        deviceVideos.map { video ->
            val h = historyMap[video.uri.toString()]
            video.copy(
                lastPositionMs = h?.lastPositionMs ?: 0L,
                playCount = h?.playCount ?: 0,
                lastPlayedAtMs = h?.lastPlayedAtMs ?: 0L,
                isFavorite = favSet.contains(video.uri.toString())
            )
        }
    }

    val folders: Flow<List<VideoFolder>> = allVideos.map { videos ->
        videos.groupBy { it.folderId }.map { (folderId, items) ->
            VideoFolder(
                id = folderId,
                name = items.firstOrNull()?.folderName ?: "Folder",
                videoCount = items.size,
                totalSizeBytes = items.sumOf { it.sizeBytes },
                thumbnailUri = items.firstOrNull()?.uri
            )
        }.sortedByDescending { it.videoCount }
    }

    val playlists: Flow<List<Playlist>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistRefs(),
        allVideos
    ) { entities, refs, videos ->
        val videoMap = videos.associateBy { it.uri.toString() }
        entities.map { entity ->
            val pRefs = refs.filter { it.playlistId == entity.id }
            val firstThumb = pRefs.firstOrNull()?.let { videoMap[it.videoUri]?.uri }
            Playlist(
                id = entity.id,
                name = entity.name,
                createdAtMs = entity.createdAtMs,
                videoCount = pRefs.size,
                thumbnailUri = firstThumb
            )
        }
    }

    fun observePlaylistVideos(playlistId: Long): Flow<List<VideoItem>> = combine(
        playlistDao.observePlaylistVideos(playlistId),
        allVideos
    ) { refs, videos ->
        val map = videos.associateBy { it.uri.toString() }
        refs.mapNotNull { map[it.videoUri] }
    }

    fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeSearchHistory().map { list -> list.map { it.query } }

    fun triggerRefresh() {
        refreshTrigger.value += 1
    }

    suspend fun recordPlaybackProgress(
        videoUri: String,
        title: String,
        durationMs: Long,
        positionMs: Long,
        incrementPlayCount: Boolean = false
    ) {
        val existing = historyDao.getByUri(videoUri)
        val newPlayCount = if (incrementPlayCount) (existing?.playCount ?: 0) + 1 else (existing?.playCount ?: 1)
        historyDao.upsert(
            VideoHistoryEntity(
                videoUri = videoUri,
                title = title,
                durationMs = durationMs.coerceAtLeast(existing?.durationMs ?: 0L),
                lastPositionMs = positionMs.coerceAtLeast(0L),
                playCount = newPlayCount,
                lastPlayedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun getSavedPositionMs(videoUri: String): Long {
        return historyDao.getByUri(videoUri)?.lastPositionMs ?: 0L
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun toggleFavorite(videoUri: String) {
        if (favoriteDao.isFavorite(videoUri)) {
            favoriteDao.removeFavorite(videoUri)
        } else {
            favoriteDao.addFavorite(FavoriteEntity(videoUri, System.currentTimeMillis()))
        }
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(
            PlaylistEntity(name = name.trim(), createdAtMs = System.currentTimeMillis())
        )
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addVideoToPlaylist(playlistId: Long, videoUri: String) {
        playlistDao.addVideoToPlaylist(
            PlaylistVideoCrossRef(playlistId, videoUri, System.currentTimeMillis())
        )
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) {
        playlistDao.removeVideoFromPlaylist(playlistId, videoUri)
    }

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            searchHistoryDao.insertSearch(SearchHistoryEntity(trimmed, System.currentTimeMillis()))
        }
    }

    suspend fun removeSearchQuery(query: String) {
        searchHistoryDao.deleteSearch(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    fun resolveExternalUri(uri: Uri): VideoItem {
        var displayName = uri.lastPathSegment ?: "External Video"
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
        return VideoItem(
            id = uri.toString().hashCode().toLong(),
            uri = uri,
            title = displayName.substringBeforeLast('.'),
            displayName = displayName,
            durationMs = 0L,
            sizeBytes = sizeBytes,
            width = 0,
            height = 0,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            folderId = "external",
            folderName = "External",
            mimeType = context.contentResolver.getType(uri) ?: "video/*"
        )
    }

    fun sortVideos(videos: List<VideoItem>, option: SortOption, ascending: Boolean): List<VideoItem> {
        val sorted = when (option) {
            SortOption.DATE_ADDED -> videos.sortedBy { it.dateAddedSec }
            SortOption.NAME -> videos.sortedBy { it.title.lowercase() }
            SortOption.SIZE -> videos.sortedBy { it.sizeBytes }
            SortOption.DURATION -> videos.sortedBy { it.durationMs }
        }
        return if (ascending) sorted else sorted.reversed()
    }
}
