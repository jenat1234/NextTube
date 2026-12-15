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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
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
import com.nexttube.player.playback.NextTubePlayerManager
import com.nexttube.player.util.Formatters
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class ActiveSheet {
    NONE, SPEED, TRACKS, ASPECT, EQUALIZER, SLEEP_TIMER, QUEUE
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerManager: NextTubePlayerManager,
    settings: AppSettings,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onBack: () -> Unit
) {
    val state by playerManager.uiState.collectAsState()
    val eqState by playerManager.audioEffects.state.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val configuration = LocalConfiguration.current

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }

    // Pinch-to-zoom state
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    // Gesture HUD feedback states
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var brightnessFeedback by remember { mutableStateOf<Float?>(null) }
    var volumeFeedback by remember { mutableStateOf<Float?>(null) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }

    // Auto-hide controls
    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet) {
        if (controlsVisible && state.isPlaying && activeSheet == ActiveSheet.NONE) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Clear temporary double-tap feedback
    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(700L)
            doubleTapFeedback = null
        }
    }

    // Immersive Fullscreen System Bars
    DisposableEffect(activity, isInPipMode) {
        val window = activity?.window
        if (window != null && !isInPipMode) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video Surface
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
                        val bgColor = AndroidColor.argb(bgAlpha, 0, 0, 0)
                        setStyle(
                            CaptionStyleCompat(
                                settings.subtitles.color.argb,
                                bgColor,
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

        // Audio-Only Mode Overlay
        if (state.isAudioOnlyMode) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(110.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Audio-only mode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = state.currentVideo?.title ?: "Audio Playback",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Audio-Only Mode • Screen-off playback active",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Gesture Detection Layer (disabled in PiP)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Pinch to zoom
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
                    // Tap, Double-Tap, and Hold-to-2x
                    .pointerInput(isLocked, settings.gestures) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                            },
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
                    // Vertical (Brightness / Volume) & Horizontal (Seek) Drag Gestures
                    .pointerInput(isLocked, settings.gestures, state.durationMs) {
                        var isHorizontalDrag: Boolean? = null
                        var startPosMs = 0L
                        var accumulatedDx = 0f
                        var initialBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                        var currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1).toFloat()

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                isHorizontalDrag = null
                                startPosMs = playerManager.uiState.value.currentPositionMs
                                accumulatedDx = 0f
                                initialBrightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                                currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                            },
                            onDragEnd = {
                                seekPreviewMs?.let { target ->
                                    playerManager.seekTo(target)
                                }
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

        // Buffering Indicator
        if (state.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Hold-to-2x Indicator
        AnimatedVisibility(
            visible = state.isHold2xActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.FastForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("2.0x Speed", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Double-Tap Feedback Pill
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
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Horizontal Seek Preview HUD
        seekPreviewMs?.let { target ->
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${Formatters.formatDuration(target)} / ${Formatters.formatDuration(state.durationMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val sign = if (seekDeltaMs >= 0) "+" else "-"
                    Text(
                        text = "$sign${Formatters.formatDuration(abs(seekDeltaMs))}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Brightness / Volume HUD
        brightnessFeedback?.let { level ->
            HudLevelIndicator(
                icon = Icons.Default.Brightness6,
                label = "Brightness ${(level * 100).toInt()}%",
                progress = level,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 28.dp)
            )
        }
        volumeFeedback?.let { level ->
            HudLevelIndicator(
                icon = Icons.Default.VolumeUp,
                label = "Volume ${(level * 100).toInt()}%",
                progress = level,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 28.dp)
            )
        }

        // Error Banner
        state.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Main Controls Overlay
        AnimatedVisibility(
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
                            .padding(20.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = "Unlock", tint = Color.White)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.currentVideo?.title ?: "NextTube Player",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.sleepTimerRemainingSec != null) {
                                Text(
                                    text = "Sleep in ${Formatters.formatDuration(state.sleepTimerRemainingSec!! * 1000L)}",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        IconButton(onClick = { playerManager.toggleAudioOnlyMode() }) {
                            Icon(
                                imageVector = if (state.isAudioOnlyMode) Icons.Default.Videocam else Icons.Default.Headphones,
                                contentDescription = "Audio-only mode",
                                tint = if (state.isAudioOnlyMode) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.EQUALIZER }) {
                            Icon(Icons.Default.Equalizer, contentDescription = "Equalizer", tint = Color.White)
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.SLEEP_TIMER }) {
                            Icon(Icons.Default.Timer, contentDescription = "Sleep Timer", tint = Color.White)
                        }
                        if (settings.background.pipEnabled) {
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                            }
                        }
                        IconButton(onClick = { activeSheet = ActiveSheet.TRACKS }) {
                            Icon(Icons.Default.Subtitles, contentDescription = "Subtitles & Audio", tint = Color.White)
                        }
                    }

                    // Center Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { playerManager.skipPrevious() }) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        IconButton(onClick = { playerManager.seekBy(-(settings.playback.defaultSkipSeconds * 1000L)) }) {
                            Icon(Icons.Default.Replay10, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        ) {
                            IconButton(onClick = { playerManager.togglePlayPause() }) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        IconButton(onClick = { playerManager.seekBy(settings.playback.defaultSkipSeconds * 1000L) }) {
                            Icon(Icons.Default.Forward10, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        IconButton(onClick = { playerManager.skipNext() }) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }

                    // Bottom Scrubber & Action Bar
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.formatDuration(state.currentPositionMs),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = state.currentPositionMs.toFloat(),
                                onValueChange = { playerManager.seekTo(it.toLong()) },
                                valueRange = 0f..state.durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(
                                text = Formatters.formatDuration(state.durationMs),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Default.LockOpen, contentDescription = "Lock screen", tint = Color.White)
                            }
                            IconButton(onClick = { playerManager.stepFrame(false) }) {
                                Icon(Icons.Default.FastRewind, contentDescription = "Previous frame", tint = Color.White)
                            }
                            IconButton(onClick = { playerManager.stepFrame(true) }) {
                                Icon(Icons.Default.FastForward, contentDescription = "Next frame", tint = Color.White)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                IconButton(onClick = { activeSheet = ActiveSheet.SPEED }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Speed, contentDescription = "Speed", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            IconButton(onClick = { playerManager.cycleRepeatMode() }) {
                                Icon(
                                    imageVector = when (state.repeatMode) {
                                        RepeatMode.ONE -> Icons.Default.RepeatOne
                                        else -> Icons.Default.Repeat
                                    },
                                    contentDescription = "Repeat",
                                    tint = if (state.repeatMode == RepeatMode.OFF) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { activeSheet = ActiveSheet.ASPECT }) {
                                Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                            }
                            IconButton(onClick = { activeSheet = ActiveSheet.QUEUE }) {
                                Icon(Icons.Default.QueueMusic, contentDescription = "Queue", tint = Color.White)
                            }
                            IconButton(onClick = {
                                val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            }) {
                                Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Bottom Sheets
    when (activeSheet) {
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
                modifier = Modifier
                    .width(96.dp)
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}
