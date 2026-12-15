package com.nexttube.player.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexttube.player.data.local.datastore.SettingsDataStore
import com.nexttube.player.domain.model.AccentColorOption
import com.nexttube.player.domain.model.AppSettings
import com.nexttube.player.domain.model.OrientationPreference
import com.nexttube.player.domain.model.SubtitleColorOption
import com.nexttube.player.domain.model.SubtitlePositionOption
import com.nexttube.player.domain.model.ThemeMode
import com.nexttube.player.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    dataStore: SettingsDataStore,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Settings", fontWeight = FontWeight.Bold) })
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Appearance
            item { SettingsHeader("Appearance") }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Theme", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.appearance.themeMode == mode,
                                onClick = { scope.launch { dataStore.updateThemeMode(mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Accent Color", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentColorOption.entries.forEach { option ->
                            val selected = settings.appearance.accentColor == option
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(option.hex))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { scope.launch { dataStore.updateAccentColor(option) } }
                            )
                        }
                    }
                }
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Playback
            item { SettingsHeader("Playback") }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        "Default Speed: ${Formatters.formatSpeed(settings.playback.defaultSpeed)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = settings.playback.defaultSpeed,
                        onValueChange = {
                            val stepped = (Math.round(it * 4f) / 4f).coerceIn(0.25f, 3.0f)
                            scope.launch { dataStore.updateDefaultSpeed(stepped) }
                        },
                        valueRange = 0.25f..3.0f
                    )
                    Text("Orientation", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrientationPreference.entries.forEach { ori ->
                            FilterChip(
                                selected = settings.playback.orientationPreference == ori,
                                onClick = { scope.launch { dataStore.updateOrientation(ori) } },
                                label = { Text(ori.label) }
                            )
                        }
                    }
                }
            }
            item {
                SwitchSettingItem(
                    title = "Remember Playback Speed",
                    checked = settings.playback.rememberSpeed,
                    onCheckedChange = { scope.launch { dataStore.updateRememberSpeed(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Reset Speed for New Video",
                    checked = settings.playback.resetSpeedForNewVideo,
                    onCheckedChange = { scope.launch { dataStore.updateResetSpeedNew(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Auto-Play Next Video",
                    checked = settings.playback.autoPlayNext,
                    onCheckedChange = { scope.launch { dataStore.updateAutoPlayNext(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Resume Playback Automatically",
                    checked = settings.playback.resumePlayback,
                    onCheckedChange = { scope.launch { dataStore.updateResumePlayback(it) } }
                )
            }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("Skip Interval: ${settings.playback.defaultSkipSeconds}s", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = settings.playback.defaultSkipSeconds == sec,
                                onClick = { scope.launch { dataStore.updateDefaultSkipSeconds(sec) } },
                                label = { Text("${sec}s") }
                            )
                        }
                    }
                }
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Gestures
            item { SettingsHeader("Touch Gestures") }
            item {
                SwitchSettingItem(
                    title = "Double Tap to Seek / Play-Pause",
                    checked = settings.gestures.doubleTapEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateDoubleTapEnabled(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Hold Right Side for 2x Speed",
                    checked = settings.gestures.holdTo2xEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateHoldTo2x(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Left Vertical Swipe (Brightness)",
                    checked = settings.gestures.brightnessGestureEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateBrightnessGesture(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Right Vertical Swipe (Volume)",
                    checked = settings.gestures.volumeGestureEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateVolumeGesture(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Horizontal Swipe to Seek",
                    checked = settings.gestures.horizontalSeekEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateHorizontalSeek(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Pinch to Zoom",
                    checked = settings.gestures.pinchToZoomEnabled,
                    onCheckedChange = { scope.launch { dataStore.updatePinchZoom(it) } }
                )
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Subtitles
            item { SettingsHeader("Subtitles") }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("Text Size: ${settings.subtitles.textSizeSp.toInt()}sp", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.subtitles.textSizeSp,
                        onValueChange = { scope.launch { dataStore.updateSubtitleSize(it) } },
                        valueRange = 12f..32f
                    )
                    Text("Subtitle Color", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleColorOption.entries.forEach { c ->
                            FilterChip(
                                selected = settings.subtitles.color == c,
                                onClick = { scope.launch { dataStore.updateSubtitleColor(c) } },
                                label = { Text(c.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Subtitle Position", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitlePositionOption.entries.forEach { pos ->
                            FilterChip(
                                selected = settings.subtitles.position == pos,
                                onClick = { scope.launch { dataStore.updateSubtitlePosition(pos) } },
                                label = { Text(pos.label) }
                            )
                        }
                    }
                }
            }

            item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

            // Background & PiP & Data
            item { SettingsHeader("Background, PiP & Storage") }
            item {
                SwitchSettingItem(
                    title = "Background & Screen-Off Playback",
                    checked = settings.background.backgroundPlaybackEnabled,
                    onCheckedChange = { scope.launch { dataStore.updateBackgroundPlayback(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Picture-in-Picture (PiP)",
                    checked = settings.background.pipEnabled,
                    onCheckedChange = { scope.launch { dataStore.updatePipEnabled(it) } }
                )
            }
            item {
                SwitchSettingItem(
                    title = "Start Videos in Audio-Only Mode",
                    checked = settings.background.audioOnlyByDefault,
                    onCheckedChange = { scope.launch { dataStore.updateAudioOnlyDefault(it) } }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Clear Thumbnail Cache") },
                    trailingContent = {
                        TextButton(onClick = { context.cacheDir.deleteRecursively() }) {
                            Text("Clear")
                        }
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Clear Playback History") },
                    trailingContent = {
                        TextButton(onClick = onClearHistory) { Text("Clear") }
                    }
                )
            }
            item {
                ListItem(
                    headlineContent = { Text("Clear Search History") },
                    trailingContent = {
                        TextButton(onClick = onClearSearchHistory) { Text("Clear") }
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingsHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun SwitchSettingItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}
