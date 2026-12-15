package com.nexttube.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.nexttube.player.data.local.datastore.SettingsDataStore
import com.nexttube.player.data.repository.VideoRepository
import com.nexttube.player.domain.model.AspectRatioMode
import com.nexttube.player.domain.model.AudioTrackInfo
import com.nexttube.player.domain.model.RepeatMode
import com.nexttube.player.domain.model.SubtitleTrackInfo
import com.nexttube.player.domain.model.VideoItem
import com.nexttube.player.domain.model.VideoQualityInfo
import com.nexttube.player.service.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val queue: List<VideoItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isHold2xActive: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val isAudioOnlyMode: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoQualities: List<VideoQualityInfo> = emptyList(),
    val audioTracks: List<AudioTrackInfo> = emptyList(),
    val subtitleTracks: List<SubtitleTrackInfo> = emptyList(),
    val sleepTimerRemainingSec: Long? = null,
    val sleepTimerEndOfVideo: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class NextTubePlayerManager(
    private val context: Context,
    private val repository: VideoRepository,
    private val settingsDataStore: SettingsDataStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val audioEffects = AudioEffectsManager()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val allowBackgroundPlayback = MutableStateFlow(true)

    private var speedBeforeHold2x: Float = 1.0f
    private var autoPlayNextEnabled: Boolean = true
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var queueItems: MutableList<VideoItem> = mutableListOf()
    private val externalSubtitlesByUri = mutableMapOf<String, MutableList<MediaItem.SubtitleConfiguration>>()

    init {
        connectToService()
        scope.launch {
            settingsDataStore.settingsFlow.collect { settings ->
                allowBackgroundPlayback.value = settings.background.backgroundPlaybackEnabled
                autoPlayNextEnabled = settings.playback.autoPlayNext
            }
        }
    }

    fun getPlayerInstance(): Player? = controller

    private fun connectToService() {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mediaController = future.get()
                controller = mediaController
                attachListener(mediaController)
                startProgressLoop()
            }
        }, MoreExecutors.directExecutor())
    }

    private fun attachListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
                if (!isPlaying) {
                    saveCurrentProgress()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val buffering = playbackState == Player.STATE_BUFFERING
                val duration = player.duration.coerceAtLeast(0L)
                _uiState.value = _uiState.value.copy(
                    isBuffering = buffering,
                    durationMs = duration
                )
                if (playbackState == Player.STATE_ENDED) {
                    saveCurrentProgress(completed = true)
                    if (_uiState.value.sleepTimerEndOfVideo) {
                        cancelSleepTimer()
                        player.pause()
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !autoPlayNextEnabled) {
                    player.pause()
                }
                val idx = player.currentMediaItemIndex
                val video = queueItems.getOrNull(idx)
                _uiState.value = _uiState.value.copy(
                    currentIndex = idx,
                    currentVideo = video,
                    durationMs = player.duration.coerceAtLeast(0L),
                    errorMessage = null
                )
                if (video != null) {
                    scope.launch {
                        val settings = settingsDataStore.settingsFlow.first()
                        if (settings.playback.resetSpeedForNewVideo) {
                            setPlaybackSpeed(1.0f)
                        }
                        repository.recordPlaybackProgress(
                            videoUri = video.uri.toString(),
                            title = video.title,
                            durationMs = video.durationMs,
                            positionMs = player.currentPosition,
                            incrementPlayCount = true
                        )
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                _uiState.value = _uiState.value.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height
                )
            }

            override fun onTracksChanged(tracks: Tracks) {
                parseTracks(tracks)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffects.attachToSession(audioSessionId)
            }

            override fun onPlayerError(error: PlaybackException) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = error.localizedMessage ?: "Unable to play this video format."
                )
            }
        })
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tick = 0
            while (true) {
                val p = controller
                if (p != null) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.coerceAtLeast(0L)
                    _uiState.value = _uiState.value.copy(
                        currentPositionMs = pos,
                        durationMs = dur,
                        isPlaying = p.isPlaying
                    )
                    if (p.isPlaying && tick % 10 == 0) {
                        saveCurrentProgress()
                    }
                }
                tick++
                delay(500L)
            }
        }
    }

    fun playVideoList(videos: List<VideoItem>, startIndex: Int = 0) {
        if (videos.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, videos.lastIndex)
        queueItems = videos.toMutableList()

        scope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            val targetVideo = queueItems[safeIndex]
            val startPos = if (settings.playback.resumePlayback) {
                val saved = repository.getSavedPositionMs(targetVideo.uri.toString())
                if (targetVideo.durationMs > 0 && saved > targetVideo.durationMs - 3000L) 0L else saved
            } else 0L

            val p = controller ?: return@launch
            val mediaItems = queueItems.map { toMediaItem(it) }
            p.setMediaItems(mediaItems, safeIndex, startPos)
            p.prepare()

            val initialSpeed = if (settings.playback.resetSpeedForNewVideo) {
                1.0f
            } else {
                settings.playback.defaultSpeed
            }
            p.setPlaybackParameters(PlaybackParameters(initialSpeed, 1.0f))

            p.repeatMode = when (_uiState.value.repeatMode) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            }
            p.playWhenReady = true

            _uiState.value = _uiState.value.copy(
                queue = queueItems.toList(),
                currentIndex = safeIndex,
                currentVideo = targetVideo,
                playbackSpeed = initialSpeed,
                isAudioOnlyMode = settings.background.audioOnlyByDefault,
                errorMessage = null
            )

            repository.recordPlaybackProgress(
                videoUri = targetVideo.uri.toString(),
                title = targetVideo.title,
                durationMs = targetVideo.durationMs,
                positionMs = startPos,
                incrementPlayCount = true
            )
        }
    }

    fun playNextInQueue(video: VideoItem) {
        val p = controller ?: return
        if (queueItems.isEmpty()) {
            playVideoList(listOf(video), 0)
            return
        }
        val insertIdx = (p.currentMediaItemIndex + 1).coerceAtMost(queueItems.size)
        queueItems.add(insertIdx, video)
        p.addMediaItem(insertIdx, toMediaItem(video))
        _uiState.value = _uiState.value.copy(queue = queueItems.toList())
    }

    fun addToQueue(video: VideoItem) {
        val p = controller ?: return
        if (queueItems.isEmpty()) {
            playVideoList(listOf(video), 0)
            return
        }
        queueItems.add(video)
        p.addMediaItem(toMediaItem(video))
        _uiState.value = _uiState.value.copy(queue = queueItems.toList())
    }

    fun removeFromQueue(index: Int) {
        val p = controller ?: return
        if (index !in queueItems.indices || queueItems.size <= 1) return
        queueItems.removeAt(index)
        p.removeMediaItem(index)
        _uiState.value = _uiState.value.copy(
            queue = queueItems.toList(),
            currentIndex = p.currentMediaItemIndex
        )
    }

    fun skipToQueueIndex(index: Int) {
        val p = controller ?: return
        if (index !in queueItems.indices) return
        p.seekToDefaultPosition(index)
        p.play()
    }

    private fun toMediaItem(video: VideoItem): MediaItem {
        val subs = externalSubtitlesByUri[video.uri.toString()].orEmpty()
        return MediaItem.Builder()
            .setMediaId(video.uri.toString())
            .setUri(video.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(video.title)
                    .setSubtitle(video.folderName)
                    .build()
            )
            .setSubtitleConfigurations(subs)
            .build()
    }

    fun togglePlayPause() {
        val p = controller ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun play() {
        controller?.play()
    }

    fun seekTo(positionMs: Long) {
        val p = controller ?: return
        val clamped = positionMs.coerceIn(0L, p.duration.coerceAtLeast(0L))
        p.seekTo(clamped)
        _uiState.value = _uiState.value.copy(currentPositionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        val p = controller ?: return
        seekTo(p.currentPosition + deltaMs)
    }

    fun stepFrame(forward: Boolean) {
        val p = controller ?: return
        if (p.isPlaying) p.pause()
        val frameMs = 33L // ~30fps frame step
        seekBy(if (forward) frameMs else -frameMs)
    }

    fun skipNext() {
        val p = controller ?: return
        if (p.hasNextMediaItem()) p.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val p = controller ?: return
        if (p.currentPosition > 3000L) {
            p.seekTo(0L)
        } else if (p.hasPreviousMediaItem()) {
            p.seekToPreviousMediaItem()
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        controller?.setPlaybackParameters(PlaybackParameters(clamped, 1.0f))
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
        scope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            if (settings.playback.rememberSpeed) {
                settingsDataStore.updateDefaultSpeed(clamped)
            }
        }
    }

    fun startHoldTo2x() {
        if (_uiState.value.isHold2xActive) return
        speedBeforeHold2x = _uiState.value.playbackSpeed
        controller?.setPlaybackParameters(PlaybackParameters(2.0f, 1.0f))
        _uiState.value = _uiState.value.copy(isHold2xActive = true, playbackSpeed = 2.0f)
    }

    fun stopHoldTo2x() {
        if (!_uiState.value.isHold2xActive) return
        val restore = speedBeforeHold2x
        controller?.setPlaybackParameters(PlaybackParameters(restore, 1.0f))
        _uiState.value = _uiState.value.copy(isHold2xActive = false, playbackSpeed = restore)
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.OFF
        }
        controller?.repeatMode = when (next) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
        _uiState.value = _uiState.value.copy(repeatMode = next)
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        _uiState.value = _uiState.value.copy(aspectRatioMode = mode)
    }

    fun toggleAudioOnlyMode() {
        val next = !_uiState.value.isAudioOnlyMode
        val p = controller
        if (p != null) {
            p.trackSelectionParameters = p.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, next)
                .build()
        }
        _uiState.value = _uiState.value.copy(isAudioOnlyMode = next)
    }

    fun selectVideoQuality(quality: VideoQualityInfo?) {
        val p = controller ?: return
        val builder = p.trackSelectionParameters.buildUpon()
        if (quality == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            val group = p.currentTracks.groups.getOrNull(quality.groupIndex) ?: return
            builder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, listOf(quality.trackIndex))
            )
        }
        p.trackSelectionParameters = builder.build()
    }

    fun selectAudioTrack(track: AudioTrackInfo) {
        val p = controller ?: return
        val group = p.currentTracks.groups.getOrNull(track.groupIndex) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)))
            .build()
    }

    fun selectSubtitleTrack(track: SubtitleTrackInfo?) {
        val p = controller ?: return
        val builder = p.trackSelectionParameters.buildUpon()
        if (track == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = p.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
            )
        }
        p.trackSelectionParameters = builder.build()
    }

    fun addExternalSubtitle(subtitleUri: Uri, label: String = "External Subtitle") {
        val video = _uiState.value.currentVideo ?: return
        val p = controller ?: return
        val mime = when {
            subtitleUri.toString().endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
            subtitleUri.toString().endsWith(".ass", true) ||
                subtitleUri.toString().endsWith(".ssa", true) -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val config = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
            .setMimeType(mime)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val list = externalSubtitlesByUri.getOrPut(video.uri.toString()) { mutableListOf() }
        list.add(config)

        val currentPos = p.currentPosition
        val wasPlaying = p.isPlaying
        val idx = p.currentMediaItemIndex
        p.replaceMediaItem(idx, toMediaItem(video))
        p.seekTo(idx, currentPos)
        p.playWhenReady = wasPlaying
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSec = TimeUnit.MINUTES.toSeconds(minutes.toLong())
        _uiState.value = _uiState.value.copy(
            sleepTimerRemainingSec = totalSec,
            sleepTimerEndOfVideo = false
        )
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _uiState.value = _uiState.value.copy(sleepTimerRemainingSec = remaining)
            }
            controller?.pause()
            _uiState.value = _uiState.value.copy(sleepTimerRemainingSec = null)
        }
    }

    fun setSleepTimerEndOfVideo() {
        sleepTimerJob?.cancel()
        _uiState.value = _uiState.value.copy(
            sleepTimerRemainingSec = null,
            sleepTimerEndOfVideo = true
        )
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _uiState.value = _uiState.value.copy(
            sleepTimerRemainingSec = null,
            sleepTimerEndOfVideo = false
        )
    }

    private fun parseTracks(tracks: Tracks) {
        val qualities = mutableListOf<VideoQualityInfo>()
        val audios = mutableListOf<AudioTrackInfo>()
        val subs = mutableListOf<SubtitleTrackInfo>()

        tracks.groups.forEachIndexed { gIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (tIdx in 0 until group.length) {
                        val format = group.getTrackFormat(tIdx)
                        if (format.height > 0) {
                            qualities.add(
                                VideoQualityInfo(
                                    id = "${gIdx}_$tIdx",
                                    label = "${format.height}p",
                                    width = format.width,
                                    height = format.height,
                                    bitrate = format.bitrate,
                                    groupIndex = gIdx,
                                    trackIndex = tIdx,
                                    isSelected = group.isTrackSelected(tIdx)
                                )
                            )
                        }
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (tIdx in 0 until group.length) {
                        val format = group.getTrackFormat(tIdx)
                        val lang = format.language ?: "und"
                        val label = format.label ?: lang.uppercase()
                        audios.add(
                            AudioTrackInfo(
                                id = "${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                channelCount = format.channelCount,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (tIdx in 0 until group.length) {
                        val format = group.getTrackFormat(tIdx)
                        val lang = format.language ?: "und"
                        val label = format.label ?: lang.uppercase()
                        subs.add(
                            SubtitleTrackInfo(
                                id = "${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
            }
        }

        _uiState.value = _uiState.value.copy(
            videoQualities = qualities.sortedByDescending { it.height },
            audioTracks = audios,
            subtitleTracks = subs
        )
    }

    private fun saveCurrentProgress(completed: Boolean = false) {
        val p = controller ?: return
        val video = _uiState.value.currentVideo ?: return
        val pos = if (completed) 0L else p.currentPosition.coerceAtLeast(0L)
        val dur = p.duration.coerceAtLeast(video.durationMs)
        scope.launch {
            repository.recordPlaybackProgress(
                videoUri = video.uri.toString(),
                title = video.title,
                durationMs = dur,
                positionMs = pos,
                incrementPlayCount = false
            )
        }
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        audioEffects.release()
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
