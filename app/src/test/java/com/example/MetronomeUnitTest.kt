package com.example

import android.os.SystemClock
import com.example.audio.BeatTickEvent
import com.example.audio.ClickSynthesizer
import com.example.audio.MetronomeEngine
import com.example.data.MetronomePreferences
import com.example.data.SavedMetronomeSettings
import com.example.hardware.BeatFlashOutput
import com.example.model.AccentLevel
import com.example.model.SoundProfile
import com.example.model.TempoConstants
import com.example.model.TimeSignature
import com.example.ui.MetronomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

private class FakeMetronomePreferences : MetronomePreferences {
    private val state = MutableStateFlow(SavedMetronomeSettings())
    override val settings: Flow<SavedMetronomeSettings> = state

    override suspend fun saveBpm(bpm: Int) {
        state.value = state.value.copy(bpm = bpm)
    }

    override suspend fun saveTimeSignature(timeSignature: TimeSignature, groupingIndex: Int) {
        state.value = state.value.copy(timeSignature = timeSignature, groupingIndex = groupingIndex)
    }

    override suspend fun saveSoundProfile(profile: SoundProfile) {
        state.value = state.value.copy(soundProfile = profile)
    }

    override suspend fun saveVisualFlash(enabled: Boolean) {
        state.value = state.value.copy(visualFlashEnabled = enabled)
    }

    override suspend fun saveCameraFlash(enabled: Boolean) {
        state.value = state.value.copy(cameraFlashEnabled = enabled)
    }

    override suspend fun saveHaptic(enabled: Boolean) {
        state.value = state.value.copy(hapticEnabled = enabled)
    }
}

private class FakeMetronomeEngine : MetronomeEngine {
    var running = false
    var lastBpm = 120
    var lastPattern: List<AccentLevel> = emptyList()
    var lastProfile: SoundProfile = SoundProfile.WOODBLOCK
    private var listener: ((BeatTickEvent) -> Unit)? = null

    override fun start(onBeat: (BeatTickEvent) -> Unit) {
        running = true
        listener = onBeat
    }

    fun emitBeat(beatIndex: Int, measureCount: Long, accentLevel: AccentLevel) {
        listener?.invoke(
            BeatTickEvent(
                beatIndex = beatIndex,
                measureCount = measureCount,
                accentLevel = accentLevel,
                timestampNanos = 1_000_000L
            )
        )
    }

    override fun stop() {
        running = false
        listener = null
    }

    override fun updateTempo(bpm: Int) {
        lastBpm = bpm
    }

    override fun updatePattern(accents: List<AccentLevel>) {
        lastPattern = accents
    }

    override fun updateSoundProfile(profile: SoundProfile) {
        lastProfile = profile
    }

    override fun isRunning(): Boolean = running
}

private class FakeBeatFlashOutput(
    override val isFlashAvailable: Boolean = true
) : BeatFlashOutput {
    val pulses = mutableListOf<Pair<AccentLevel, Int>>()
    var turnOffCalls = 0
    var releaseCalls = 0

    override fun pulse(accentLevel: AccentLevel, bpm: Int) {
        pulses.add(accentLevel to bpm)
    }

    override fun turnOff() {
        turnOffCalls++
    }

    override fun release() {
        releaseCalls++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MetronomeUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `click synthesizer generates expected PCM amplitudes and empty muted array`() {
        for (profile in SoundProfile.entries) {
            val accent = ClickSynthesizer.synthesizeClick(profile, AccentLevel.ACCENT)
            val subAccent = ClickSynthesizer.synthesizeClick(profile, AccentLevel.SUB_ACCENT)
            val normal = ClickSynthesizer.synthesizeClick(profile, AccentLevel.NORMAL)
            val muted = ClickSynthesizer.synthesizeClick(profile, AccentLevel.MUTED)

            assertTrue("Accent buffer should not be empty for $profile", accent.isNotEmpty())
            assertTrue("Sub-accent buffer should not be empty for $profile", subAccent.isNotEmpty())
            assertTrue("Normal buffer should not be empty for $profile", normal.isNotEmpty())
            assertEquals(0, muted.size)

            val peakAccent = accent.maxOf { abs(it.toInt()) }
            val peakNormal = normal.maxOf { abs(it.toInt()) }
            assertTrue("Accent peak ($peakAccent) should exceed normal ($peakNormal)", peakAccent > peakNormal)
        }
    }

    @Test
    fun `all six time signatures configure correct beat counts and accent defaults`() = runTest {
        val engine = FakeMetronomeEngine()
        val vm = MetronomeViewModel(FakeMetronomePreferences(), engine)
        advanceUntilIdle()

        val expectedCounts = mapOf(
            TimeSignature.TWO_FOUR to 2,
            TimeSignature.THREE_FOUR to 3,
            TimeSignature.FOUR_FOUR to 4,
            TimeSignature.FIVE_EIGHT to 5,
            TimeSignature.SIX_EIGHT to 6,
            TimeSignature.SEVEN_EIGHT to 7
        )

        expectedCounts.forEach { (ts, count) ->
            vm.selectTimeSignature(ts)
            assertEquals(ts, vm.uiState.value.timeSignature)
            assertEquals(count, vm.uiState.value.beatAccents.size)
            assertEquals(AccentLevel.ACCENT, vm.uiState.value.beatAccents.first())
            assertEquals(count, engine.lastPattern.size)
        }
    }

    @Test
    fun `cycling odd meter grouping and individual beat accent updates pattern`() = runTest {
        val engine = FakeMetronomeEngine()
        val vm = MetronomeViewModel(FakeMetronomePreferences(), engine)
        advanceUntilIdle()

        vm.selectTimeSignature(TimeSignature.FIVE_EIGHT)
        assertEquals("3+2", vm.uiState.value.activeGroupingLabel)

        vm.cycleGrouping()
        assertEquals("2+3", vm.uiState.value.activeGroupingLabel)

        vm.cycleBeatAccent(0) // ACCENT -> SUB_ACCENT
        assertEquals(AccentLevel.SUB_ACCENT, vm.uiState.value.beatAccents[0])
        vm.cycleBeatAccent(0) // SUB_ACCENT -> NORMAL
        vm.cycleBeatAccent(0) // NORMAL -> MUTED
        assertEquals(AccentLevel.MUTED, vm.uiState.value.beatAccents[0])
    }

    @Test
    fun `bpm limit supports up to 500 bpm and tap tempo calculates accurately`() = runTest {
        var fakeTimeMs = 1_000L
        val engine = FakeMetronomeEngine()
        val vm = MetronomeViewModel(
            preferences = FakeMetronomePreferences(),
            engine = engine,
            timeProviderMs = { fakeTimeMs }
        )
        advanceUntilIdle()

        assertEquals(500, TempoConstants.MAX_BPM)

        vm.setBpm(10)
        assertEquals(TempoConstants.MIN_BPM, vm.uiState.value.bpm)

        vm.setBpm(500)
        assertEquals(500, vm.uiState.value.bpm)
        assertEquals(500, engine.lastBpm)

        vm.setBpm(750)
        assertEquals(500, vm.uiState.value.bpm)

        // Tap at 500ms intervals -> 120 BPM
        vm.tapTempo()
        fakeTimeMs += 500L
        vm.tapTempo()
        fakeTimeMs += 500L
        vm.tapTempo()
        assertEquals(120, vm.uiState.value.bpm)
        assertEquals(120, engine.lastBpm)
    }

    @Test
    fun `camera flash pulses on beats when enabled and turns off cleanly on stop or toggle`() = runTest {
        val engine = FakeMetronomeEngine()
        val flash = FakeBeatFlashOutput(isFlashAvailable = true)
        val vm = MetronomeViewModel(FakeMetronomePreferences(), engine, flash)
        advanceUntilIdle()

        vm.setBpm(480)
        vm.start()
        engine.emitBeat(0, 1L, AccentLevel.ACCENT)
        assertTrue("Flash should not pulse while camera flash toggle is off", flash.pulses.isEmpty())

        vm.toggleCameraFlash()
        assertTrue(vm.uiState.value.cameraFlashEnabled)
        engine.emitBeat(1, 1L, AccentLevel.NORMAL)
        assertEquals(listOf(AccentLevel.NORMAL to 480), flash.pulses)

        vm.stop()
        assertEquals(1, flash.turnOffCalls)

        vm.toggleCameraFlash() // off
        assertFalse(vm.uiState.value.cameraFlashEnabled)
        assertEquals(2, flash.turnOffCalls)

        vm.onAppBackgrounded()
        assertEquals(3, flash.turnOffCalls)
    }

    @Test
    fun `play and stop toggle engine state cleanly`() = runTest {
        val engine = FakeMetronomeEngine()
        val vm = MetronomeViewModel(FakeMetronomePreferences(), engine)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isPlaying)
        vm.togglePlayPause()
        assertTrue(vm.uiState.value.isPlaying)
        assertTrue(engine.isRunning())

        vm.togglePlayPause()
        assertFalse(vm.uiState.value.isPlaying)
        assertFalse(engine.isRunning())
    }
}
