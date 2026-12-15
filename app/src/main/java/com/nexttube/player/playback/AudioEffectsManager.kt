package com.nexttube.player.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val bandCount: Int = 0,
    val minLevelMb: Short = -1500,
    val maxLevelMb: Short = 1500,
    val bandFrequenciesHz: List<Int> = emptyList(),
    val bandLevelsMb: List<Short> = emptyList(),
    val presets: List<String> = emptyList(),
    val currentPresetIndex: Int = -1,
    val bassBoostSupported: Boolean = false,
    val bassBoostStrength: Short = 0 // 0..1000
)

class AudioEffectsManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId

        val eq = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        val bb = runCatching { BassBoost(0, audioSessionId) }.getOrNull()

        equalizer = eq
        bassBoost = bb

        if (eq == null) {
            _state.value = EqualizerState(isSupported = false)
            return
        }

        val numBands = eq.numberOfBands.toInt().coerceAtLeast(0)
        val range = eq.bandLevelRange
        val minMb = range.getOrElse(0) { (-1500).toShort() }
        val maxMb = range.getOrElse(1) { 1500.toShort() }
        val freqs = (0 until numBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
        val levels = (0 until numBands).map { eq.getBandLevel(it.toShort()) }
        val presets = (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) }

        _state.value = EqualizerState(
            isSupported = true,
            isEnabled = eq.enabled,
            bandCount = numBands,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bandFrequenciesHz = freqs,
            bandLevelsMb = levels,
            presets = presets,
            currentPresetIndex = eq.currentPreset.toInt(),
            bassBoostSupported = bb?.strengthSupported == true,
            bassBoostStrength = bb?.roundedStrength ?: 0
        )
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
            _state.value = _state.value.copy(isEnabled = equalizer?.enabled == true)
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Short) {
        val eq = equalizer ?: return
        runCatching {
            eq.setBandLevel(bandIndex.toShort(), levelMb)
            val updated = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()) }
            _state.value = _state.value.copy(bandLevelsMb = updated, currentPresetIndex = -1)
        }
    }

    fun selectPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        runCatching {
            eq.usePreset(presetIndex.toShort())
            val updated = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()) }
            _state.value = _state.value.copy(
                bandLevelsMb = updated,
                currentPresetIndex = presetIndex
            )
        }
    }

    fun setBassBoost(strength: Short) {
        val bb = bassBoost ?: return
        if (!bb.strengthSupported) return
        runCatching {
            val clamped = strength.coerceIn(0, 1000)
            bb.setStrength(clamped)
            _state.value = _state.value.copy(bassBoostStrength = bb.roundedStrength)
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
    }
}
