package com.graphium.musicplayer.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.graphium.musicplayer.data.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerPreset(
    val name: String,
    val bandLevelsMb: List<Int>,
)

data class BandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
)

class AudioEffectManager(initialState: EqualizerState) {

    companion object {
        val BuiltInPresets: List<EqualizerPreset> = listOf(
            EqualizerPreset("Flat", listOf(0, 0, 0, 0, 0)),
            EqualizerPreset("Bass Boost", listOf(600, 400, 0, 0, 100)),
            EqualizerPreset("Rock", listOf(450, 200, -100, 300, 500)),
            EqualizerPreset("Pop", listOf(-100, 250, 450, 200, -100)),
            EqualizerPreset("Jazz", listOf(300, 150, -100, 200, 350)),
            EqualizerPreset("Classical", listOf(400, 250, -100, 250, 450)),
            EqualizerPreset("Vocal", listOf(-200, 100, 450, 350, 100)),
            EqualizerPreset("Electronic", listOf(500, 300, 0, 250, 500)),
            EqualizerPreset("Hip-Hop", listOf(600, 450, 50, 150, 300)),
            EqualizerPreset("Acoustic", listOf(300, 200, 150, 250, 200)),
        )
    }

    private var audioSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private val _bands = MutableStateFlow(
        listOf(
            BandInfo(0, 60, "60Hz"),
            BandInfo(1, 230, "230Hz"),
            BandInfo(2, 910, "910Hz"),
            BandInfo(3, 3600, "3.6kHz"),
            BandInfo(4, 14000, "14kHz"),
        )
    )
    val bands: StateFlow<List<BandInfo>> = _bands.asStateFlow()

    private val _levelRangeMb = MutableStateFlow(-1500 to 1500)
    val levelRangeMb: StateFlow<Pair<Int, Int>> = _levelRangeMb.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == audioSessionId) return
        releaseEffects()
        audioSessionId = sessionId

        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            if (range.size >= 2) {
                _levelRangeMb.value = range[0].toInt() to range[1].toInt()
            }
            val detectedBands = (0 until numBands).map { idx ->
                val hz = eq.getCenterFreq(idx.toShort()) / 1000
                val label = if (hz >= 1000) {
                    val khz = hz / 1000.0
                    if (khz % 1.0 == 0.0) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
                } else {
                    "${hz}Hz"
                }
                BandInfo(idx, hz, label)
            }
            _bands.value = detectedBands

            if (_state.value.bandLevelsMb.size != numBands) {
                val resized = List(numBands) { i -> _state.value.bandLevelsMb.getOrElse(i) { 0 } }
                _state.value = _state.value.copy(bandLevelsMb = resized)
            }
        }

        runCatching { bassBoost = BassBoost(0, sessionId) }
        runCatching { virtualizer = Virtualizer(0, sessionId) }
        runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }

        applyCurrentState()
    }

    fun updateState(newState: EqualizerState) {
        _state.value = newState
        applyCurrentState()
    }

    fun setEnabled(enabled: Boolean): EqualizerState {
        val next = _state.value.copy(enabled = enabled)
        updateState(next)
        return next
    }

    fun selectPreset(preset: EqualizerPreset): EqualizerState {
        val bandCount = _bands.value.size
        val levels = List(bandCount) { i -> preset.bandLevelsMb.getOrElse(i) { 0 } }
        val next = _state.value.copy(
            enabled = true,
            presetName = preset.name,
            bandLevelsMb = levels,
        )
        updateState(next)
        return next
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerState {
        val (minMb, maxMb) = _levelRangeMb.value
        val clamped = levelMb.coerceIn(minMb, maxMb)
        val updated = _state.value.bandLevelsMb.toMutableList()
        while (updated.size <= bandIndex) updated.add(0)
        updated[bandIndex] = clamped
        val next = _state.value.copy(
            enabled = true,
            presetName = "Custom",
            bandLevelsMb = updated,
        )
        updateState(next)
        return next
    }

    fun setBassBoost(strength: Int): EqualizerState {
        val next = _state.value.copy(bassBoostStrength = strength.coerceIn(0, 1000))
        updateState(next)
        return next
    }

    fun setVirtualizer(strength: Int): EqualizerState {
        val next = _state.value.copy(virtualizerStrength = strength.coerceIn(0, 1000))
        updateState(next)
        return next
    }

    fun setLoudnessGain(gainMb: Int): EqualizerState {
        val next = _state.value.copy(loudnessGainMb = gainMb.coerceIn(0, 1000))
        updateState(next)
        return next
    }

    private fun applyCurrentState() {
        val st = _state.value
        val (minMb, maxMb) = _levelRangeMb.value

        runCatching {
            equalizer?.let { eq ->
                eq.enabled = st.enabled
                val numBands = eq.numberOfBands.toInt()
                for (i in 0 until numBands) {
                    val lvl = st.bandLevelsMb.getOrElse(i) { 0 }.coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(i.toShort(), lvl)
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = st.enabled && st.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(st.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = st.enabled && st.virtualizerStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(st.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                le.enabled = st.enabled && st.loudnessGainMb > 0
                le.setTargetGain(st.loudnessGainMb.coerceIn(0, 1000))
            }
        }
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        audioSessionId = 0
    }
}
