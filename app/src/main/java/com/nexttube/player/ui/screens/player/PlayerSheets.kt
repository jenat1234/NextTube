package com.nexttube.player.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexttube.player.domain.model.AspectRatioMode
import com.nexttube.player.domain.model.AudioTrackInfo
import com.nexttube.player.domain.model.SubtitleTrackInfo
import com.nexttube.player.domain.model.VideoItem
import com.nexttube.player.domain.model.VideoQualityInfo
import com.nexttube.player.playback.EqualizerState
import com.nexttube.player.util.Formatters

val PRESET_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.25f, 2.5f, 3.0f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedSelectorSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var sliderSpeed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = "Playback Speed (${Formatters.formatSpeed(sliderSpeed)})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            Slider(
                value = sliderSpeed,
                onValueChange = {
                    val stepped = (Math.round(it * 20f) / 20f).coerceIn(0.25f, 3.0f)
                    sliderSpeed = stepped
                    onSelectSpeed(stepped)
                },
                valueRange = 0.25f..3.0f
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PRESET_SPEEDS.forEach { speed ->
                    FilterChip(
                        selected = kotlin.math.abs(currentSpeed - speed) < 0.02f,
                        onClick = {
                            sliderSpeed = speed
                            onSelectSpeed(speed)
                        },
                        label = { Text(Formatters.formatSpeed(speed)) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracksAndQualitySheet(
    qualities: List<VideoQualityInfo>,
    audioTracks: List<AudioTrackInfo>,
    subtitleTracks: List<SubtitleTrackInfo>,
    onSelectQuality: (VideoQualityInfo?) -> Unit,
    onSelectAudio: (AudioTrackInfo) -> Unit,
    onSelectSubtitle: (SubtitleTrackInfo?) -> Unit,
    onAddExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (qualities.isNotEmpty()) {
                item {
                    Text(
                        text = "Video Quality",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Auto (Best Available)") },
                        trailingContent = {
                            if (qualities.none { it.isSelected }) {
                                Icon(Icons.Default.Check, contentDescription = null)
                            }
                        },
                        modifier = Modifier.clickable { onSelectQuality(null) }
                    )
                }
                items(qualities) { q ->
                    ListItem(
                        headlineContent = { Text(q.label) },
                        supportingContent = { Text("${q.width}x${q.height}") },
                        trailingContent = {
                            if (q.isSelected) Icon(Icons.Default.Check, contentDescription = null)
                        },
                        modifier = Modifier.clickable { onSelectQuality(q) }
                    )
                }
            }

            item {
                Text(
                    text = "Audio Tracks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                )
            }
            if (audioTracks.isEmpty()) {
                item {
                    Text(
                        text = "Default audio stream",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            } else {
                items(audioTracks) { track ->
                    ListItem(
                        headlineContent = { Text(track.label) },
                        supportingContent = { Text("${track.language.uppercase()} • ${track.channelCount}ch") },
                        trailingContent = {
                            if (track.isSelected) Icon(Icons.Default.Check, contentDescription = null)
                        },
                        modifier = Modifier.clickable { onSelectAudio(track) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subtitles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = onAddExternalSubtitle) {
                        Icon(Icons.Default.Subtitles, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Load .srt / .vtt")
                    }
                }
            }

            item {
                ListItem(
                    headlineContent = { Text("Off") },
                    trailingContent = {
                        if (subtitleTracks.none { it.isSelected }) {
                            Icon(Icons.Default.Check, contentDescription = null)
                        }
                    },
                    modifier = Modifier.clickable { onSelectSubtitle(null) }
                )
            }
            items(subtitleTracks) { sub ->
                ListItem(
                    headlineContent = { Text(sub.label) },
                    supportingContent = { Text(sub.language.uppercase()) },
                    trailingContent = {
                        if (sub.isSelected) Icon(Icons.Default.Check, contentDescription = null)
                    },
                    modifier = Modifier.clickable { onSelectSubtitle(sub) }
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AspectRatioSheet(
    currentMode: AspectRatioMode,
    onSelectMode: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Aspect Ratio & Zoom", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AspectRatioMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == currentMode,
                        onClick = {
                            onSelectMode(mode)
                            onDismiss()
                        },
                        label = { Text(mode.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    state: EqualizerState,
    onToggleEnabled: (Boolean) -> Unit,
    onBandLevelChange: (Int, Short) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBassBoostChange: (Short) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Audio Equalizer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (state.isSupported) {
                    Switch(checked = state.isEnabled, onCheckedChange = onToggleEnabled)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!state.isSupported) {
                Text(
                    text = "Hardware equalizer is not supported for this audio session on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (state.presets.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.presets.take(4).forEachIndexed { idx, name ->
                            FilterChip(
                                selected = state.currentPresetIndex == idx,
                                onClick = { onSelectPreset(idx) },
                                label = { Text(name) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                state.bandLevelsMb.forEachIndexed { idx, level ->
                    val freq = state.bandFrequenciesHz.getOrElse(idx) { 0 }
                    val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                    Text(
                        text = "$freqLabel (${level / 100} dB)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { onBandLevelChange(idx, it.toInt().toShort()) },
                        valueRange = state.minLevelMb.toFloat()..state.maxLevelMb.toFloat(),
                        enabled = state.isEnabled
                    )
                }

                if (state.bassBoostSupported) {
                    Text(
                        text = "Bass Boost (${state.bassBoostStrength / 10}%)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = state.bassBoostStrength.toFloat(),
                        onValueChange = { onBassBoostChange(it.toInt().toShort()) },
                        valueRange = 0f..1000f,
                        enabled = state.isEnabled
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Long?,
    endOfVideo: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfVideo: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Sleep Timer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (remainingSec != null) {
                Text(
                    text = "Pauses in ${Formatters.formatDuration(remainingSec * 1000L)}",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (endOfVideo) {
                Text(
                    text = "Pauses at end of current video",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            listOf(15, 30, 45, 60).forEach { mins ->
                ListItem(
                    headlineContent = { Text("$mins minutes") },
                    modifier = Modifier.clickable {
                        onSelectMinutes(mins)
                        onDismiss()
                    }
                )
            }
            ListItem(
                headlineContent = { Text("End of current video") },
                modifier = Modifier.clickable {
                    onSelectEndOfVideo()
                    onDismiss()
                }
            )
            if (remainingSec != null || endOfVideo) {
                Button(
                    onClick = {
                        onCancelTimer()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn Off Sleep Timer")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<VideoItem>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = "Playback Queue (${queue.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn {
                itemsIndexed(queue) { idx, video ->
                    val isCurrent = idx == currentIndex
                    ListItem(
                        headlineContent = {
                            Text(
                                text = video.title,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = { Text(Formatters.formatDuration(video.durationMs)) },
                        trailingContent = {
                            if (queue.size > 1) {
                                IconButton(onClick = { onRemoveIndex(idx) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove")
                                }
                            }
                        },
                        modifier = Modifier.clickable {
                            onSelectIndex(idx)
                            onDismiss()
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettingsMenuSheet(
    qualityLabel: String,
    speedLabel: String,
    captionLabel: String,
    isAudioOnly: Boolean,
    onQualityClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onCaptionsClick: () -> Unit,
    onLockScreenClick: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onMoreClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            ListItem(
                leadingContent = { Icon(Icons.Default.Tune, contentDescription = null) },
                headlineContent = { Text("Quality") },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(qualityLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                },
                modifier = Modifier.clickable { onQualityClick() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Speed, contentDescription = null) },
                headlineContent = { Text("Playback speed") },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(speedLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                },
                modifier = Modifier.clickable { onSpeedClick() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.ClosedCaption, contentDescription = null) },
                headlineContent = { Text("Captions") },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(captionLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                },
                modifier = Modifier.clickable { onCaptionsClick() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Lock, contentDescription = null) },
                headlineContent = { Text("Lock screen") },
                modifier = Modifier.clickable { onLockScreenClick() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Headphones, contentDescription = null) },
                headlineContent = { Text("Audio-only mode") },
                supportingContent = { Text(if (isAudioOnly) "Active (screen-off ready)" else "Play audio in background") },
                trailingContent = {
                    Switch(checked = isAudioOnly, onCheckedChange = { onToggleAudioOnly() })
                },
                modifier = Modifier.clickable { onToggleAudioOnly() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                headlineContent = { Text("More") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                modifier = Modifier.clickable { onMoreClick() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorePlayerOptionsSheet(
    onAspectRatio: () -> Unit,
    onEqualizer: () -> Unit,
    onSleepTimer: () -> Unit,
    onQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            ListItem(
                leadingContent = { Icon(Icons.Default.AspectRatio, contentDescription = null) },
                headlineContent = { Text("Aspect ratio & zoom") },
                modifier = Modifier.clickable { onAspectRatio() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Equalizer, contentDescription = null) },
                headlineContent = { Text("Equalizer & bass boost") },
                modifier = Modifier.clickable { onEqualizer() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.Timer, contentDescription = null) },
                headlineContent = { Text("Sleep timer") },
                modifier = Modifier.clickable { onSleepTimer() }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                headlineContent = { Text("Playback queue") },
                modifier = Modifier.clickable { onQueue() }
            )
        }
    }
}
