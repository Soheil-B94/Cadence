package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioTrackMetronomeEngine
import com.example.audio.MetronomeEngine
import com.example.data.MetronomePreferences
import com.example.hardware.BeatFlashOutput
import com.example.model.AccentLevel
import com.example.model.SoundProfile
import com.example.model.TempoConstants
import com.example.model.TimeSignature
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

object NoOpBeatFlashOutput : BeatFlashOutput {
    override val isFlashAvailable: Boolean = false
    override fun pulse(accentLevel: AccentLevel, bpm: Int) = Unit
    override fun turnOff() = Unit
    override fun release() = Unit
}

data class MetronomeUiState(
    val isPlaying: Boolean = false,
    val bpm: Int = TempoConstants.DEFAULT_BPM,
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val groupingIndex: Int = 0,
    val beatAccents: List<AccentLevel> = TimeSignature.FOUR_FOUR.groupings[0].pattern,
    val currentBeatIndex: Int = -1,
    val currentBeatAccent: AccentLevel = AccentLevel.ACCENT,
    val beatTriggerId: Long = 0L,
    val beatTimestampNanos: Long = 0L,
    val measureCount: Long = 1L,
    val soundProfile: SoundProfile = SoundProfile.WOODBLOCK,
    val visualFlashEnabled: Boolean = true,
    val cameraFlashEnabled: Boolean = false,
    val isCameraFlashAvailable: Boolean = false,
    val hapticEnabled: Boolean = false
) {
    val activeGroupingLabel: String
        get() = timeSignature.groupings.getOrNull(groupingIndex)?.label
            ?: timeSignature.groupings.first().label

    val hasMultipleGroupings: Boolean
        get() = timeSignature.groupings.size > 1
}

class MetronomeViewModel(
    private val preferences: MetronomePreferences,
    private val engine: MetronomeEngine = AudioTrackMetronomeEngine(),
    private val flashOutput: BeatFlashOutput = NoOpBeatFlashOutput,
    private val timeProviderMs: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MetronomeUiState(isCameraFlashAvailable = flashOutput.isFlashAvailable)
    )
    val uiState: StateFlow<MetronomeUiState> = _uiState.asStateFlow()

    private val tapTimestamps = ArrayDeque<Long>()
    private var saveBpmJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = preferences.settings.first()
            val accents = saved.timeSignature.groupings[saved.groupingIndex].pattern
            engine.updateTempo(saved.bpm)
            engine.updatePattern(accents)
            engine.updateSoundProfile(saved.soundProfile)
            _uiState.update {
                it.copy(
                    bpm = saved.bpm,
                    timeSignature = saved.timeSignature,
                    groupingIndex = saved.groupingIndex,
                    beatAccents = accents,
                    soundProfile = saved.soundProfile,
                    visualFlashEnabled = saved.visualFlashEnabled,
                    cameraFlashEnabled = saved.cameraFlashEnabled,
                    isCameraFlashAvailable = flashOutput.isFlashAvailable,
                    hapticEnabled = saved.hapticEnabled
                )
            }
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) {
            stop()
        } else {
            start()
        }
    }

    fun start() {
        val current = _uiState.value
        if (current.isPlaying) return

        engine.updateTempo(current.bpm)
        engine.updatePattern(current.beatAccents)
        engine.updateSoundProfile(current.soundProfile)

        _uiState.update { it.copy(isPlaying = true, currentBeatIndex = -1) }
        engine.start { event ->
            val snapshot = _uiState.value
            if (snapshot.cameraFlashEnabled) {
                flashOutput.pulse(event.accentLevel, snapshot.bpm)
            }
            _uiState.update { state ->
                state.copy(
                    currentBeatIndex = event.beatIndex,
                    currentBeatAccent = event.accentLevel,
                    beatTriggerId = state.beatTriggerId + 1L,
                    beatTimestampNanos = event.timestampNanos,
                    measureCount = event.measureCount
                )
            }
        }
    }

    fun stop() {
        engine.stop()
        flashOutput.turnOff()
        _uiState.update {
            it.copy(
                isPlaying = false,
                currentBeatIndex = -1,
                measureCount = 1L
            )
        }
    }

    fun setBpm(newBpm: Int) {
        val clamped = newBpm.coerceIn(TempoConstants.MIN_BPM, TempoConstants.MAX_BPM)
        if (_uiState.value.bpm == clamped) return

        engine.updateTempo(clamped)
        _uiState.update { it.copy(bpm = clamped) }

        saveBpmJob?.cancel()
        saveBpmJob = viewModelScope.launch {
            delay(250)
            preferences.saveBpm(clamped)
        }
    }

    fun nudgeBpm(delta: Int) {
        setBpm(_uiState.value.bpm + delta)
    }

    fun selectTimeSignature(timeSignature: TimeSignature) {
        val pattern = timeSignature.groupings[0].pattern
        engine.updatePattern(pattern)
        _uiState.update {
            it.copy(
                timeSignature = timeSignature,
                groupingIndex = 0,
                beatAccents = pattern,
                currentBeatIndex = if (it.isPlaying) it.currentBeatIndex % timeSignature.beats else -1
            )
        }
        viewModelScope.launch {
            preferences.saveTimeSignature(timeSignature, 0)
        }
    }

    fun cycleGrouping() {
        val ts = _uiState.value.timeSignature
        if (ts.groupings.size <= 1) return

        val nextIndex = (_uiState.value.groupingIndex + 1) % ts.groupings.size
        val pattern = ts.groupings[nextIndex].pattern
        engine.updatePattern(pattern)
        _uiState.update {
            it.copy(
                groupingIndex = nextIndex,
                beatAccents = pattern
            )
        }
        viewModelScope.launch {
            preferences.saveTimeSignature(ts, nextIndex)
        }
    }

    fun cycleBeatAccent(beatIndex: Int) {
        val currentAccents = _uiState.value.beatAccents
        if (beatIndex !in currentAccents.indices) return

        val updated = currentAccents.toMutableList().apply {
            this[beatIndex] = this[beatIndex].next()
        }
        engine.updatePattern(updated)
        _uiState.update { it.copy(beatAccents = updated) }
    }

    fun tapTempo() {
        val now = timeProviderMs()
        val last = tapTimestamps.lastOrNull()
        if (last != null && now - last > 2_500L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        while (tapTimestamps.size > 5) {
            tapTimestamps.removeFirst()
        }

        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> (b - a).coerceAtLeast(1L) }
            val avgMs = intervals.average()
            if (avgMs > 0.0) {
                val tappedBpm = (60_000.0 / avgMs).roundToInt()
                    .coerceIn(TempoConstants.MIN_BPM, TempoConstants.MAX_BPM)
                setBpm(tappedBpm)
            }
        }
    }

    fun selectSoundProfile(profile: SoundProfile) {
        engine.updateSoundProfile(profile)
        _uiState.update { it.copy(soundProfile = profile) }
        viewModelScope.launch {
            preferences.saveSoundProfile(profile)
        }
    }

    fun toggleVisualFlash() {
        val next = !_uiState.value.visualFlashEnabled
        _uiState.update { it.copy(visualFlashEnabled = next) }
        viewModelScope.launch {
            preferences.saveVisualFlash(next)
        }
    }

    fun toggleCameraFlash() {
        val next = !_uiState.value.cameraFlashEnabled
        if (!next) {
            flashOutput.turnOff()
        }
        _uiState.update { it.copy(cameraFlashEnabled = next) }
        viewModelScope.launch {
            preferences.saveCameraFlash(next)
        }
    }

    fun toggleHaptic() {
        val next = !_uiState.value.hapticEnabled
        _uiState.update { it.copy(hapticEnabled = next) }
        viewModelScope.launch {
            preferences.saveHaptic(next)
        }
    }

    fun onAppBackgrounded() {
        flashOutput.turnOff()
    }

    override fun onCleared() {
        engine.stop()
        flashOutput.release()
        super.onCleared()
    }

    class Factory(
        private val preferences: MetronomePreferences,
        private val flashOutput: BeatFlashOutput = NoOpBeatFlashOutput
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MetronomeViewModel(
                preferences = preferences,
                flashOutput = flashOutput
            ) as T
        }
    }
}
