package com.deepsleep.recorder.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Low-latency 16kHz Mono PCM16 audio stream capture manager emitting exact 512-sample (32ms) frames
 * aligned with Silero VAD v5 requirements.
 *
 * Uses MediaRecorder.AudioSource.MIC first (far-field omnidirectional pickup) rather than
 * VOICE_RECOGNITION, which on many Android OEM ROMs applies near-field beamforming and aggressive
 * attenuation that suppresses bedside sleep-talk 50~100cm away.
 */
class AudioCaptureManager(
    private val sampleRate: Int = 16_000,
    private val frameSamples: Int = 512
) {

    companion object {
        private const val TAG = "AudioCaptureManager"
    }

    private var captureJob: Job? = null

    val isCapturing: Boolean
        get() = captureJob?.isActive == true

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        onError: (String) -> Unit,
        onFrame: (ShortArray) -> Unit
    ) {
        if (isCapturing) return

        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufBytes <= 0) {
            onError("设备不支持 16kHz 单声道 PCM16 录音 (code=$minBufBytes)")
            return
        }

        val bufferSizeInBytes = max(minBufBytes * 4, sampleRate * 2 / 2)

        val audioRecord = createBestAudioRecord(bufferSizeInBytes)
        if (audioRecord == null) {
            onError("无法初始化麦克风，请检查录音权限或是否有其他应用独占麦克风")
            return
        }

        captureJob = scope.launch(Dispatchers.IO) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val frameBuf = ShortArray(frameSamples)

            try {
                audioRecord.startRecording()
                if (audioRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    onError("麦克风启动失败，可能正被系统电话或其他录音应用占用")
                    return@launch
                }

                var filled = 0
                while (isActive) {
                    val read = audioRecord.read(
                        frameBuf,
                        filled,
                        frameSamples - filled,
                        AudioRecord.READ_BLOCKING
                    )
                    when {
                        read > 0 -> {
                            filled += read
                            if (filled == frameSamples) {
                                onFrame(frameBuf)
                                filled = 0
                            }
                        }
                        read == 0 -> Unit
                        else -> {
                            Log.e(TAG, "AudioRecord.read returned error code: $read")
                            if (read == AudioRecord.ERROR_DEAD_OBJECT || read == AudioRecord.ERROR_INVALID_OPERATION) {
                                onError("音频硬件流中断 (code=$read)")
                                break
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Unexpected error during audio capture", t)
                onError("录音异常: ${t.message ?: t.javaClass.simpleName}")
            } finally {
                runCatching {
                    if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        audioRecord.stop()
                    }
                }
                runCatching { audioRecord.release() }
            }
        }
    }

    suspend fun stopAndJoin() {
        val job = captureJob
        captureJob = null
        job?.cancel()
        job?.join()
    }

    @SuppressLint("MissingPermission")
    private fun createBestAudioRecord(bufferSizeInBytes: Int): AudioRecord? {
        // Prefer MIC for far-field bedside room sensitivity; fallback to CAMCORDER (also far-field) then VOICE_RECOGNITION.
        val sources = intArrayOf(
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.CAMCORDER,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.DEFAULT
        )
        for (source in sources) {
            try {
                val record = AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeInBytes
                )
                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    Log.i(TAG, "Initialized AudioRecord with far-field source=$source, bufferBytes=$bufferSizeInBytes")
                    return record
                }
                record.release()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to init AudioRecord source=$source", t)
            }
        }
        return null
    }
}
