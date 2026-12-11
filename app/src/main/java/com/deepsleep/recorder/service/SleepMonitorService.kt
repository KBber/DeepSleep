package com.deepsleep.recorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.deepsleep.recorder.MainActivity
import com.deepsleep.recorder.R
import com.deepsleep.recorder.audio.AudioCaptureManager
import com.deepsleep.recorder.audio.AudioGainProcessor
import com.deepsleep.recorder.audio.OfflineAsrCoordinator
import com.deepsleep.recorder.audio.SegmenterConfig
import com.deepsleep.recorder.audio.SileroVadEngine
import com.deepsleep.recorder.audio.SpeechSegmenter
import com.deepsleep.recorder.data.RecordingRepository
import com.deepsleep.recorder.data.SleepClip
import com.deepsleep.recorder.data.TranscriptState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

data class LiveMonitorState(
    val isMonitoring: Boolean = false,
    val activeSessionId: String? = null,
    val startedAtEpochMs: Long = 0L,
    val currentVadProb: Float = 0f,
    val currentDbfs: Float = -75f,
    val segmenterState: SpeechSegmenter.State = SpeechSegmenter.State.IDLE,
    val currentClipDurationMs: Long = 0L,
    val capturedClipsCount: Int = 0,
    val dreamTalkClipsCount: Int = 0,
    val liveWaveHistory: List<Float> = List(42) { 0.04f },
    val lastError: String? = null
)

object MonitorStateStore {
    private val _state = MutableStateFlow(LiveMonitorState())
    val state: StateFlow<LiveMonitorState> = _state.asStateFlow()

    internal fun update(transform: (LiveMonitorState) -> LiveMonitorState) {
        _state.update(transform)
    }

    internal fun reset(error: String? = null) {
        _state.value = LiveMonitorState(lastError = error)
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }
}

/**
 * Android 14/15 compliant microphone foreground service with Partial WakeLock,
 * Silero VAD v5 inference, 2.5s pre-buffer slicing, and offline ASR coordination.
 */
class SleepMonitorService : Service() {

    companion object {
        private const val TAG = "SleepMonitorService"
        private const val CHANNEL_ID = "deepsleep_monitor_channel"
        private const val NOTIF_ID = 1001
        private const val WAKE_LOCK_TIMEOUT_MS = 12 * 60 * 60 * 1000L // 12h safety bound

        const val ACTION_START = "com.deepsleep.recorder.action.START"
        const val ACTION_STOP = "com.deepsleep.recorder.action.STOP"
        const val ACTION_REFRESH_CONFIG = "com.deepsleep.recorder.action.REFRESH_CONFIG"

        fun startMonitoring(context: Context) {
            val intent = Intent(context, SleepMonitorService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopMonitoring(context: Context) {
            val intent = Intent(context, SleepMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun notifyConfigChanged(context: Context) {
            if (!MonitorStateStore.state.value.isMonitoring) return
            val intent = Intent(context, SleepMonitorService::class.java).apply {
                action = ACTION_REFRESH_CONFIG
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repository: RecordingRepository
    private lateinit var asrCoordinator: OfflineAsrCoordinator

    private val audioCaptureManager = AudioCaptureManager()
    private val gainProcessor = AudioGainProcessor()
    private val boostedFrame = ShortArray(SileroVadEngine.FRAME_SAMPLES)
    @Volatile
    private var liveGainDb: Float = AudioGainProcessor.DEFAULT_GAIN_DB

    private var vadEngine: SileroVadEngine? = null
    private var speechSegmenter: SpeechSegmenter? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var checkpointJob: Job? = null

    private var activeSessionId: String? = null
    private var isStopping = false

    private val waveRing = ArrayDeque<Float>(42).apply {
        repeat(42) { addLast(0.04f) }
    }
    private var uiThrottleCounter = 0

    override fun onCreate() {
        super.onCreate()
        repository = RecordingRepository.getInstance(applicationContext)
        asrCoordinator = OfflineAsrCoordinator.getInstance(applicationContext)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartMonitoring()
            ACTION_STOP -> handleStopMonitoring()
            ACTION_REFRESH_CONFIG -> handleRefreshConfig()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleStartMonitoring() {
        if (MonitorStateStore.state.value.isMonitoring) {
            updateForegroundNotification(MonitorStateStore.state.value.capturedClipsCount)
            return
        }

        isStopping = false

        val initialNotification = buildNotification(clipCount = 0)
        try {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIF_ID, initialNotification, fgType)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to enter foreground microphone service", t)
            MonitorStateStore.reset(error = "无法启动前台麦克风服务：请授予录音与通知权限 (${t.message})")
            stopSelf()
            return
        }

        acquireWakeLock()

        serviceScope.launch {
            try {
                val settings = repository.settingsFlow.value
                liveGainDb = settings.micGainDb
                val vad = SileroVadEngine(applicationContext)
                vadEngine = vad

                val (session, sessionDir) = repository.createNewSession(
                    startThreshold = settings.startThreshold,
                    autoTranscribe = settings.autoTranscribe
                )
                activeSessionId = session.sessionId

                val segmenter = SpeechSegmenter(
                    sessionDir = sessionDir,
                    initialConfig = SegmenterConfig(
                        startThreshold = settings.startThreshold,
                        captureLoudSnoreEvents = settings.captureLoudSnoreEvents
                    ),
                    onClipCompleted = { clip, wavFile ->
                        onNewClipSaved(session.sessionId, clip, wavFile)
                    }
                )
                speechSegmenter = segmenter

                MonitorStateStore.update {
                    LiveMonitorState(
                        isMonitoring = true,
                        activeSessionId = session.sessionId,
                        startedAtEpochMs = session.startedAtEpochMs,
                        lastError = null
                    )
                }

                startPeriodicCheckpoint(session.sessionId)

                audioCaptureManager.start(
                    scope = serviceScope,
                    onError = { errMsg ->
                        Log.e(TAG, "Audio capture failure: $errMsg")
                        serviceScope.launch {
                            stopPipelineInternal(errorMessage = errMsg)
                        }
                    },
                    onFrame = { pcm512 ->
                        processAudioFrame(pcm512, vad, segmenter)
                    }
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to initialize VAD monitoring pipeline", t)
                stopPipelineInternal(errorMessage = "初始化端侧 VAD 失败: ${t.message}")
            }
        }
    }

    private fun processAudioFrame(
        pcm512: ShortArray,
        vad: SileroVadEngine,
        segmenter: SpeechSegmenter
    ) {
        gainProcessor.applyGain(pcm512, boostedFrame, liveGainDb, SileroVadEngine.FRAME_SAMPLES)
        val prob = vad.processFrame(boostedFrame)
        val telemetry = segmenter.processFrame(boostedFrame, prob)

        uiThrottleCounter++
        if (uiThrottleCounter >= 3 || (telemetry.state == SpeechSegmenter.State.RECORDING && uiThrottleCounter >= 2)) {
            uiThrottleCounter = 0
            val energyNorm = ((telemetry.dbfs + 68f) / 48f).coerceIn(0.04f, 1f)
            val barHeight = maxOf(energyNorm * 0.72f, prob * 0.95f).coerceIn(0.04f, 1f)
            if (waveRing.size >= 42) waveRing.removeFirst()
            waveRing.addLast(barHeight)
            val waveSnapshot = waveRing.toList()

            MonitorStateStore.update { prev ->
                prev.copy(
                    currentVadProb = prob,
                    currentDbfs = telemetry.dbfs,
                    segmenterState = telemetry.state,
                    currentClipDurationMs = telemetry.currentClipDurationMs,
                    liveWaveHistory = waveSnapshot
                )
            }
        }
    }

    private fun onNewClipSaved(sessionId: String, clip: SleepClip, wavFile: File) {
        val seg = speechSegmenter
        val ambientDb = seg?.avgAmbientDbfs ?: -58f
        val timeline = seg?.snapshotTimeline() ?: emptyList()

        val shouldTranscribe = repository.settingsFlow.value.autoTranscribe
        val clipToSave = if (shouldTranscribe) {
            clip.copy(transcriptState = TranscriptState.RUNNING)
        } else {
            clip
        }

        serviceScope.launch(Dispatchers.IO) {
            val updatedSession = repository.appendClipAndCheckpoint(
                sessionId = sessionId,
                clip = clipToSave,
                avgAmbientDbfs = ambientDb,
                timeline = timeline
            )
            val totalCount = updatedSession?.clips?.size ?: (MonitorStateStore.state.value.capturedClipsCount + 1)
            val dreamCount = updatedSession?.dreamTalkCount ?: MonitorStateStore.state.value.dreamTalkClipsCount

            MonitorStateStore.update {
                it.copy(
                    capturedClipsCount = totalCount,
                    dreamTalkClipsCount = dreamCount
                )
            }
            updateForegroundNotification(totalCount)

            if (shouldTranscribe) {
                asrCoordinator.enqueue(sessionId, clipToSave.id, wavFile)
            }
        }
    }

    private fun startPeriodicCheckpoint(sessionId: String) {
        checkpointJob?.cancel()
        checkpointJob = serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(5 * 60 * 1000L)
                val seg = speechSegmenter ?: break
                repository.checkpointProgress(
                    sessionId = sessionId,
                    avgAmbientDbfs = seg.avgAmbientDbfs,
                    timeline = seg.snapshotTimeline(),
                    endedAtEpochMs = null
                )
            }
        }
    }

    private fun handleRefreshConfig() {
        val settings = repository.settingsFlow.value
        liveGainDb = settings.micGainDb
        speechSegmenter?.let { seg ->
            seg.config = seg.config.copy(
                startThreshold = settings.startThreshold,
                captureLoudSnoreEvents = settings.captureLoudSnoreEvents
            )
        }
    }

    private fun handleStopMonitoring() {
        if (isStopping) return
        isStopping = true
        serviceScope.launch {
            stopPipelineInternal(errorMessage = null)
        }
    }

    private suspend fun stopPipelineInternal(errorMessage: String?) {
        checkpointJob?.cancel()
        checkpointJob = null

        audioCaptureManager.stopAndJoin()

        val seg = speechSegmenter
        speechSegmenter = null
        val finalTimeline = seg?.flushAndStop() ?: emptyList()
        val finalAmbient = seg?.avgAmbientDbfs ?: -58f

        vadEngine?.close()
        vadEngine = null

        val sId = activeSessionId
        activeSessionId = null
        if (sId != null) {
            repository.checkpointProgress(
                sessionId = sId,
                avgAmbientDbfs = finalAmbient,
                timeline = finalTimeline,
                endedAtEpochMs = System.currentTimeMillis()
            )
        }

        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        MonitorStateStore.reset(error = errorMessage)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "DeepSleep:BedsideMonitorWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(clipCount: Int): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SleepMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (clipCount == 0) {
            "端侧 VAD 静默守护中 · 仅在检测到人声呓语时切片保存"
        } else {
            "端侧 VAD 守护中 · 本晚已捕获 $clipCount 段睡眠声音"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_moon)
            .setContentTitle("DeepSleep 夜间睡眠监测运行中")
            .setContentText(contentText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "结束监测", stopPending)
            .build()
    }

    private fun updateForegroundNotification(clipCount: Int) {
        if (!MonitorStateStore.state.value.isMonitoring) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(clipCount))
    }

    override fun onDestroy() {
        runBlocking {
            if (audioCaptureManager.isCapturing) {
                audioCaptureManager.stopAndJoin()
            }
        }
        runCatching { speechSegmenter?.flushAndStop() }
        runCatching { vadEngine?.close() }
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }
}
