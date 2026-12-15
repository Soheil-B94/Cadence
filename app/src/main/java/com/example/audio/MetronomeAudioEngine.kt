package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import com.example.model.AccentLevel
import com.example.model.SoundProfile
import com.example.model.TempoConstants
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

data class BeatTickEvent(
    val beatIndex: Int,
    val measureCount: Long,
    val accentLevel: AccentLevel,
    val timestampNanos: Long
)

interface MetronomeEngine {
    fun start(onBeat: (BeatTickEvent) -> Unit)
    fun stop()
    fun updateTempo(bpm: Int)
    fun updatePattern(accents: List<AccentLevel>)
    fun updateSoundProfile(profile: SoundProfile)
    fun isRunning(): Boolean
}

class AudioTrackMetronomeEngine(
    initialBpm: Int = 120,
    initialAccents: List<AccentLevel> = listOf(
        AccentLevel.ACCENT,
        AccentLevel.NORMAL,
        AccentLevel.SUB_ACCENT,
        AccentLevel.NORMAL
    ),
    initialProfile: SoundProfile = SoundProfile.WOODBLOCK
) : MetronomeEngine {

    private val running = AtomicBoolean(false)
    private val bpmRef = AtomicInteger(initialBpm)
    private val patternRef = AtomicReference(initialAccents)
    private val profileRef = AtomicReference(initialProfile)

    private var workerThread: Thread? = null

    private val clickCache: Map<Pair<SoundProfile, AccentLevel>, ShortArray> by lazy {
        buildMap {
            for (profile in SoundProfile.entries) {
                for (accent in AccentLevel.entries) {
                    put(profile to accent, ClickSynthesizer.synthesizeClick(profile, accent))
                }
            }
        }
    }

    override fun isRunning(): Boolean = running.get()

    override fun updateTempo(bpm: Int) {
        bpmRef.set(bpm.coerceIn(TempoConstants.MIN_BPM, TempoConstants.MAX_BPM))
    }

    override fun updatePattern(accents: List<AccentLevel>) {
        if (accents.isNotEmpty()) {
            patternRef.set(accents)
        }
    }

    override fun updateSoundProfile(profile: SoundProfile) {
        profileRef.set(profile)
    }

    override fun start(onBeat: (BeatTickEvent) -> Unit) {
        if (!running.compareAndSet(false, true)) return

        val thread = Thread({
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            } catch (_: Throwable) {
            }
            runAudioLoop(onBeat)
        }, "CadenceAudioEngine")
        workerThread = thread
        thread.start()
    }

    override fun stop() {
        running.set(false)
        val thread = workerThread
        workerThread = null
        if (thread != null && Thread.currentThread() !== thread) {
            try {
                thread.join(300)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun runAudioLoop(onBeat: (BeatTickEvent) -> Unit) {
        val sampleRate = ClickSynthesizer.SAMPLE_RATE
        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val chunkFrames = 512
        val targetBufferBytes = maxOf(minBufferBytes, chunkFrames * 2 * 2)

        val audioTrack = createAudioTrack(sampleRate, targetBufferBytes)
        if (audioTrack == null) {
            runFallbackTimerLoop(onBeat)
            return
        }

        try {
            audioTrack.play()

            val buffer = ShortArray(chunkFrames)
            var beatIndex = 0
            var measureCount = 1L
            var sampleInBeat = 0
            var activeClick: ShortArray = ShortArray(0)
            var activeClickCursor = 0

            while (running.get()) {
                val pattern = patternRef.get()
                if (beatIndex >= pattern.size) {
                    beatIndex = 0
                }
                val currentBpm = bpmRef.get()
                val samplesPerBeat = ((sampleRate * 60.0) / currentBpm).roundToInt().coerceAtLeast(1)

                buffer.fill(0)

                for (i in 0 until chunkFrames) {
                    if (sampleInBeat >= samplesPerBeat) {
                        sampleInBeat = 0
                        beatIndex = (beatIndex + 1) % pattern.size
                        if (beatIndex == 0) {
                            measureCount++
                        }
                    }

                    if (sampleInBeat == 0) {
                        val accent = pattern[beatIndex]
                        val profile = profileRef.get()
                        activeClick = clickCache[profile to accent] ?: ShortArray(0)
                        activeClickCursor = 0
                        onBeat(
                            BeatTickEvent(
                                beatIndex = beatIndex,
                                measureCount = measureCount,
                                accentLevel = accent,
                                timestampNanos = SystemClock.elapsedRealtimeNanos()
                            )
                        )
                    }

                    if (activeClickCursor < activeClick.size) {
                        buffer[i] = activeClick[activeClickCursor]
                        activeClickCursor++
                    }

                    sampleInBeat++
                }

                val written = audioTrack.write(buffer, 0, chunkFrames)
                if (written < 0) {
                    break
                }
            }
        } catch (_: Throwable) {
        } finally {
            try {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun runFallbackTimerLoop(onBeat: (BeatTickEvent) -> Unit) {
        var beatIndex = 0
        var measureCount = 1L
        while (running.get()) {
            val pattern = patternRef.get()
            if (beatIndex >= pattern.size) beatIndex = 0
            val accent = pattern[beatIndex]
            onBeat(
                BeatTickEvent(
                    beatIndex = beatIndex,
                    measureCount = measureCount,
                    accentLevel = accent,
                    timestampNanos = SystemClock.elapsedRealtimeNanos()
                )
            )
            val intervalMs = (60_000L / bpmRef.get().coerceAtLeast(30))
            try {
                Thread.sleep(intervalMs)
            } catch (_: InterruptedException) {
                break
            }
            beatIndex = (beatIndex + 1) % pattern.size
            if (beatIndex == 0) measureCount++
        }
    }

    private fun createAudioTrack(sampleRate: Int, bufferBytes: Int): AudioTrack? {
        return try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build()

            val builder = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            val track = builder.build()
            if (track.state == AudioTrack.STATE_INITIALIZED) track else {
                track.release()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
