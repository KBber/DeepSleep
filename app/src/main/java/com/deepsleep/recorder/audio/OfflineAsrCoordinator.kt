package com.deepsleep.recorder.audio

import android.content.Context
import android.util.Log
import com.deepsleep.recorder.data.RecordingRepository
import com.deepsleep.recorder.data.TranscriptState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Process-wide singleton coordinator for offline Vosk speech transcription so live overnight
 * monitoring and morning manual/batch transcription share a single native model instance safely.
 */
class OfflineAsrCoordinator private constructor(appContext: Context) {

    companion object {
        private const val TAG = "OfflineAsrCoordinator"

        @Volatile
        private var INSTANCE: OfflineAsrCoordinator? = null

        fun getInstance(context: Context): OfflineAsrCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: OfflineAsrCoordinator(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private data class AsrTask(
        val sessionId: String,
        val clipId: String,
        val wavFile: File
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val repository = RecordingRepository.getInstance(appContext)
    private val engine = OfflineAsrEngine(appContext)
    private val queue = Channel<AsrTask>(Channel.UNLIMITED)

    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    init {
        scope.launch {
            while (isActive) {
                val task = withTimeoutOrNull(45_000L) { queue.receive() }
                if (task == null) {
                    engine.releaseIfIdle()
                    continue
                }
                try {
                    val res = engine.transcribeWav(task.wavFile)
                    res.fold(
                        onSuccess = { text ->
                            val state = if (text.isBlank()) TranscriptState.EMPTY else TranscriptState.DONE
                            repository.updateClipTranscript(task.sessionId, task.clipId, state, text)
                        },
                        onFailure = { err ->
                            Log.w(TAG, "Offline transcription failed for ${task.wavFile.name}", err)
                            repository.updateClipTranscript(task.sessionId, task.clipId, TranscriptState.FAILED, "")
                        }
                    )
                } finally {
                    _pendingCount.update { (it - 1).coerceAtLeast(0) }
                }
            }
        }
    }

    fun enqueue(sessionId: String, clipId: String, wavFile: File) {
        if (!wavFile.exists()) return
        scope.launch {
            repository.updateClipTranscript(sessionId, clipId, TranscriptState.RUNNING, "")
            _pendingCount.update { it + 1 }
            queue.send(AsrTask(sessionId, clipId, wavFile))
        }
    }
}
