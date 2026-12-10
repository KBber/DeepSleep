package com.deepsleep.recorder.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class WavWriteSummary(
    val file: File,
    val totalSamples: Long,
    val durationMs: Long,
    val avgRms: Float,
    val peakRms: Float,
    val peakDbfs: Float,
    val waveformBars: List<Float>
)

/**
 * Streams 16-bit Little-Endian PCM mono audio into a standard 44-byte RIFF WAV file,
 * patching the RIFF/data length headers on finish() and computing a compact waveform envelope.
 */
class WavFileWriter(
    val outputFile: File,
    private val sampleRate: Int = 16_000,
    private val channels: Int = 1
) : AutoCloseable {

    private val raf: RandomAccessFile
    private val ioByteBuffer = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)

    private var totalSamplesWritten: Long = 0L
    private var rmsSum: Double = 0.0
    private var rmsChunks: Long = 0L
    private var peakRms: Float = 0f
    private var maxAbsSample: Int = 1

    // Collect chunk peak amplitudes so we can downsample to 48 normalized waveform bars on finish()
    private val rawEnvelopePeaks = FloatArray(4096)
    private var envelopeSize = 0
    private var envelopeStride = 1
    private var strideAccumulatorPeak = 0f
    private var strideCounter = 0

    private var finished = false

    init {
        outputFile.parentFile?.mkdirs()
        raf = RandomAccessFile(outputFile, "rw")
        raf.setLength(0L)
        writeWavHeader(dataBytes = 0L)
    }

    fun writeSamples(samples: ShortArray, length: Int = samples.size) {
        if (finished || length <= 0) return
        val count = min(length, samples.size)

        // Compute statistics and waveform envelope peaks over uniform 256-sample (16ms) sub-windows
        val windowSize = 256
        var winStart = 0
        while (winStart < count) {
            val winLen = min(windowSize, count - winStart)
            var sumSq = 0.0
            var winPeak = 0
            for (i in 0 until winLen) {
                val v = samples[winStart + i].toInt()
                val av = abs(v)
                if (av > winPeak) winPeak = av
                sumSq += (v * v).toDouble()
            }
            if (winPeak > maxAbsSample) maxAbsSample = winPeak
            val winRms = sqrt(sumSq / winLen).toFloat()
            rmsSum += winRms
            rmsChunks++
            if (winRms > peakRms) peakRms = winRms

            recordEnvelopePeak(min(1f, winPeak / 32768f))
            winStart += winLen
        }

        // Batched Little-Endian write
        var idx = 0
        while (idx < count) {
            if (ioByteBuffer.remaining() < 2) {
                flushByteBuffer()
            }
            val writableShorts = min(count - idx, ioByteBuffer.remaining() / 2)
            for (j in 0 until writableShorts) {
                ioByteBuffer.putShort(samples[idx + j])
            }
            idx += writableShorts
        }

        totalSamplesWritten += count
    }

    private fun recordEnvelopePeak(normPeak: Float) {
        strideAccumulatorPeak = max(strideAccumulatorPeak, normPeak)
        strideCounter++
        if (strideCounter >= envelopeStride) {
            if (envelopeSize >= rawEnvelopePeaks.size) {
                // Compact existing envelope by 2x so long 60s clips still stay O(1) memory
                val half = envelopeSize / 2
                for (i in 0 until half) {
                    rawEnvelopePeaks[i] = max(rawEnvelopePeaks[i * 2], rawEnvelopePeaks[i * 2 + 1])
                }
                envelopeSize = half
                envelopeStride *= 2
            }
            rawEnvelopePeaks[envelopeSize++] = strideAccumulatorPeak
            strideAccumulatorPeak = 0f
            strideCounter = 0
        }
    }

    private fun flushByteBuffer() {
        if (ioByteBuffer.position() > 0) {
            raf.write(ioByteBuffer.array(), 0, ioByteBuffer.position())
            ioByteBuffer.clear()
        }
    }

    fun finish(targetBars: Int = 48): WavWriteSummary {
        if (!finished) {
            if (strideCounter > 0 && envelopeSize < rawEnvelopePeaks.size) {
                rawEnvelopePeaks[envelopeSize++] = strideAccumulatorPeak
            }
            flushByteBuffer()
            val dataBytes = totalSamplesWritten * channels * 2L
            raf.seek(0L)
            writeWavHeader(dataBytes = dataBytes)
            raf.close()
            finished = true
        }

        val durationMs = (totalSamplesWritten * 1000L) / sampleRate
        val avgRms = if (rmsChunks > 0) (rmsSum / rmsChunks).toFloat() else 0f
        val peakDbfs = (20.0 * log10(max(1, maxAbsSample).toDouble() / 32768.0)).toFloat()

        return WavWriteSummary(
            file = outputFile,
            totalSamples = totalSamplesWritten,
            durationMs = durationMs,
            avgRms = avgRms,
            peakRms = peakRms,
            peakDbfs = peakDbfs,
            waveformBars = buildDownsampledBars(targetBars)
        )
    }

    fun abortAndDelete() {
        if (!finished) {
            runCatching { raf.close() }
            finished = true
        }
        runCatching { outputFile.delete() }
    }

    override fun close() {
        if (!finished) {
            finish()
        }
    }

    private fun buildDownsampledBars(targetBars: Int): List<Float> {
        if (envelopeSize == 0 || targetBars <= 0) return emptyList()
        if (envelopeSize <= targetBars) {
            return (0 until envelopeSize).map { i ->
                ((rawEnvelopePeaks[i] * 1000f).roundToInt() / 1000f).coerceIn(0.02f, 1f)
            }
        }
        val bars = ArrayList<Float>(targetBars)
        for (b in 0 until targetBars) {
            val start = (b * envelopeSize) / targetBars
            val end = max(start + 1, ((b + 1) * envelopeSize) / targetBars)
            var peak = 0f
            for (i in start until min(end, envelopeSize)) {
                if (rawEnvelopePeaks[i] > peak) peak = rawEnvelopePeaks[i]
            }
            bars.add(((peak * 1000f).roundToInt() / 1000f).coerceIn(0.02f, 1f))
        }
        return bars
    }

    private fun writeWavHeader(dataBytes: Long) {
        val byteRate = sampleRate * channels * 2
        val blockAlign = (channels * 2).toShort()
        val riffChunkSize = (36L + dataBytes).coerceAtMost(0xFFFF_FFFFL).toInt()
        val subchunk2Size = dataBytes.coerceAtMost(0xFFFF_FFFFL).toInt()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put('R'.code.toByte())
        header.put('I'.code.toByte())
        header.put('F'.code.toByte())
        header.put('F'.code.toByte())
        header.putInt(riffChunkSize)
        header.put('W'.code.toByte())
        header.put('A'.code.toByte())
        header.put('V'.code.toByte())
        header.put('E'.code.toByte())

        // fmt subchunk
        header.put('f'.code.toByte())
        header.put('m'.code.toByte())
        header.put('t'.code.toByte())
        header.put(' '.code.toByte())
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // AudioFormat = 1 (PCM)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(16) // BitsPerSample = 16

        // data subchunk
        header.put('d'.code.toByte())
        header.put('a'.code.toByte())
        header.put('t'.code.toByte())
        header.put('a'.code.toByte())
        header.putInt(subchunk2Size)

        raf.write(header.array(), 0, 44)
    }

    companion object {
        /**
         * Reads 16-bit PCM Little-Endian samples from a standard WAV file, properly locating the 'data' chunk.
         */
        fun readPcm16Mono(wavFile: File): ShortArray {
            if (!wavFile.exists() || wavFile.length() <= 44L) return ShortArray(0)
            val bytes = wavFile.readBytes()
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

            // Locate 'data' chunk safely in case extra metadata chunks exist
            var offset = 12
            var dataOffset = 44
            var dataByteLen = bytes.size - 44

            while (offset + 8 <= bytes.size) {
                val id0 = bytes[offset].toInt().toChar()
                val id1 = bytes[offset + 1].toInt().toChar()
                val id2 = bytes[offset + 2].toInt().toChar()
                val id3 = bytes[offset + 3].toInt().toChar()
                val chunkSize = buf.getInt(offset + 4).coerceAtLeast(0)
                if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a') {
                    dataOffset = offset + 8
                    dataByteLen = min(chunkSize, bytes.size - dataOffset)
                    break
                }
                offset += 8 + chunkSize + (chunkSize and 1)
            }

            if (dataOffset >= bytes.size || dataByteLen <= 1) return ShortArray(0)
            val sampleCount = dataByteLen / 2
            val pcm = ShortArray(sampleCount)
            buf.position(dataOffset)
            buf.asShortBuffer().get(pcm, 0, sampleCount)
            return pcm
        }
    }
}
