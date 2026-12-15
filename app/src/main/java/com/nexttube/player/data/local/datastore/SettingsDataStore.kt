package com.nexttube.player.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexttube.player.domain.model.AccentColorOption
import com.nexttube.player.domain.model.AppSettings
import com.nexttube.player.domain.model.AppearanceSettings
import com.nexttube.player.domain.model.BackgroundSettings
import com.nexttube.player.domain.model.GestureSettings
import com.nexttube.player.domain.model.OrientationPreference
import com.nexttube.player.domain.model.PlaybackSettings
import com.nexttube.player.domain.model.SubtitleColorOption
import com.nexttube.player.domain.model.SubtitlePositionOption
import com.nexttube.player.domain.model.SubtitleSettings
import com.nexttube.player.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nexttube_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val REMEMBER_SPEED = booleanPreferencesKey("remember_speed")
        val RESET_SPEED_NEW = booleanPreferencesKey("reset_speed_new")
        val ORIENTATION = stringPreferencesKey("orientation")
        val AUTO_ROTATE = booleanPreferencesKey("auto_rotate")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val DEFAULT_SKIP_SEC = intPreferencesKey("default_skip_sec")
        val PREFERRED_QUALITY = intPreferencesKey("preferred_quality")

        val DOUBLE_TAP_ENABLED = booleanPreferencesKey("double_tap_enabled")
        val DOUBLE_TAP_INTERVAL = intPreferencesKey("double_tap_interval")
        val BRIGHTNESS_GESTURE = booleanPreferencesKey("brightness_gesture")
        val VOLUME_GESTURE = booleanPreferencesKey("volume_gesture")
        val HOLD_TO_2X = booleanPreferencesKey("hold_to_2x")
        val HORIZONTAL_SEEK = booleanPreferencesKey("horizontal_seek")
        val PINCH_ZOOM = booleanPreferencesKey("pinch_zoom")

        val SUBTITLE_SIZE = floatPreferencesKey("subtitle_size")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_POSITION = stringPreferencesKey("subtitle_position")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val COMPACT_CONTROLS = booleanPreferencesKey("compact_controls")

        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val AUDIO_ONLY_DEFAULT = booleanPreferencesKey("audio_only_default")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            playback = PlaybackSettings(
                defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
                rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: true,
                resetSpeedForNewVideo = prefs[Keys.RESET_SPEED_NEW] ?: false,
                orientationPreference = enumValueOrDefault(prefs[Keys.ORIENTATION], OrientationPreference.AUTO),
                autoRotate = prefs[Keys.AUTO_ROTATE] ?: true,
                autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
                resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
                defaultSkipSeconds = prefs[Keys.DEFAULT_SKIP_SEC] ?: 10,
                preferredQualityHeight = prefs[Keys.PREFERRED_QUALITY] ?: 0
            ),
            gestures = GestureSettings(
                doubleTapEnabled = prefs[Keys.DOUBLE_TAP_ENABLED] ?: true,
                doubleTapIntervalSeconds = prefs[Keys.DOUBLE_TAP_INTERVAL] ?: 10,
                brightnessGestureEnabled = prefs[Keys.BRIGHTNESS_GESTURE] ?: true,
                volumeGestureEnabled = prefs[Keys.VOLUME_GESTURE] ?: true,
                holdTo2xEnabled = prefs[Keys.HOLD_TO_2X] ?: true,
                horizontalSeekEnabled = prefs[Keys.HORIZONTAL_SEEK] ?: true,
                pinchToZoomEnabled = prefs[Keys.PINCH_ZOOM] ?: true
            ),
            subtitles = SubtitleSettings(
                textSizeSp = prefs[Keys.SUBTITLE_SIZE] ?: 18f,
                color = enumValueOrDefault(prefs[Keys.SUBTITLE_COLOR], SubtitleColorOption.WHITE),
                backgroundOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: 0.55f,
                position = enumValueOrDefault(prefs[Keys.SUBTITLE_POSITION], SubtitlePositionOption.BOTTOM),
                defaultLanguage = prefs[Keys.SUBTITLE_LANGUAGE] ?: "en"
            ),
            appearance = AppearanceSettings(
                themeMode = enumValueOrDefault(prefs[Keys.THEME_MODE], ThemeMode.DARK),
                accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorOption.CRIMSON),
                compactControls = prefs[Keys.COMPACT_CONTROLS] ?: false
            ),
            background = BackgroundSettings(
                backgroundPlaybackEnabled = prefs[Keys.BACKGROUND_PLAYBACK] ?: true,
                pipEnabled = prefs[Keys.PIP_ENABLED] ?: true,
                audioOnlyByDefault = prefs[Keys.AUDIO_ONLY_DEFAULT] ?: false
            )
        )
    }

    suspend fun updateDefaultSpeed(speed: Float) = edit { it[Keys.DEFAULT_SPEED] = speed }
    suspend fun updateRememberSpeed(v: Boolean) = edit { it[Keys.REMEMBER_SPEED] = v }
    suspend fun updateResetSpeedNew(v: Boolean) = edit { it[Keys.RESET_SPEED_NEW] = v }
    suspend fun updateOrientation(v: OrientationPreference) = edit { it[Keys.ORIENTATION] = v.name }
    suspend fun updateAutoRotate(v: Boolean) = edit { it[Keys.AUTO_ROTATE] = v }
    suspend fun updateAutoPlayNext(v: Boolean) = edit { it[Keys.AUTO_PLAY_NEXT] = v }
    suspend fun updateResumePlayback(v: Boolean) = edit { it[Keys.RESUME_PLAYBACK] = v }
    suspend fun updateDefaultSkipSeconds(v: Int) = edit { it[Keys.DEFAULT_SKIP_SEC] = v }
    suspend fun updatePreferredQuality(v: Int) = edit { it[Keys.PREFERRED_QUALITY] = v }

    suspend fun updateDoubleTapEnabled(v: Boolean) = edit { it[Keys.DOUBLE_TAP_ENABLED] = v }
    suspend fun updateDoubleTapInterval(v: Int) = edit { it[Keys.DOUBLE_TAP_INTERVAL] = v }
    suspend fun updateBrightnessGesture(v: Boolean) = edit { it[Keys.BRIGHTNESS_GESTURE] = v }
    suspend fun updateVolumeGesture(v: Boolean) = edit { it[Keys.VOLUME_GESTURE] = v }
    suspend fun updateHoldTo2x(v: Boolean) = edit { it[Keys.HOLD_TO_2X] = v }
    suspend fun updateHorizontalSeek(v: Boolean) = edit { it[Keys.HORIZONTAL_SEEK] = v }
    suspend fun updatePinchZoom(v: Boolean) = edit { it[Keys.PINCH_ZOOM] = v }

    suspend fun updateSubtitleSize(v: Float) = edit { it[Keys.SUBTITLE_SIZE] = v }
    suspend fun updateSubtitleColor(v: SubtitleColorOption) = edit { it[Keys.SUBTITLE_COLOR] = v.name }
    suspend fun updateSubtitleBgOpacity(v: Float) = edit { it[Keys.SUBTITLE_BG_OPACITY] = v }
    suspend fun updateSubtitlePosition(v: SubtitlePositionOption) = edit { it[Keys.SUBTITLE_POSITION] = v.name }
    suspend fun updateSubtitleLanguage(v: String) = edit { it[Keys.SUBTITLE_LANGUAGE] = v }

    suspend fun updateThemeMode(v: ThemeMode) = edit { it[Keys.THEME_MODE] = v.name }
    suspend fun updateAccentColor(v: AccentColorOption) = edit { it[Keys.ACCENT_COLOR] = v.name }
    suspend fun updateCompactControls(v: Boolean) = edit { it[Keys.COMPACT_CONTROLS] = v }

    suspend fun updateBackgroundPlayback(v: Boolean) = edit { it[Keys.BACKGROUND_PLAYBACK] = v }
    suspend fun updatePipEnabled(v: Boolean) = edit { it[Keys.PIP_ENABLED] = v }
    suspend fun updateAudioOnlyDefault(v: Boolean) = edit { it[Keys.AUDIO_ONLY_DEFAULT] = v }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T {
        if (value == null) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
