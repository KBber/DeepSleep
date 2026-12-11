package com.deepsleep.recorder.audio

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Zero-allocation soft-clipping digital preamp for far-field bedside audio capture.
 *
 * Boosts quiet bedside sleep-talk (typically -55 to -40 dBFS at 50~100cm distance) by up to +24 dB (16x)
 * before Silero VAD v5, WAV recording, and Vosk offline ASR, while applying a smooth tanh limiter
 * above 0.82 full-scale so sudden loud noises (coughing, door slams) never harsh-clip.
 */
class AudioGainProcessor {

    companion object {
        const val MIN_GAIN_DB = 0f
        const val MAX_GAIN_DB = 24f
        const val DEFAULT_GAIN_DB = 12f // ~4.0x voltage gain, ideal for 50-100cm nightstand distance
        private const val KNEE = 0.82f
        private const val HEADROOM = 1f - KNEE

        fun dbToLinear(gainDb: Float): Float {
            val clamped = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
            return 10.0.pow(clamped / 20.0).toFloat()
        }
    }

    /**
     * Applies digital gain with soft-knee tanh limiting into [output] (can be same array as [input] for in-place).
     */
    fun applyGain(input: ShortArray, output: ShortArray, gainDb: Float, length: Int = input.size) {
        val linear = dbToLinear(gainDb)
        if (linear <= 1.001f) {
            if (input !== output) {
                System.arraycopy(input, 0, output, 0, length)
            }
            return
        }

        for (i in 0 until length) {
            val norm = (input[i] / 32768.0f) * linear
            val absNorm = abs(norm)
            val limited = if (absNorm <= KNEE) {
                norm
            } else {
                val sign = if (norm >= 0f) 1f else -1f
                val excess = (absNorm - KNEE) / HEADROOM
                sign * (KNEE + HEADROOM * tanh(excess.toDouble()).toFloat())
            }
            val pcm = (limited * 32767f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[i] = pcm.toShort()
        }
    }
}
