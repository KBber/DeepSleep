package com.deepsleep.recorder.audio

import com.deepsleep.recorder.data.AcousticTag
import com.deepsleep.recorder.data.SleepClip
import com.deepsleep.recorder.data.TimelineBucket
import com.deepsleep.recorder.data.TranscriptState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SegmenterConfig(
    val sampleRate: Int = 16_000,
    val frameSamples: Int = 512, // 32ms @ 16kHz
    val preBufferMs: Int = 2500, // 40,000 samples
    val startThreshold: Float = 0.40f,
    val hysteresisMargin: Float = 0.14f,
    val minSpeechFrames: Int = 5, // 5 * 32ms = 160ms debounce (catches short sleep mumbles)
    val trailingSilenceFrames: Int = 63, // 63 * 32ms = 2016ms trailing hold
    val maxClipFrames: Int = 1875, // 1875 * 32ms = 60,000ms hard split cap
    val minRmsGate: Float = 45f, // Low far-field PCM RMS floor after digital preamp
    val captureLoudSnoreEvents: Boolean = false // Optional loud rhythmic snore / noise capture
) {
    val endThreshold: Float
        get() = max(0.10f, startThreshold - hysteresisMargin)

    /**
     * Scales the RMS floor with sensitivity so high-sensitivity bedside mode never blocks soft whispers.
     */
    val effectiveMinRmsGate: Float
        get() = when {
            startThreshold <= 0.28f -> minOf(minRmsGate, 20f)
            startThreshold <= 0.42f -> minOf(minRmsGate, 45f)
            else -> minRmsGate
        }

    val preBufferSamples: Int
        get() = (sampleRate * preBufferMs) / 1000
}

data class FrameTelemetry(
    val vadProb: Float,
    val rms: Float,
    val dbfs: Float,
    val state: SpeechSegmenter.State,
    val currentClipDurationMs: Long
)

/**
 * Dual-threshold hysteresis speech segmenter with 2.5s pre-roll ring buffer and 5-minute timeline aggregation.
 */
class SpeechSegmenter(
    private val sessionDir: File,
    initialConfig: SegmenterConfig = SegmenterConfig(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onClipCompleted: (SleepClip, File) -> Unit
) {

    enum class State {
        IDLE,
        CANDIDATE,
        RECORDING
    }

    @Volatile
    var config: SegmenterConfig = initialConfig

    private val ringBuffer = RingAudioBuffer(initialConfig.preBufferSamples)

    var state: State = State.IDLE
        private set

    private var candidateSpeechFrames = 0
    private var trailingSilentFrames = 0
    private var recordedLiveFrames = 0

    private var activeWriter: WavFileWriter? = null
    private var activeTempFile: File? = null
    private var activeClipStartEpochMs: Long = 0L
    private var activePeakVad: Float = 0f
    private var activeVadSum: Double = 0.0
    private var activeVadCount: Int = 0
    private var activeTriggeredByLoudNoise: Boolean = false


    private var bucketStartMs: Long = 0L
    private var bucketDbfsSum: Double = 0.0
    private var bucketFrames: Long = 0L
    private var bucketPeakDbfs: Float = -90f
    private var bucketMaxVad: Float = 0f
    private var bucketSpeechFrames: Long = 0L
    private var bucketClips: Int = 0
    private val completedBuckets = ArrayList<TimelineBucket>()

    // Overall ambient floor estimation (frames while IDLE)
    private var ambientDbfsSum: Double = 0.0
    private var ambientFrames: Long = 0L

    val avgAmbientDbfs: Float
        get() = if (ambientFrames > 0) (ambientDbfsSum / ambientFrames).toFloat() else -58f

    fun processFrame(pcmFrame: ShortArray, vadProb: Float): FrameTelemetry {
        val nowMs = clockMs()
        val rms = computeRms(pcmFrame)
        val dbfs = rmsToDbfs(rms)
        val cfg = config

        updateTimelineBucket(nowMs, dbfs, vadProb, cfg)

        val isVoiceActive = vadProb >= cfg.startThreshold && rms >= cfg.effectiveMinRmsGate
        val isLoudSnoreActive = cfg.captureLoudSnoreEvents && rms >= LOUD_SNORE_RMS_GATE && vadProb >= 0.18f

        when (state) {
            State.IDLE -> {
                ringBuffer.write(pcmFrame)
                ambientDbfsSum += dbfs
                ambientFrames++

                if (isVoiceActive || isLoudSnoreActive) {
                    state = State.CANDIDATE
                    candidateSpeechFrames = 1
                    activePeakVad = vadProb
                    activeVadSum = vadProb.toDouble()
                    activeVadCount = 1
                    activeTriggeredByLoudNoise = !isVoiceActive && isLoudSnoreActive
                }
            }

            State.CANDIDATE -> {
                ringBuffer.write(pcmFrame)

                if (isVoiceActive || isLoudSnoreActive) {
                    candidateSpeechFrames++
                    if (vadProb > activePeakVad) activePeakVad = vadProb
                    activeVadSum += vadProb
                    activeVadCount++
                    if (isVoiceActive) activeTriggeredByLoudNoise = false

                    if (candidateSpeechFrames >= cfg.minSpeechFrames) {
                        // Promote to RECORDING: flush entire 2.5s pre-buffer (which already includes these candidate frames)
                        val preRoll = ringBuffer.snapshot()
                        val preRollMs = (preRoll.size * 1000L) / cfg.sampleRate
                        activeClipStartEpochMs = nowMs - preRollMs

                        val tmpFile = File(sessionDir, ".recording_${UUID.randomUUID()}.wav.tmp")
                        val writer = WavFileWriter(tmpFile, sampleRate = cfg.sampleRate)
                        writer.writeSamples(preRoll)

                        activeTempFile = tmpFile
                        activeWriter = writer
                        state = State.RECORDING
                        trailingSilentFrames = 0
                        recordedLiveFrames = candidateSpeechFrames
                    }
                } else {
                    // Transient click/rustle failed debounce -> return to IDLE
                    state = State.IDLE
                    candidateSpeechFrames = 0
                }
            }

            State.RECORDING -> {
                activeWriter?.writeSamples(pcmFrame)
                recordedLiveFrames++
                if (vadProb > activePeakVad) activePeakVad = vadProb
                activeVadSum += vadProb
                activeVadCount++

                val stillSpeaking = vadProb >= cfg.endThreshold ||
                    (cfg.captureLoudSnoreEvents && rms >= LOUD_SNORE_RMS_GATE * 0.75f)

                if (stillSpeaking) {
                    trailingSilentFrames = 0
                } else {
                    trailingSilentFrames++
                }

                if (trailingSilentFrames >= cfg.trailingSilenceFrames || recordedLiveFrames >= cfg.maxClipFrames) {
                    finalizeActiveClip()
                }
            }
        }

        val currentDurMs = if (state == State.RECORDING) {
            ((ringBuffer.size + recordedLiveFrames * cfg.frameSamples) * 1000L) / cfg.sampleRate
        } else {
            0L
        }

        return FrameTelemetry(
            vadProb = vadProb,
            rms = rms,
            dbfs = dbfs,
            state = state,
            currentClipDurationMs = currentDurMs
        )
    }

    /**
     * Flushes any in-progress recording and returns the complete list of 5-minute timeline buckets.
     */
    fun flushAndStop(): List<TimelineBucket> {
        if (state == State.RECORDING) {
            finalizeActiveClip()
        } else {
            state = State.IDLE
            candidateSpeechFrames = 0
        }
        ringBuffer.clear()
        flushCurrentBucketIfNonEmpty()
        return completedBuckets.toList()
    }

    fun snapshotTimeline(): List<TimelineBucket> {
        val list = ArrayList<TimelineBucket>(completedBuckets.size + 1)
        list.addAll(completedBuckets)
        if (bucketFrames > 0) {
            list.add(buildCurrentBucket())
        }
        return list
    }

    private fun finalizeActiveClip() {
        val writer = activeWriter
        val tmpFile = activeTempFile
        activeWriter = null
        activeTempFile = null
        state = State.IDLE
        candidateSpeechFrames = 0
        trailingSilentFrames = 0
        recordedLiveFrames = 0
        // Clear pre-buffer so consecutive events do not duplicate audio already saved in this clip
        ringBuffer.clear()

        if (writer == null || tmpFile == null) return

        val summary = writer.finish(targetBars = 48)
        if (summary.durationMs < 600L) {
            runCatching { tmpFile.delete() }
            return
        }

        val durationSec = max(1, (summary.durationMs / 1000.0).roundToInt())
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(activeClipStartEpochMs))
        var finalFile = File(sessionDir, String.format(Locale.US, "%s_%03ds.wav", stamp, durationSec))
        var suffix = 1
        while (finalFile.exists()) {
            finalFile = File(sessionDir, String.format(Locale.US, "%s_%03ds_%d.wav", stamp, durationSec, suffix++))
        }

        if (!tmpFile.renameTo(finalFile)) {
            tmpFile.copyTo(finalFile, overwrite = true)
            tmpFile.delete()
        }

        val avgVad = if (activeVadCount > 0) (activeVadSum / activeVadCount).toFloat() else activePeakVad
        val acousticTag = classifyAcousticEvent(
            peakVad = activePeakVad,
            avgVad = avgVad,
            avgRms = summary.avgRms,
            peakDbfs = summary.peakDbfs,
            triggeredByLoudNoise = activeTriggeredByLoudNoise
        )

        bucketClips++

        val clip = SleepClip(
            id = UUID.randomUUID().toString(),
            fileName = finalFile.name,
            capturedAtEpochMs = activeClipStartEpochMs,
            durationMs = summary.durationMs,
            peakVadProb = activePeakVad,
            avgVadProb = avgVad,
            peakDbfs = summary.peakDbfs,
            avgRms = summary.avgRms,
            tag = acousticTag,
            starred = false,
            transcript = "",
            transcriptState = TranscriptState.PENDING,
            waveformBars = summary.waveformBars
        )

        onClipCompleted(clip, finalFile)
    }

    private fun classifyAcousticEvent(
        peakVad: Float,
        avgVad: Float,
        avgRms: Float,
        peakDbfs: Float,
        triggeredByLoudNoise: Boolean
    ): AcousticTag {
        if (triggeredByLoudNoise && peakVad < config.startThreshold) {
            return if (avgRms > 900f) AcousticTag.SNORE_BREATH else AcousticTag.NIGHT_NOISE
        }
        if (peakVad >= 0.68f && peakDbfs >= -26f) {
            return AcousticTag.DREAM_TALK
        }
        if (peakVad >= config.startThreshold && peakDbfs < -26f) {
            return AcousticTag.WHISPER
        }
        return if (avgVad >= 0.30f) AcousticTag.DREAM_TALK else AcousticTag.SNORE_BREATH
    }

    private fun updateTimelineBucket(nowMs: Long, dbfs: Float, vadProb: Float, cfg: SegmenterConfig) {
        if (bucketStartMs == 0L) {
            bucketStartMs = nowMs
        } else if (nowMs - bucketStartMs >= BUCKET_WINDOW_MS) {
            flushCurrentBucketIfNonEmpty()
            bucketStartMs = nowMs
        }

        bucketDbfsSum += dbfs
        bucketFrames++
        if (dbfs > bucketPeakDbfs) bucketPeakDbfs = dbfs
        if (vadProb > bucketMaxVad) bucketMaxVad = vadProb
        if (vadProb >= cfg.startThreshold) bucketSpeechFrames++
    }

    private fun flushCurrentBucketIfNonEmpty() {
        if (bucketFrames <= 0L) return
        completedBuckets.add(buildCurrentBucket())
        bucketDbfsSum = 0.0
        bucketFrames = 0L
        bucketPeakDbfs = -90f
        bucketMaxVad = 0f
        bucketSpeechFrames = 0L
        bucketClips = 0
    }

    private fun buildCurrentBucket(): TimelineBucket {
        val avgDb = if (bucketFrames > 0) (bucketDbfsSum / bucketFrames).toFloat() else -65f
        val activeSec = (bucketSpeechFrames * config.frameSamples).toFloat() / config.sampleRate
        return TimelineBucket(
            bucketStartEpochMs = bucketStartMs,
            avgDbfs = avgDb.coerceIn(-90f, 0f),
            peakDbfs = bucketPeakDbfs.coerceIn(-90f, 0f),
            maxVadProb = bucketMaxVad.coerceIn(0f, 1f),
            activeSpeechSeconds = activeSec,
            clipCount = bucketClips
        )
    }

    companion object {
        private const val BUCKET_WINDOW_MS = 5 * 60 * 1000L
        private const val LOUD_SNORE_RMS_GATE = 1850f

        fun computeRms(samples: ShortArray, length: Int = samples.size): Float {
            if (length <= 0) return 0f
            var sumSq = 0.0
            for (i in 0 until length) {
                val s = samples[i].toDouble()
                sumSq += s * s
            }
            return sqrt(sumSq / length).toFloat()
        }

        fun rmsToDbfs(rms: Float): Float {
            if (rms <= 0.5f) return -90f
            return (20.0 * log10(rms.toDouble() / 32768.0)).toFloat().coerceIn(-90f, 0f)
        }
    }
}
