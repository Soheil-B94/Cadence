package com.example.audio

import com.example.model.AccentLevel
import com.example.model.SoundProfile
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ClickSynthesizer {
    const val SAMPLE_RATE = 44_100

    fun synthesizeClick(profile: SoundProfile, accent: AccentLevel): ShortArray {
        if (accent == AccentLevel.MUTED) return ShortArray(0)

        return when (profile) {
            SoundProfile.WOODBLOCK -> generateWoodblock(accent)
            SoundProfile.STUDIO_CLICK -> generateStudioClick(accent)
            SoundProfile.DIGITAL -> generateDigitalBeep(accent)
        }
    }

    private fun generateWoodblock(accent: AccentLevel): ShortArray {
        val durationSamples = (SAMPLE_RATE * 0.032).toInt()
        val (baseFreq, overtoneFreq, amp) = when (accent) {
            AccentLevel.ACCENT -> Triple(1560.0, 2340.0, 0.92)
            AccentLevel.SUB_ACCENT -> Triple(1180.0, 1770.0, 0.72)
            AccentLevel.NORMAL -> Triple(880.0, 1320.0, 0.54)
            AccentLevel.MUTED -> return ShortArray(0)
        }
        return ShortArray(durationSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val attack = minOf(1.0, i / (SAMPLE_RATE * 0.0012))
            val decay = exp(-t * 145.0)
            val body = 0.72 * sin(2.0 * PI * baseFreq * t) +
                0.28 * sin(2.0 * PI * overtoneFreq * t) * exp(-t * 220.0)
            val sample = body * attack * decay * amp
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun generateStudioClick(accent: AccentLevel): ShortArray {
        val durationSamples = (SAMPLE_RATE * 0.018).toInt()
        val (freq, amp) = when (accent) {
            AccentLevel.ACCENT -> 2150.0 to 0.95
            AccentLevel.SUB_ACCENT -> 1520.0 to 0.74
            AccentLevel.NORMAL -> 1080.0 to 0.52
            AccentLevel.MUTED -> return ShortArray(0)
        }
        return ShortArray(durationSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val attack = minOf(1.0, i / (SAMPLE_RATE * 0.0005))
            val decay = exp(-t * 290.0)
            val transient = sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * (freq * 1.93) * t)
            val sample = transient * 0.74 * attack * decay * amp
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun generateDigitalBeep(accent: AccentLevel): ShortArray {
        val durationSamples = (SAMPLE_RATE * 0.026).toInt()
        val (freq, amp) = when (accent) {
            AccentLevel.ACCENT -> 1760.0 to 0.88
            AccentLevel.SUB_ACCENT -> 1320.0 to 0.68
            AccentLevel.NORMAL -> 880.0 to 0.48
            AccentLevel.MUTED -> return ShortArray(0)
        }
        return ShortArray(durationSamples) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val attack = minOf(1.0, i / (SAMPLE_RATE * 0.0015))
            val releaseStart = durationSamples - (SAMPLE_RATE * 0.005).toInt()
            val release = if (i > releaseStart) {
                ((durationSamples - i).toDouble() / (SAMPLE_RATE * 0.005)).coerceIn(0.0, 1.0)
            } else {
                1.0
            }
            val decay = exp(-t * 95.0)
            val sample = sin(2.0 * PI * freq * t) * attack * release * decay * amp
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
