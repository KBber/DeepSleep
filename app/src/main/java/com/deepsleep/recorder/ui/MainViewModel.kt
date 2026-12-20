package com.deepsleep.recorder.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.PowerManager
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deepsleep.recorder.audio.OfflineAsrCoordinator
import com.deepsleep.recorder.checkout.CheckoutController
import com.deepsleep.recorder.checkout.CheckoutPhase
import com.deepsleep.recorder.checkout.CheckoutUiState
import com.deepsleep.recorder.checkout.PrefsCheckoutStore
import com.deepsleep.recorder.data.RecordingRepository
import com.deepsleep.recorder.data.SleepClip
import com.deepsleep.recorder.data.SleepSession
import com.deepsleep.recorder.data.TranscriptState
import com.deepsleep.recorder.data.UserSettings
import com.deepsleep.recorder.service.LiveMonitorState
import com.deepsleep.recorder.service.MonitorStateStore
import com.deepsleep.recorder.service.SleepMonitorService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val playingClipId: String? = null,
    val playingSessionId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

enum class ClipFilter(val label: String) {
    ALL("全部片段"),
    DREAM_TALK_ONLY("疑似梦话"),
    WITH_TRANSCRIPT("含转写文字"),
    STARRED("★ 已收藏")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RecordingRepository.getInstance(application)
    private val asrCoordinator = OfflineAsrCoordinator.getInstance(application)

    val monitorState: StateFlow<LiveMonitorState> = MonitorStateStore.state
    val sessions: StateFlow<List<SleepSession>> = repository.sessionsFlow
    val settings: StateFlow<UserSettings> = repository.settingsFlow
    val pendingAsrCount: StateFlow<Int> = asrCoordinator.pendingCount

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _isOledClockMode = MutableStateFlow(false)
    val isOledClockMode: StateFlow<Boolean> = _isOledClockMode.asStateFlow()

    private val _isBatteryExempt = MutableStateFlow(checkBatteryOptimizationExempt())
    val isBatteryExempt: StateFlow<Boolean> = _isBatteryExempt.asStateFlow()

    private val _clipFilter = MutableStateFlow(ClipFilter.ALL)
    val clipFilter: StateFlow<ClipFilter> = _clipFilter.asStateFlow()

    private val _isExportingZip = MutableStateFlow(false)
    val isExportingZip: StateFlow<Boolean> = _isExportingZip.asStateFlow()

    private val checkoutController = CheckoutController(PrefsCheckoutStore(application))
    private val _checkoutState = MutableStateFlow(checkoutController.state)
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()
    private var checkoutConfirmJob: Job? = null

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private fun publishCheckout() {
        _checkoutState.value = checkoutController.state
    }

    fun openCheckoutSheet() {
        checkoutController.openSheet()
        publishCheckout()
    }

    fun dismissCheckoutSheet() {
        checkoutController.dismissSheet()
        publishCheckout()
    }

    fun confirmDemoGooglePay() {
        checkoutController.beginConfirm()
        publishCheckout()
        if (checkoutController.state.phase != CheckoutPhase.CONFIRMING) {
            return
        }
        checkoutConfirmJob?.cancel()
        checkoutConfirmJob = viewModelScope.launch {
            delay(1_200L)
            checkoutController.completePurchase("Google Pay (demo)")
            publishCheckout()
        }
    }

    fun showCheckoutReceipt() {
        checkoutController.showReceipt()
        publishCheckout()
    }

    fun dismissCheckoutReceipt() {
        checkoutController.dismissReceipt()
        publishCheckout()
    }

    fun resetCheckoutDemo() {
        checkoutConfirmJob?.cancel()
        checkoutController.resetDemo()
        publishCheckout()
    }

    fun refreshBatteryOptimizationState() {
        _isBatteryExempt.value = checkBatteryOptimizationExempt()
    }

    private fun checkBatteryOptimizationExempt(): Boolean {
        val app = getApplication<Application>()
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(app.packageName)
    }

    fun startMonitoring() {
        stopPlayback()
        SleepMonitorService.startMonitoring(getApplication())
    }

    fun stopMonitoring() {
        _isOledClockMode.value = false
        SleepMonitorService.stopMonitoring(getApplication())
    }

    fun dismissError() {
        MonitorStateStore.clearError()
    }

    fun setOledClockMode(enabled: Boolean) {
        _isOledClockMode.value = enabled
    }

    fun setClipFilter(filter: ClipFilter) {
        _clipFilter.value = filter
    }

    fun updateStartThreshold(value: Float) {
        repository.updateSettings { it.copy(startThreshold = value) }
        SleepMonitorService.notifyConfigChanged(getApplication())
    }

    fun updateSensitivityLevel(sensitivity01: Float) {
        val threshold = UserSettings.thresholdFromSensitivity(sensitivity01)
        repository.updateSettings { it.copy(startThreshold = threshold) }
        SleepMonitorService.notifyConfigChanged(getApplication())
    }

    fun updateMicGainDb(gainDb: Float) {
        repository.updateSettings { it.copy(micGainDb = gainDb) }
        SleepMonitorService.notifyConfigChanged(getApplication())
    }

    fun applyAcousticPreset(startThreshold: Float, micGainDb: Float) {
        repository.updateSettings {
            it.copy(startThreshold = startThreshold, micGainDb = micGainDb)
        }
        SleepMonitorService.notifyConfigChanged(getApplication())
    }

    fun updateAutoTranscribe(enabled: Boolean) {
        repository.updateSettings { it.copy(autoTranscribe = enabled) }
    }

    fun updateCaptureLoudSnore(enabled: Boolean) {
        repository.updateSettings { it.copy(captureLoudSnoreEvents = enabled) }
        SleepMonitorService.notifyConfigChanged(getApplication())
    }

    fun togglePlayClip(sessionId: String, clip: SleepClip) {
        val current = _playbackState.value
        if (current.playingClipId == clip.id) {
            val mp = mediaPlayer
            if (mp != null) {
                if (mp.isPlaying) {
                    mp.pause()
                    _playbackState.update { it.copy(isPlaying = false) }
                } else {
                    mp.start()
                    _playbackState.update { it.copy(isPlaying = true) }
                    startProgressPolling()
                }
                return
            }
        }

        stopPlayback()
        val wavFile = repository.getClipFile(sessionId, clip.fileName)
        if (!wavFile.exists()) {
            Toast.makeText(getApplication(), "音频文件不存在", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val mp = MediaPlayer().apply {
                setDataSource(wavFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            progress = 1f,
                            positionMs = it.durationMs
                        )
                    }
                    releasePlayerOnly()
                }
                start()
            }
            mediaPlayer = mp
            _playbackState.value = PlaybackUiState(
                playingClipId = clip.id,
                playingSessionId = sessionId,
                isPlaying = true,
                progress = 0f,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(clip.durationMs.toInt())
            )
            startProgressPolling()
        } catch (t: Throwable) {
            Toast.makeText(getApplication(), "播放失败: ${t.message}", Toast.LENGTH_SHORT).show()
            stopPlayback()
        }
    }

    fun seekToFraction(fraction: Float) {
        val mp = mediaPlayer ?: return
        val dur = mp.duration.takeIf { it > 0 } ?: return
        val targetMs = (dur * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            mp.seekTo(targetMs)
            _playbackState.update {
                it.copy(
                    progress = fraction.coerceIn(0f, 1f),
                    positionMs = targetMs
                )
            }
        }
    }

    fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        releasePlayerOnly()
        _playbackState.value = PlaybackUiState()
    }

    private fun releasePlayerOnly() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val mp = mediaPlayer ?: break
                if (mp.isPlaying) {
                    val dur = mp.duration.coerceAtLeast(1)
                    val pos = mp.currentPosition.coerceIn(0, dur)
                    _playbackState.update {
                        it.copy(
                            isPlaying = true,
                            positionMs = pos,
                            durationMs = dur,
                            progress = (pos.toFloat() / dur).coerceIn(0f, 1f)
                        )
                    }
                }
                delay(75L)
            }
        }
    }

    fun transcribeClip(sessionId: String, clip: SleepClip) {
        val file = repository.getClipFile(sessionId, clip.fileName)
        asrCoordinator.enqueue(sessionId, clip.id, file)
    }

    fun transcribeAllPendingInSession(session: SleepSession) {
        val targets = session.clips.filter {
            it.transcriptState == TranscriptState.PENDING || it.transcriptState == TranscriptState.FAILED
        }
        targets.forEach { clip ->
            val file = repository.getClipFile(session.sessionId, clip.fileName)
            asrCoordinator.enqueue(session.sessionId, clip.id, file)
        }
    }

    fun toggleStarClip(sessionId: String, clipId: String) {
        viewModelScope.launch {
            repository.toggleClipStarred(sessionId, clipId)
        }
    }

    fun deleteClip(sessionId: String, clipId: String) {
        if (_playbackState.value.playingClipId == clipId) {
            stopPlayback()
        }
        viewModelScope.launch {
            repository.deleteClip(sessionId, clipId)
        }
    }

    fun deleteSession(sessionId: String) {
        if (_playbackState.value.playingSessionId == sessionId) {
            stopPlayback()
        }
        viewModelScope.launch {
            repository.deleteSession(sessionId)
        }
    }

    fun shareClipWav(activityContext: Context, sessionId: String, clip: SleepClip) {
        val file = repository.getClipFile(sessionId, clip.fileName)
        if (!file.exists()) {
            Toast.makeText(activityContext, "音频文件不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            activityContext,
            "${activityContext.packageName}.fileprovider",
            file
        )
        val shareText = buildString {
            append("DeepSleep 睡眠声音片段 (${clip.tag.label})")
            if (clip.transcript.isNotBlank()) {
                append("\n离线转写：「${clip.transcript}」")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activityContext.startActivity(Intent.createChooser(intent, "分享睡眠录音片段"))
    }

    fun exportAndShareSessionZip(activityContext: Context, session: SleepSession) {
        if (_isExportingZip.value) return
        _isExportingZip.value = true
        viewModelScope.launch {
            val res = repository.exportSessionZip(session)
            _isExportingZip.value = false
            res.fold(
                onSuccess = { zipFile ->
                    val uri = FileProvider.getUriForFile(
                        activityContext,
                        "${activityContext.packageName}.fileprovider",
                        zipFile
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(
                            Intent.EXTRA_SUBJECT,
                            "DeepSleep 睡眠声学报告 (${session.sessionId})"
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activityContext.startActivity(
                        Intent.createChooser(intent, "导出整晚睡眠声学报告与录音")
                    )
                },
                onFailure = { err ->
                    Toast.makeText(
                        activityContext,
                        "打包失败: ${err.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    override fun onCleared() {
        checkoutConfirmJob?.cancel()
        stopPlayback()
        super.onCleared()
    }
}
