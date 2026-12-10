package com.deepsleep.recorder.audio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream
import kotlin.math.min

/**
 * 100% On-device Offline Speech-to-Text engine powered by Vosk (bundled vosk-model-small-cn-0.22).
 *
 * Extracts the bundled ZIP model once to internal storage on first transcription, loads the native
 * Kaldi/Vosk recognizer lazily under a Mutex, and can release native memory when idle.
 */
class OfflineAsrEngine(private val appContext: Context) : AutoCloseable {

    companion object {
        private const val TAG = "OfflineAsrEngine"
        private const val ASSET_MODEL_ZIP = "models/vosk-model-small-cn.zip"
        private const val MODEL_FOLDER_NAME = "vosk-model-small-cn"
        private const val READY_MARKER = ".ready_v1"

        private val CJK_SPACE_REGEX = Regex("(?<=[\\p{IsHan}])\\s+(?=[\\p{IsHan}])")

        fun cleanTranscriptText(rawText: String): String {
            val trimmed = rawText.trim().replace(Regex("\\s+"), " ")
            if (trimmed.isEmpty()) return ""
            return CJK_SPACE_REGEX.replace(trimmed, "")
        }
    }

    @Serializable
    private data class VoskResultPayload(val text: String = "")

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var cachedModel: Model? = null

    /**
     * Transcribes a recorded 16kHz Mono PCM16 WAV clip completely offline.
     * Returns empty string if no intelligible speech tokens were decoded.
     */
    suspend fun transcribeWav(wavFile: File): Result<String> = withContext(Dispatchers.Default) {
        mutex.withLock {
            runCatching {
                val pcm = WavFileWriter.readPcm16Mono(wavFile)
                if (pcm.isEmpty()) return@runCatching ""

                val model = ensureModelLoadedLocked()
                val segments = ArrayList<String>()

                Recognizer(model, 16_000f).use { recognizer ->
                    val chunk = ShortArray(4000)
                    var offset = 0
                    while (offset < pcm.size) {
                        val len = min(chunk.size, pcm.size - offset)
                        System.arraycopy(pcm, offset, chunk, 0, len)
                        if (recognizer.acceptWaveForm(chunk, len)) {
                            val partial = parseVoskJson(recognizer.result)
                            if (partial.isNotEmpty()) segments.add(partial)
                        }
                        offset += len
                    }
                    val tail = parseVoskJson(recognizer.finalResult)
                    if (tail.isNotEmpty()) segments.add(tail)
                }

                cleanTranscriptText(segments.joinToString(" "))
            }
        }
    }

    private fun ensureModelLoadedLocked(): Model {
        cachedModel?.let { return it }

        runCatching { LibVosk.setLogLevel(LogLevel.WARNINGS) }

        val targetDir = File(appContext.filesDir, "models/$MODEL_FOLDER_NAME")
        val marker = File(targetDir, READY_MARKER)
        if (!marker.exists()) {
            extractBundledModelZip(targetDir, marker)
        }

        Log.i(TAG, "Loading offline Vosk ASR model from ${targetDir.absolutePath}")
        val loaded = Model(targetDir.absolutePath)
        cachedModel = loaded
        return loaded
    }

    private fun extractBundledModelZip(targetDir: File, markerFile: File) {
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        targetDir.mkdirs()

        val canonicalRoot = targetDir.canonicalPath + File.separator
        appContext.assets.open(ASSET_MODEL_ZIP).use { rawStream ->
            ZipInputStream(BufferedInputStream(rawStream)).use { zis ->
                val copyBuf = ByteArray(16 * 1024)
                var entry = zis.nextEntry
                while (entry != null) {
                    // Strip top-level folder prefix inside zip (e.g. "vosk-model-small-cn-0.22/am/final.mdl" -> "am/final.mdl")
                    val normalizedName = entry.name
                        .trimStart('/', '\\')
                        .substringAfter('/', missingDelimiterValue = "")

                    if (normalizedName.isNotEmpty()) {
                        val outFile = File(targetDir, normalizedName)
                        val canonicalOut = outFile.canonicalPath
                        require(canonicalOut.startsWith(canonicalRoot)) {
                            "Zip traversal rejected: ${entry.name}"
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val n = zis.read(copyBuf)
                                    if (n <= 0) break
                                    fos.write(copyBuf, 0, n)
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        markerFile.writeText("ok")
        Log.i(TAG, "Extracted bundled Vosk offline model into ${targetDir.absolutePath}")
    }

    private fun parseVoskJson(rawJson: String): String {
        if (rawJson.isBlank()) return ""
        return runCatching {
            json.decodeFromString<VoskResultPayload>(rawJson).text.trim()
        }.getOrDefault("")
    }

    suspend fun releaseIfIdle() {
        mutex.withLock {
            cachedModel?.let {
                runCatching { it.close() }
            }
            cachedModel = null
        }
    }

    override fun close() {
        cachedModel?.let {
            runCatching { it.close() }
        }
        cachedModel = null
    }
}
