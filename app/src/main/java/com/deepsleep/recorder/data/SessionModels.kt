package com.deepsleep.recorder.data

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class AcousticTag(val label: String) {
    DREAM_TALK("疑似梦话"),
    WHISPER("轻声呢喃"),
    SNORE_BREATH("鼾声/重呼吸"),
    NIGHT_NOISE("夜间响动")
}

@Serializable
enum class TranscriptState(val label: String) {
    PENDING("待转写"),
    RUNNING("离线转写中…"),
    DONE("已转写"),
    EMPTY("未检出清晰词句"),
    FAILED("转写失败")
}

@Serializable
data class SleepClip(
    val id: String,
    val fileName: String,
    val capturedAtEpochMs: Long,
    val durationMs: Long,
    val peakVadProb: Float,
    val avgVadProb: Float = 0f,
    val peakDbfs: Float = -40f,
    val avgRms: Float = 0f,
    val tag: AcousticTag = AcousticTag.DREAM_TALK,
    val starred: Boolean = false,
    val transcript: String = "",
    val transcriptState: TranscriptState = TranscriptState.PENDING,
    val waveformBars: List<Float> = emptyList()
)

@Serializable
data class TimelineBucket(
    val bucketStartEpochMs: Long,
    val avgDbfs: Float,
    val peakDbfs: Float,
    val maxVadProb: Float,
    val activeSpeechSeconds: Float = 0f,
    val clipCount: Int = 0
)

@Serializable
data class SleepSession(
    val sessionId: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val startThreshold: Float = 0.55f,
    val autoTranscribe: Boolean = true,
    val quietnessScore: Int = 96,
    val avgAmbientDbfs: Float = -58f,
    val totalMonitoredMinutes: Int = 0,
    val clips: List<SleepClip> = emptyList(),
    val timeline: List<TimelineBucket> = emptyList()
) {
    val dreamTalkCount: Int
        get() = clips.count { it.tag == AcousticTag.DREAM_TALK || it.tag == AcousticTag.WHISPER }

    val totalClipDurationSeconds: Int
        get() = (clips.sumOf { it.durationMs } / 1000L).toInt()

    companion object {
        /**
         * Computes a 0..100 acoustic quietness score from ambient dBFS floor, event frequency, and active vocal duration.
         */
        fun computeQuietnessScore(
            monitoredMinutes: Int,
            avgAmbientDbfs: Float,
            clips: List<SleepClip>
        ): Int {
            val effectiveHours = (monitoredMinutes.coerceAtLeast(15) / 60f)
            val clipsPerHour = clips.size / effectiveHours
            val activeSecPerHour = (clips.sumOf { it.durationMs } / 1000f) / effectiveHours

            // Penalty for elevated room background noise above -50 dBFS
            val ambientPenalty = ((avgAmbientDbfs + 50f).coerceAtLeast(0f) * 1.1f).coerceAtMost(30f)
            // Penalty for frequent vocal/noise events
            val eventPenalty = (clipsPerHour * 2.8f + activeSecPerHour * 0.22f).coerceAtMost(48f)

            return (100f - ambientPenalty - eventPenalty).roundToInt().coerceIn(35, 100)
        }
    }
}
