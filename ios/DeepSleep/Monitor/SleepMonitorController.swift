import AVFoundation
import Combine
import Foundation
import UIKit

struct LiveMonitorState: Equatable {
    var isMonitoring = false
    var activeSessionId: String?
    var startedAtEpochMs: Int64 = 0
    var currentVadProb: Float = 0
    var currentDbfs: Float = -75
    var segmenterState: SpeechSegmenter.State = .idle
    var currentClipDurationMs: Int64 = 0
    var capturedClipsCount = 0
    var dreamTalkClipsCount = 0
    var liveWaveHistory: [Float] = Array(repeating: 0.04, count: 42)
    var lastError: String?
}

/// Overnight microphone orchestrator: background audio session, Silero VAD, pre-buffer slicing, and ASR.
final class SleepMonitorController: ObservableObject {
    static let shared = SleepMonitorController()

    @Published private(set) var state = LiveMonitorState()

    private let repository = RecordingRepository.shared
    private let asrCoordinator = OfflineAsrCoordinator.shared
    private let capture = AudioCaptureManager()
    private let gainProcessor = AudioGainProcessor()
    private var boostedFrame = [Int16](repeating: 0, count: SileroVadEngine.frameSamples)
    private var liveGainDb = AudioGainProcessor.defaultGainDb

    private var vadEngine: SileroVadEngine?
    private var speechSegmenter: SpeechSegmenter?
    private var checkpointTimer: Timer?
    private var activeSessionId: String?
    private var isStopping = false
    private var pipelineGeneration = 0
    private var waveRing = Array(repeating: Float(0.04), count: 42)
    private var uiThrottleCounter = 0
    private let pipelineQueue = DispatchQueue(label: "com.deepsleep.recorder.pipeline")

    func startMonitoring() {
        guard !state.isMonitoring else { return }
        isStopping = false

        AVAudioApplication.requestRecordPermission { [weak self] granted in
            DispatchQueue.main.async {
                guard let self else { return }
                guard granted else {
                    self.state.lastError = "需要授予麦克风权限才能进行夜间睡眠声音监测"
                    return
                }
                self.beginPipeline()
            }
        }
    }

    func stopMonitoring() {
        guard !isStopping else { return }
        isStopping = true
        pipelineQueue.async { [weak self] in
            self?.stopPipelineInternal(errorMessage: nil)
        }
    }

    func refreshConfig() {
        let settings = repository.settings
        liveGainDb = settings.micGainDb
        pipelineQueue.async { [weak self] in
            guard let self, var cfg = self.speechSegmenter?.config else { return }
            cfg.startThreshold = settings.startThreshold
            cfg.captureLoudSnoreEvents = settings.captureLoudSnoreEvents
            self.speechSegmenter?.config = cfg
        }
    }

    func clearError() {
        state.lastError = nil
    }

    private func beginPipeline() {
        UIApplication.shared.isIdleTimerDisabled = true
        let settings = repository.settings
        liveGainDb = settings.micGainDb

        Task {
            do {
                let vad = try SileroVadEngine()
                let (session, sessionDir) = await repository.createNewSession(
                    startThreshold: settings.startThreshold,
                    autoTranscribe: settings.autoTranscribe
                )

                pipelineQueue.async { [weak self] in
                    guard let self else { return }
                    self.pipelineGeneration += 1
                    let generation = self.pipelineGeneration
                    self.vadEngine = vad
                    self.activeSessionId = session.sessionId
                    let segmenter = SpeechSegmenter(
                        sessionDir: sessionDir,
                        initialConfig: SegmenterConfig(
                            startThreshold: settings.startThreshold,
                            captureLoudSnoreEvents: settings.captureLoudSnoreEvents
                        ),
                        onClipCompleted: { [weak self] clip, wav in
                            self?.onNewClipSaved(sessionId: session.sessionId, clip: clip, wavFile: wav)
                        }
                    )
                    self.speechSegmenter = segmenter

                    DispatchQueue.main.async {
                        self.state = LiveMonitorState(
                            isMonitoring: true,
                            activeSessionId: session.sessionId,
                            startedAtEpochMs: session.startedAtEpochMs
                        )
                        self.startPeriodicCheckpoint(sessionId: session.sessionId)
                    }

                    DispatchQueue.main.async {
                        self.pipelineQueue.async {
                            guard self.pipelineGeneration == generation, !self.isStopping else { return }
                            DispatchQueue.main.async {
                                guard !self.isStopping else { return }
                                self.capture.start(
                                    onError: { [weak self] message in
                                        self?.pipelineQueue.async {
                                            self?.stopPipelineInternal(errorMessage: message)
                                        }
                                    },
                                    onFrame: { [weak self] pcm in
                                        self?.pipelineQueue.async {
                                            guard self?.pipelineGeneration == generation else { return }
                                            self?.processAudioFrame(pcm, vad: vad, segmenter: segmenter)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } catch {
                await MainActor.run {
                    UIApplication.shared.isIdleTimerDisabled = false
                    self.state = LiveMonitorState(lastError: "初始化端侧 VAD 失败: \(error.localizedDescription)")
                }
            }
        }
    }

    private func processAudioFrame(_ pcm512: [Int16], vad: SileroVadEngine, segmenter: SpeechSegmenter) {
        pcm512.withUnsafeBufferPointer { src in
            boostedFrame.withUnsafeMutableBufferPointer { dst in
                gainProcessor.applyGain(
                    input: src.baseAddress!,
                    output: dst.baseAddress!,
                    gainDb: liveGainDb,
                    length: SileroVadEngine.frameSamples
                )
            }
        }
        let prob = vad.processFrame(boostedFrame)
        let telemetry = segmenter.processFrame(boostedFrame, vadProb: prob)

        uiThrottleCounter += 1
        let recording = telemetry.state == .recording
        if uiThrottleCounter >= 3 || (recording && uiThrottleCounter >= 2) {
            uiThrottleCounter = 0
            let energyNorm = min(1, max(0.04, (telemetry.dbfs + 68) / 48))
            let barHeight = min(1, max(0.04, max(energyNorm * 0.72, prob * 0.95)))
            waveRing.removeFirst()
            waveRing.append(barHeight)
            let snapshot = waveRing
            DispatchQueue.main.async {
                self.state.currentVadProb = prob
                self.state.currentDbfs = telemetry.dbfs
                self.state.segmenterState = telemetry.state
                self.state.currentClipDurationMs = telemetry.currentClipDurationMs
                self.state.liveWaveHistory = snapshot
            }
        }
    }

    private func onNewClipSaved(sessionId: String, clip: SleepClip, wavFile: URL) {
        let ambient = speechSegmenter?.avgAmbientDbfs ?? -58
        let timeline = speechSegmenter?.snapshotTimeline() ?? []
        let shouldTranscribe = repository.settings.autoTranscribe
        var clipToSave = clip
        if shouldTranscribe {
            clipToSave.transcriptState = .running
        }

        Task {
            let updated = await repository.appendClipAndCheckpoint(
                sessionId: sessionId,
                clip: clipToSave,
                avgAmbientDbfs: ambient,
                timeline: timeline
            )
            await MainActor.run {
                self.state.capturedClipsCount = updated?.clips.count ?? (self.state.capturedClipsCount + 1)
                self.state.dreamTalkClipsCount = updated?.dreamTalkCount ?? self.state.dreamTalkClipsCount
            }
            if shouldTranscribe {
                asrCoordinator.enqueue(sessionId: sessionId, clipId: clipToSave.id, wavFile: wavFile)
            }
        }
    }

    private func startPeriodicCheckpoint(sessionId: String) {
        checkpointTimer?.invalidate()
        checkpointTimer = Timer.scheduledTimer(withTimeInterval: 5 * 60, repeats: true) { [weak self] _ in
            guard let self else { return }
            self.pipelineQueue.async {
                guard let segmenter = self.speechSegmenter else { return }
                let ambient = segmenter.avgAmbientDbfs
                let timeline = segmenter.snapshotTimeline()
                Task {
                    await self.repository.checkpointProgress(
                        sessionId: sessionId,
                        avgAmbientDbfs: ambient,
                        timeline: timeline,
                        endedAtEpochMs: nil
                    )
                }
            }
        }
    }

    private func stopPipelineInternal(errorMessage: String?) {
        pipelineGeneration += 1
        DispatchQueue.main.async {
            self.checkpointTimer?.invalidate()
            self.checkpointTimer = nil
        }
        capture.stop()

        let timeline = speechSegmenter?.flushAndStop() ?? []
        let ambient = speechSegmenter?.avgAmbientDbfs ?? -58
        speechSegmenter = nil
        vadEngine = nil

        let sessionId = activeSessionId
        activeSessionId = nil
        if let sessionId {
            Task {
                await repository.checkpointProgress(
                    sessionId: sessionId,
                    avgAmbientDbfs: ambient,
                    timeline: timeline,
                    endedAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000)
                )
            }
        }

        DispatchQueue.main.async {
            UIApplication.shared.isIdleTimerDisabled = false
            self.state = LiveMonitorState(lastError: errorMessage)
            self.isStopping = false
        }
    }
}
