package com.deepsleep.recorder.audio

import kotlin.math.min

/**
 * Fixed-capacity circular PCM16 sample buffer used to retain pre-trigger audio (e.g. 2.5s @ 16kHz = 40,000 samples)
 * with zero per-frame heap allocations on the 32ms audio capture loop.
 */
class RingAudioBuffer(val capacitySamples: Int) {
    init {
        require(capacitySamples > 0) { "capacitySamples must be positive" }
    }

    private val buffer = ShortArray(capacitySamples)
    private var writePos = 0
    private var count = 0

    val size: Int
        get() = count

    fun write(samples: ShortArray, length: Int = samples.size) {
        if (length <= 0) return
        val safeLen = min(length, samples.size)

        // If incoming chunk exceeds entire ring capacity, only keep the tail capacitySamples.
        val srcOffset = if (safeLen > capacitySamples) safeLen - capacitySamples else 0
        val toCopy = safeLen - srcOffset

        val firstChunk = min(toCopy, capacitySamples - writePos)
        System.arraycopy(samples, srcOffset, buffer, writePos, firstChunk)

        val remaining = toCopy - firstChunk
        if (remaining > 0) {
            System.arraycopy(samples, srcOffset + firstChunk, buffer, 0, remaining)
        }

        writePos = (writePos + toCopy) % capacitySamples
        count = min(capacitySamples, count + toCopy)
    }

    /**
     * Exports buffered samples in chronological order (oldest -> newest).
     */
    fun snapshot(): ShortArray {
        if (count == 0) return ShortArray(0)
        val out = ShortArray(count)
        if (count < capacitySamples) {
            // Buffer has not wrapped yet; data starts at index 0.
            System.arraycopy(buffer, 0, out, 0, count)
        } else {
            // Buffer is full; oldest sample sits at writePos.
            val tailLen = capacitySamples - writePos
            System.arraycopy(buffer, writePos, out, 0, tailLen)
            if (writePos > 0) {
                System.arraycopy(buffer, 0, out, tailLen, writePos)
            }
        }
        return out
    }

    fun clear() {
        writePos = 0
        count = 0
    }
}
