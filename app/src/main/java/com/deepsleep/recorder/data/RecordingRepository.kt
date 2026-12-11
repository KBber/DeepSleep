package com.deepsleep.recorder.data

import android.content.Context
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max

data class UserSettings(
    val startThreshold: Float = 0.40f,
    val micGainDb: Float = 12f,
    val autoTranscribe: Boolean = true,
    val captureLoudSnoreEvents: Boolean = false
) {
    /**
     * Intuitive 0f..1f sensitivity level where 1.0 = most sensitive (startThreshold 0.15)
     * and 0.0 = least sensitive (startThreshold 0.75).
     */
    val sensitivityLevel: Float
        get() = ((0.75f - startThreshold) / 0.60f).coerceIn(0f, 1f)

    companion object {
        fun thresholdFromSensitivity(sensitivity01: Float): Float {
            return (0.75f - sensitivity01.coerceIn(0f, 1f) * 0.60f).coerceIn(0.15f, 0.75f)
        }
    }
}

/**
 * Thread-safe repository managing nightly session folders, atomic session.json persistence,
 * clip updates, and ZIP report export.
 */
class RecordingRepository private constructor(private val appContext: Context) {

    companion object {
        private const val TAG = "RecordingRepository"
        private const val SESSION_FILE = "session.json"
        private const val PREFS_NAME = "deepsleep_prefs"

        @Volatile
        private var INSTANCE: RecordingRepository? = null

        fun getInstance(context: Context): RecordingRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RecordingRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<UserSettings> = _settingsFlow.asStateFlow()

    private val _sessionsFlow = MutableStateFlow<List<SleepSession>>(emptyList())
    val sessionsFlow: StateFlow<List<SleepSession>> = _sessionsFlow.asStateFlow()

    init {
        repoScope.launch {
            reloadAllSessions()
        }
    }

    fun getRootStorageDir(): File {
        val extMusic = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        val root = if (extMusic != null) {
            File(extMusic, "DeepSleep")
        } else {
            File(appContext.filesDir, "DeepSleep")
        }
        if (!root.exists()) root.mkdirs()
        return root
    }

    fun getSessionDir(sessionId: String): File = File(getRootStorageDir(), sessionId)

    fun getClipFile(sessionId: String, fileName: String): File =
        File(getSessionDir(sessionId), fileName)

    private fun loadSettings(): UserSettings {
        return UserSettings(
            startThreshold = prefs.getFloat("start_threshold", 0.40f).coerceIn(0.15f, 0.75f),
            micGainDb = prefs.getFloat("mic_gain_db", 12f).coerceIn(0f, 24f),
            autoTranscribe = prefs.getBoolean("auto_transcribe", true),
            captureLoudSnoreEvents = prefs.getBoolean("capture_snore", false)
        )
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings): UserSettings {
        val updated = transform(_settingsFlow.value).let {
            it.copy(
                startThreshold = it.startThreshold.coerceIn(0.15f, 0.75f),
                micGainDb = it.micGainDb.coerceIn(0f, 24f)
            )
        }
        prefs.edit()
            .putFloat("start_threshold", updated.startThreshold)
            .putFloat("mic_gain_db", updated.micGainDb)
            .putBoolean("auto_transcribe", updated.autoTranscribe)
            .putBoolean("capture_snore", updated.captureLoudSnoreEvents)
            .apply()
        _settingsFlow.value = updated
        return updated
    }

    suspend fun reloadAllSessions() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            _sessionsFlow.value = readAllSessionsLocked()
        }
    }

    suspend fun createNewSession(
        startThreshold: Float,
        autoTranscribe: Boolean
    ): Pair<SleepSession, File> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val now = System.currentTimeMillis()
            val baseId = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date(now))
            var sessionId = baseId
            var idx = 1
            while (getSessionDir(sessionId).exists()) {
                sessionId = "${baseId}_$idx"
                idx++
            }
            val dir = getSessionDir(sessionId)
            dir.mkdirs()

            val session = SleepSession(
                sessionId = sessionId,
                startedAtEpochMs = now,
                endedAtEpochMs = null,
                startThreshold = startThreshold,
                autoTranscribe = autoTranscribe,
                quietnessScore = 100,
                avgAmbientDbfs = -58f,
                totalMonitoredMinutes = 0,
                clips = emptyList(),
                timeline = emptyList()
            )
            writeSessionAtomicLocked(dir, session)
            _sessionsFlow.value = listOf(session) + _sessionsFlow.value.filterNot { it.sessionId == sessionId }
            session to dir
        }
    }

    suspend fun appendClipAndCheckpoint(
        sessionId: String,
        clip: SleepClip,
        avgAmbientDbfs: Float,
        timeline: List<TimelineBucket>
    ): SleepSession? = withContext(Dispatchers.IO) {
        updateSessionInternal(sessionId) { existing ->
            val now = System.currentTimeMillis()
            val monitoredMin = max(1, ((now - existing.startedAtEpochMs) / 60_000L).toInt())
            val newClips = existing.clips + clip
            val score = SleepSession.computeQuietnessScore(monitoredMin, avgAmbientDbfs, newClips)
            existing.copy(
                avgAmbientDbfs = avgAmbientDbfs,
                totalMonitoredMinutes = monitoredMin,
                quietnessScore = score,
                clips = newClips,
                timeline = timeline
            )
        }
    }

    suspend fun checkpointProgress(
        sessionId: String,
        avgAmbientDbfs: Float,
        timeline: List<TimelineBucket>,
        endedAtEpochMs: Long? = null
    ): SleepSession? = withContext(Dispatchers.IO) {
        updateSessionInternal(sessionId) { existing ->
            val endRef = endedAtEpochMs ?: System.currentTimeMillis()
            val monitoredMin = max(1, ((endRef - existing.startedAtEpochMs) / 60_000L).toInt())
            val score = SleepSession.computeQuietnessScore(monitoredMin, avgAmbientDbfs, existing.clips)
            existing.copy(
                endedAtEpochMs = endedAtEpochMs ?: existing.endedAtEpochMs,
                avgAmbientDbfs = avgAmbientDbfs,
                totalMonitoredMinutes = monitoredMin,
                quietnessScore = score,
                timeline = timeline
            )
        }
    }

    suspend fun updateClipTranscript(
        sessionId: String,
        clipId: String,
        state: TranscriptState,
        transcript: String
    ) = withContext(Dispatchers.IO) {
        updateSessionInternal(sessionId) { session ->
            session.copy(
                clips = session.clips.map { clip ->
                    if (clip.id == clipId) {
                        clip.copy(transcriptState = state, transcript = transcript)
                    } else {
                        clip
                    }
                }
            )
        }
    }

    suspend fun toggleClipStarred(sessionId: String, clipId: String) = withContext(Dispatchers.IO) {
        updateSessionInternal(sessionId) { session ->
            session.copy(
                clips = session.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(starred = !clip.starred) else clip
                }
            )
        }
    }

    suspend fun deleteClip(sessionId: String, clipId: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val currentList = _sessionsFlow.value
            val session = currentList.find { it.sessionId == sessionId } ?: return@withLock
            val targetClip = session.clips.find { it.id == clipId } ?: return@withLock

            runCatching { getClipFile(sessionId, targetClip.fileName).delete() }

            val remainingClips = session.clips.filterNot { it.id == clipId }
            val newScore = SleepSession.computeQuietnessScore(
                session.totalMonitoredMinutes,
                session.avgAmbientDbfs,
                remainingClips
            )
            val updatedSession = session.copy(
                clips = remainingClips,
                quietnessScore = newScore
            )
            writeSessionAtomicLocked(getSessionDir(sessionId), updatedSession)
            _sessionsFlow.value = currentList.map {
                if (it.sessionId == sessionId) updatedSession else it
            }
        }
    }

    suspend fun deleteSession(sessionId: String) = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runCatching { getSessionDir(sessionId).deleteRecursively() }
            _sessionsFlow.value = _sessionsFlow.value.filterNot { it.sessionId == sessionId }
        }
    }

    /**
     * Packages an entire night's WAV clips, session.json, and a readable Chinese summary report into a ZIP archive.
     */
    suspend fun exportSessionZip(session: SleepSession): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            // Clean up old temporary export archives >24h
            val cutoff = System.currentTimeMillis() - 24 * 3600 * 1000L
            exportDir.listFiles()?.forEach { f ->
                if (f.lastModified() < cutoff) runCatching { f.delete() }
            }

            val zipFile = File(exportDir, "DeepSleep_${session.sessionId}.zip")
            val sessionDir = getSessionDir(session.sessionId)
            val copyBuf = ByteArray(16 * 1024)

            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                // 1. Readable text report
                val reportEntry = ZipEntry("睡眠声学报告_${session.sessionId}.txt")
                zos.putNextEntry(reportEntry)
                zos.write(buildReadableReport(session).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 2. session.json + WAV files
                sessionDir.listFiles()
                    ?.filter { it.isFile && !it.name.endsWith(".tmp") }
                    ?.sortedBy { it.name }
                    ?.forEach { file ->
                        zos.putNextEntry(ZipEntry(file.name))
                        file.inputStream().use { fis ->
                            while (true) {
                                val n = fis.read(copyBuf)
                                if (n <= 0) break
                                zos.write(copyBuf, 0, n)
                            }
                        }
                        zos.closeEntry()
                    }
            }
            zipFile
        }
    }

    private fun buildReadableReport(session: SleepSession): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val clipTimeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return buildString {
            appendLine("=== DeepSleep 夜间睡眠声学报告 ===")
            appendLine("会话编号: ${session.sessionId}")
            appendLine("开始时间: ${fmt.format(Date(session.startedAtEpochMs))}")
            session.endedAtEpochMs?.let {
                appendLine("结束时间: ${fmt.format(Date(it))}")
            }
            appendLine("监测时长: ${session.totalMonitoredMinutes} 分钟")
            appendLine("睡眠安静度评分: ${session.quietnessScore} / 100")
            appendLine("环境底噪均值: ${String.format(Locale.US, "%.1f dBFS", session.avgAmbientDbfs)}")
            appendLine("捕获声音片段: ${session.clips.size} 段 (疑似梦话/呢喃 ${session.dreamTalkCount} 段)")
            appendLine()
            appendLine("--- 声音片段明细 ---")
            session.clips.forEachIndexed { index, clip ->
                val durSec = String.format(Locale.US, "%.1fs", clip.durationMs / 1000f)
                val starMark = if (clip.starred) " [★收藏]" else ""
                appendLine("${index + 1}. [${clipTimeFmt.format(Date(clip.capturedAtEpochMs))}] ${clip.tag.label}$starMark ($durSec, VAD峰值 ${(clip.peakVadProb * 100).toInt()}%) -> ${clip.fileName}")
                if (clip.transcript.isNotBlank()) {
                    appendLine("   离线转写: 「${clip.transcript}」")
                }
            }
        }
    }

    private suspend fun updateSessionInternal(
        sessionId: String,
        updater: (SleepSession) -> SleepSession
    ): SleepSession? {
        return ioMutex.withLock {
            val currentList = _sessionsFlow.value
            val existing = currentList.find { it.sessionId == sessionId }
                ?: readSessionFileLocked(getSessionDir(sessionId))
                ?: return@withLock null

            val updated = updater(existing)
            writeSessionAtomicLocked(getSessionDir(sessionId), updated)

            val existsInMemory = currentList.any { it.sessionId == sessionId }
            _sessionsFlow.value = if (existsInMemory) {
                currentList.map { if (it.sessionId == sessionId) updated else it }
            } else {
                (listOf(updated) + currentList).sortedByDescending { it.startedAtEpochMs }
            }
            updated
        }
    }

    private fun readAllSessionsLocked(): List<SleepSession> {
        val root = getRootStorageDir()
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            readSessionFileLocked(dir)
        }.sortedByDescending { it.startedAtEpochMs }
    }

    private fun readSessionFileLocked(dir: File): SleepSession? {
        val file = File(dir, SESSION_FILE)
        if (!file.exists()) return null
        return try {
            val session = json.decodeFromString<SleepSession>(file.readText())
            // Keep only clips whose underlying WAV file still exists
            val validClips = session.clips.filter { File(dir, it.fileName).exists() }
            if (validClips.size != session.clips.size) {
                session.copy(clips = validClips)
            } else {
                session
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse ${file.absolutePath}", t)
            null
        }
    }

    private fun writeSessionAtomicLocked(dir: File, session: SleepSession) {
        if (!dir.exists()) dir.mkdirs()
        val tmpFile = File(dir, "$SESSION_FILE.tmp")
        val dstFile = File(dir, SESSION_FILE)
        tmpFile.writeText(json.encodeToString(session))
        if (!tmpFile.renameTo(dstFile)) {
            tmpFile.copyTo(dstFile, overwrite = true)
            tmpFile.delete()
        }
    }
}
