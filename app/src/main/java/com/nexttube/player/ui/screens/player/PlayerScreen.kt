package com.nexttube.player.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.nexttube.player.domain.model.AppSettings
import com.nexttube.player.domain.model.AspectRatioMode
import com.nexttube.player.domain.model.RepeatMode
import com.nexttube.player.domain.model.VideoItem
import com.nexttube.player.playback.NextTubePlayerManager
import com.nexttube.player.ui.components.VideoCompactRow
import com.nexttube.player.util.Formatters
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class ActiveSheet {
    NONE, GEAR_MENU, MORE_MENU, SPEED, TRACKS, ASPECT, EQUALIZER, SLEEP_TIMER, QUEUE
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerManager: NextTubePlayerManager,
    settings: AppSettings,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onAddToPlaylist: (VideoItem) -> Unit,
    onBack: () -> Unit
) {
    val state by playerManager.uiState.collectAsState()
    val eqState by playerManager.audioEffects.state.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var brightnessFeedback by remember { mutableStateOf<Float?>(null) }
    var volumeFeedback by remember { mutableStateOf<Float?>(null) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet) {
        if (controlsVisible && state.isPlaying && activeSheet == ActiveSheet.NONE) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(700L)
            doubleTapFeedback = null
        }
    }

    // Immersive fullscreen system bars only in Landscape or PiP
    DisposableEffect(activity, isLandscape, isInPipMode) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isLandscape && !isInPipMode) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val player = playerManager.getPlayerInstance()

    val toggleFullscreen = {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    val videoBoxModifier = if (isLandscape || isInPipMode) {
        Modifier.fillMaxSize()
    } else {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .aspectRatio(16f / 9f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isLandscape || isInPipMode) Color.Black else MaterialTheme.colorScheme.background)
    ) {
        // Video Player Surface Box
        Box(
            modifier = videoBoxModifier.background(Color.Black)
        ) {
            if (player != null && !state.isAudioOnlyMode) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            this.player = player
                        }
                    },
                    update = { view ->
                        if (view.player != player) view.player = player
                        view.resizeMode = when (state.aspectRatioMode) {
                            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            AspectRatioMode.RATIO_16_9 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                            AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                            AspectRatioMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        view.subtitleView?.apply {
                            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, settings.subtitles.textSizeSp)
                            val bgAlpha = (settings.subtitles.backgroundOpacity * 255).toInt().coerceIn(0, 255)
                            setStyle(
                                CaptionStyleCompat(
                                    settings.subtitles.color.argb,
                                    AndroidColor.argb(bgAlpha, 0, 0, 0),
                                    AndroidColor.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                    AndroidColor.BLACK,
                                    null
                                )
                            )
                            setBottomPaddingFraction(settings.subtitles.position.bottomFraction)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = zoomScale,
                            scaleY = zoomScale,
                            translationX = panX,
                            translationY = panY
                        )
                )
            }

            if (state.isAudioOnlyMode) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(46.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Audio-Only Mode",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            // Touch Gesture Layer
            if (!isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!isLocked && settings.gestures.pinchToZoomEnabled) {
                                Modifier.pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                        zoomScale = newScale
                                        if (newScale > 1.05f) {
                                            panX = (panX + pan.x).coerceIn(-500f, 500f)
                                            panY = (panY + pan.y).coerceIn(-500f, 500f)
                                        } else {
                                            panX = 0f
                                            panY = 0f
                                        }
                                    }
                                }
                            } else Modifier
                        )
                        .pointerInput(isLocked, settings.gestures) {
                            detectTapGestures(
                                onTap = { controlsVisible = !controlsVisible },
                                onDoubleTap = { offset ->
                                    if (isLocked || !settings.gestures.doubleTapEnabled) return@detectTapGestures
                                    val width = size.width.toFloat().coerceAtLeast(1f)
                                    val skipMs = settings.gestures.doubleTapIntervalSeconds * 1000L
                                    when {
                                        offset.x < width * 0.35f -> {
                                            playerManager.seekBy(-skipMs)
                                            doubleTapFeedback = "-${settings.gestures.doubleTapIntervalSeconds}s"
                                        }
                                        offset.x > width * 0.65f -> {
                                            playerManager.seekBy(skipMs)
                                            doubleTapFeedback = "+${settings.gestures.doubleTapIntervalSeconds}s"
                                        }
                                        else -> {
                                            playerManager.togglePlayPause()
                                            doubleTapFeedback = if (state.isPlaying) "Paused" else "Playing"
                                        }
                                    }
                                },
                                onLongPress = { offset ->
                                    if (isLocked || !settings.gestures.holdTo2xEnabled) return@detectTapGestures
                                    if (offset.x > size.width * 0.5f) {
                                        playerManager.startHoldTo2x()
                                    }
                                },
                                onPress = {
                                    tryAwaitRelease()
                                    if (state.isHold2xActive) {
                                        playerManager.stopHoldTo2x()
                                    }
                                }
                            )
                        }
                        .pointerInput(isLocked, settings.gestures, state.durationMs) {
                            var isHorizontalDrag: Boolean? = null
                            var startPosMs = 0L
                            var accumulatedDx = 0f
                            var initialBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                            var currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1).toFloat()

                            detectDragGestures(
                                onDragStart = {
                                    isHorizontalDrag = null
                                    startPosMs = playerManager.uiState.value.currentPositionMs
                                    accumulatedDx = 0f
                                    initialBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                                    currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                },
                                onDragEnd = {
                                    seekPreviewMs?.let { playerManager.seekTo(it) }
                                    seekPreviewMs = null
                                    brightnessFeedback = null
                                    volumeFeedback = null
                                    isHorizontalDrag = null
                                },
                                onDragCancel = {
                                    seekPreviewMs = null
                                    brightnessFeedback = null
                                    volumeFeedback = null
                                    isHorizontalDrag = null
                                },
                                onDrag = { change, dragAmount ->
                                    if (isLocked) return@detectDragGestures
                                    change.consume()
                                    if (isHorizontalDrag == null) {
                                        isHorizontalDrag = abs(dragAmount.x) > abs(dragAmount.y)
                                    }
                                    if (isHorizontalDrag == true && settings.gestures.horizontalSeekEnabled) {
                                        accumulatedDx += dragAmount.x
                                        val totalWidth = size.width.toFloat().coerceAtLeast(1f)
                                        val deltaMs = ((accumulatedDx / totalWidth) * 90_000L).toLong()
                                        val dur = playerManager.uiState.value.durationMs.coerceAtLeast(0L)
                                        val target = (startPosMs + deltaMs).coerceIn(0L, dur)
                                        seekDeltaMs = target - startPosMs
                                        seekPreviewMs = target
                                    } else if (isHorizontalDrag == false) {
                                        val isLeftSide = change.position.x < size.width / 2f
                                        val deltaFraction = -dragAmount.y / size.height.toFloat().coerceAtLeast(1f)
                                        if (isLeftSide && settings.gestures.brightnessGestureEnabled) {
                                            initialBrightness = (initialBrightness + deltaFraction * 1.4f).coerceIn(0.02f, 1f)
                                            activity?.window?.let { win ->
                                                val lp = win.attributes
                                                lp.screenBrightness = initialBrightness
                                                win.attributes = lp
                                            }
                                            brightnessFeedback = initialBrightness
                                        } else if (!isLeftSide && settings.gestures.volumeGestureEnabled) {
                                            currentVolume = (currentVolume + deltaFraction * maxVolume * 1.4f).coerceIn(0f, maxVolume)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, currentVolume.toInt(), 0)
                                            volumeFeedback = currentVolume / maxVolume
                                        }
                                    }
                                }
                            )
                        }
                )
            }

            if (state.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Hold-to-2x Pill
            androidx.compose.animation.AnimatedVisibility(
                visible = state.isHold2xActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
            ) {
                Surface(color = Color.Black.copy(alpha = 0.78f), shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("2.0x Speed", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            doubleTapFeedback?.let { label ->
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }

            seekPreviewMs?.let { target ->
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${Formatters.formatDuration(target)} / ${Formatters.formatDuration(state.durationMs)}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        val sign = if (seekDeltaMs >= 0) "+" else "-"
                        Text(
                            text = "$sign${Formatters.formatDuration(abs(seekDeltaMs))}",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            brightnessFeedback?.let { level ->
                HudLevelIndicator(
                    icon = Icons.Default.Brightness6,
                    label = "Brightness ${(level * 100).toInt()}%",
                    progress = level,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp)
                )
            }
            volumeFeedback?.let { level ->
                HudLevelIndicator(
                    icon = Icons.Default.VolumeUp,
                    label = "Volume ${(level * 100).toInt()}%",
                    progress = level,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp)
                )
            }

            // YouTube-style Player Overlay Controls
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLocked) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        IconButton(
                            onClick = { isLocked = false },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(16.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Unlock", tint = Color.White)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    ) {
                        // Top Row: Collapse (v) + CC + Gear (Settings)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (isLandscape) toggleFullscreen() else onBack()
                            }) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Back", tint = Color.White)
                            }
                            if (isLandscape) {
                                Text(
                                    text = state.currentVideo?.title ?: "",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            IconButton(onClick = { activeSheet = ActiveSheet.TRACKS }) {
                                Icon(Icons.Default.ClosedCaption, contentDescription = "Captions", tint = Color.White)
                            }
                            IconButton(onClick = { activeSheet = ActiveSheet.GEAR_MENU }) {
                                Icon(Icons.Default.Settings, contentDescription = "Player settings", tint = Color.White)
                            }
                        }

                        // Center Row: Previous, Play/Pause, Next
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                                IconButton(onClick = { playerManager.skipPrevious() }) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier.size(58.dp)
                            ) {
                                IconButton(onClick = { playerManager.togglePlayPause() }) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                                IconButton(onClick = { playerManager.skipNext() }) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White)
                                }
                            }
                        }

                        // Bottom Timestamp + Fullscreen + Red Progress Scrubber
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "${Formatters.formatDuration(state.currentPositionMs)} / ${Formatters.formatDuration(state.durationMs)}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isLandscape) {
                                        IconButton(onClick = { playerManager.stepFrame(false) }) {
                                            Icon(Icons.Default.FastRewind, contentDescription = "Prev frame", tint = Color.White)
                                        }
                                        IconButton(onClick = { playerManager.stepFrame(true) }) {
                                            Icon(Icons.Default.FastForward, contentDescription = "Next frame", tint = Color.White)
                                        }
                                    }
                                    IconButton(onClick = { toggleFullscreen() }) {
                                        Icon(
                                            imageVector = if (isLandscape) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Slider(
                                value = state.currentPositionMs.toFloat(),
                                onValueChange = { playerManager.seekTo(it.toLong()) },
                                valueRange = 0f..state.durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFFF2D55),
                                    activeTrackColor = Color(0xFFFF2D55),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp)
                                    .padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Portrait Watch-Page Details & Up Next Queue (like YouTube mobile!)
        if (!isLandscape && !isInPipMode) {
            val currentVideo = state.currentVideo
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (currentVideo != null) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = currentVideo.folderName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // 3-Column Stats Row (like YouTube video info sheet)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatColumn(value = currentVideo.resolutionLabel, label = "Quality")
                                StatColumn(value = Formatters.formatFileSize(currentVideo.sizeBytes), label = "Size")
                                StatColumn(value = "${currentVideo.playCount}", label = "Plays")
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Quick Action Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssistChip(
                                    onClick = { onToggleFavorite(currentVideo) },
                                    label = { Text(if (currentVideo.isFavorite) "Favorited" else "Favorite") },
                                    leadingIcon = {
                                        Icon(
                                            if (currentVideo.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = null,
                                            tint = if (currentVideo.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                )
                                AssistChip(
                                    onClick = { playerManager.toggleAudioOnlyMode() },
                                    label = { Text(if (state.isAudioOnlyMode) "Video On" else "Audio-Only") },
                                    leadingIcon = {
                                        Icon(
                                            if (state.isAudioOnlyMode) Icons.Default.Videocam else Icons.Default.Headphones,
                                            contentDescription = null
                                        )
                                    }
                                )
                                if (settings.background.pipEnabled) {
                                    AssistChip(
                                        onClick = onEnterPip,
                                        label = { Text("PiP") },
                                        leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, contentDescription = null) }
                                    )
                                }
                                AssistChip(
                                    onClick = { onAddToPlaylist(currentVideo) },
                                    label = { Text("Save to Playlist") },
                                    leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null) }
                                )
                                AssistChip(
                                    onClick = { playerManager.cycleRepeatMode() },
                                    label = {
                                        Text(
                                            when (state.repeatMode) {
                                                RepeatMode.OFF -> "Repeat Off"
                                                RepeatMode.ONE -> "Repeat One"
                                                RepeatMode.ALL -> "Repeat All"
                                            }
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (state.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                            contentDescription = null
                                        )
                                    }
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Up Next (${state.queue.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            Icons.Default.QueueMusic,
                            contentDescription = null,
                            modifier = Modifier.clickable { activeSheet = ActiveSheet.QUEUE }
                        )
                    }
                }

                itemsIndexed(state.queue) { idx, video ->
                    val isCurrent = idx == state.currentIndex
                    Box(
                        modifier = if (isCurrent) {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
                        } else Modifier
                    ) {
                        VideoCompactRow(
                            video = video,
                            onClick = { playerManager.skipToQueueIndex(idx) }
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheets
    val selectedQualityLabel = state.videoQualities.firstOrNull { it.isSelected }?.label ?: "Auto"
    val speedLabel = if (kotlin.math.abs(state.playbackSpeed - 1.0f) < 0.02f) "Normal" else Formatters.formatSpeed(state.playbackSpeed)
    val captionLabel = state.subtitleTracks.firstOrNull { it.isSelected }?.label ?: "Off"

    when (activeSheet) {
        ActiveSheet.GEAR_MENU -> PlayerSettingsMenuSheet(
            qualityLabel = selectedQualityLabel,
            speedLabel = speedLabel,
            captionLabel = captionLabel,
            isAudioOnly = state.isAudioOnlyMode,
            onQualityClick = { activeSheet = ActiveSheet.TRACKS },
            onSpeedClick = { activeSheet = ActiveSheet.SPEED },
            onCaptionsClick = { activeSheet = ActiveSheet.TRACKS },
            onLockScreenClick = {
                isLocked = true
                activeSheet = ActiveSheet.NONE
            },
            onToggleAudioOnly = {
                playerManager.toggleAudioOnlyMode()
                activeSheet = ActiveSheet.NONE
            },
            onMoreClick = { activeSheet = ActiveSheet.MORE_MENU },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.MORE_MENU -> MorePlayerOptionsSheet(
            onAspectRatio = { activeSheet = ActiveSheet.ASPECT },
            onEqualizer = { activeSheet = ActiveSheet.EQUALIZER },
            onSleepTimer = { activeSheet = ActiveSheet.SLEEP_TIMER },
            onQueue = { activeSheet = ActiveSheet.QUEUE },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.SPEED -> SpeedSelectorSheet(
            currentSpeed = state.playbackSpeed,
            onSelectSpeed = { playerManager.setPlaybackSpeed(it) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.TRACKS -> TracksAndQualitySheet(
            qualities = state.videoQualities,
            audioTracks = state.audioTracks,
            subtitleTracks = state.subtitleTracks,
            onSelectQuality = { playerManager.selectVideoQuality(it) },
            onSelectAudio = { playerManager.selectAudioTrack(it) },
            onSelectSubtitle = { playerManager.selectSubtitleTrack(it) },
            onAddExternalSubtitle = {
                activeSheet = ActiveSheet.NONE
                onPickExternalSubtitle()
            },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.ASPECT -> AspectRatioSheet(
            currentMode = state.aspectRatioMode,
            onSelectMode = {
                zoomScale = 1f
                panX = 0f
                panY = 0f
                playerManager.setAspectRatioMode(it)
            },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.EQUALIZER -> EqualizerSheet(
            state = eqState,
            onToggleEnabled = { playerManager.audioEffects.setEnabled(it) },
            onBandLevelChange = { idx, lv -> playerManager.audioEffects.setBandLevel(idx, lv) },
            onSelectPreset = { playerManager.audioEffects.selectPreset(it) },
            onBassBoostChange = { playerManager.audioEffects.setBassBoost(it) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.SLEEP_TIMER -> SleepTimerSheet(
            remainingSec = state.sleepTimerRemainingSec,
            endOfVideo = state.sleepTimerEndOfVideo,
            onSelectMinutes = { playerManager.startSleepTimer(it) },
            onSelectEndOfVideo = { playerManager.setSleepTimerEndOfVideo() },
            onCancelTimer = { playerManager.cancelSleepTimer() },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.QUEUE -> QueueSheet(
            queue = state.queue,
            currentIndex = state.currentIndex,
            onSelectIndex = { playerManager.skipToQueueIndex(it) },
            onRemoveIndex = { playerManager.removeFromQueue(it) },
            onDismiss = { activeSheet = ActiveSheet.NONE }
        )
        ActiveSheet.NONE -> Unit
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HudLevelIndicator(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.78f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.width(96.dp).height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}
