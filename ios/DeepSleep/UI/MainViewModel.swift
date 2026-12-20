import AVFoundation
import Combine
import Foundation
import UIKit

struct PlaybackUiState: Equatable {
    var playingClipId: String?
    var playingSessionId: String?
    var isPlaying = false
    var progress: Float = 0
    var positionMs: Int = 0
    var durationMs: Int = 0
}

@MainActor
final class MainViewModel: ObservableObject {
    @Published var monitorState = LiveMonitorState()
    @Published var sessions: [SleepSession] = []
    @Published var settings = UserSettings()
    @Published var pendingAsrCount = 0
    @Published var playbackState = PlaybackUiState()
    @Published var isOledClockMode = false
    @Published var clipFilter: ClipFilter = .all
    @Published var isExportingZip = false
    @Published var shareItems: [Any] = []
    @Published var showShareSheet = false
    @Published var toastMessage: String?

    private let repository = RecordingRepository.shared
    private let monitor = SleepMonitorController.shared
    private let asr = OfflineAsrCoordinator.shared
    private var cancellables = Set<AnyCancellable>()
    private var player: AVAudioPlayer?
    private var progressTimer: Timer?
    private var previousBrightness: CGFloat?

    init() {
        monitor.$state.receive(on: DispatchQueue.main).assign(to: &$monitorState)
        repository.$sessions.receive(on: DispatchQueue.main).assign(to: &$sessions)
        repository.$settings.receive(on: DispatchQueue.main).assign(to: &$settings)
        asr.$pendingCount.receive(on: DispatchQueue.main).assign(to: &$pendingAsrCount)
    }

    func startMonitoring() {
        stopPlayback()
        monitor.startMonitoring()
    }

    func stopMonitoring() {
        isOledClockMode = false
        restoreBrightness()
        monitor.stopMonitoring()
    }

    func dismissError() {
        monitor.clearError()
    }

    func setOledClockMode(_ enabled: Bool) {
        isOledClockMode = enabled
        if enabled {
            previousBrightness = UIScreen.main.brightness
            UIScreen.main.brightness = 0.02
            UIApplication.shared.isIdleTimerDisabled = true
        } else {
            restoreBrightness()
            if !monitorState.isMonitoring {
                UIApplication.shared.isIdleTimerDisabled = false
            }
        }
    }

    func updateSensitivityLevel(_ sensitivity01: Float) {
        _ = repository.updateSettings { $0.with { $0.startThreshold = UserSettings.thresholdFromSensitivity(sensitivity01) } }
        monitor.refreshConfig()
    }

    func updateMicGainDb(_ gainDb: Float) {
        _ = repository.updateSettings { $0.with { $0.micGainDb = gainDb } }
        monitor.refreshConfig()
    }

    func applyAcousticPreset(startThreshold: Float, micGainDb: Float) {
        _ = repository.updateSettings {
            $0.with {
                $0.startThreshold = startThreshold
                $0.micGainDb = micGainDb
            }
        }
        monitor.refreshConfig()
    }

    func updateAutoTranscribe(_ enabled: Bool) {
        _ = repository.updateSettings { $0.with { $0.autoTranscribe = enabled } }
    }

    func updateCaptureLoudSnore(_ enabled: Bool) {
        _ = repository.updateSettings { $0.with { $0.captureLoudSnoreEvents = enabled } }
        monitor.refreshConfig()
    }

    func togglePlayClip(sessionId: String, clip: SleepClip) {
        if playbackState.playingClipId == clip.id, let player {
            if player.isPlaying {
                player.pause()
                playbackState.isPlaying = false
            } else {
                player.play()
                playbackState.isPlaying = true
                startProgressPolling()
            }
            return
        }

        stopPlayback()
        let wav = repository.clipFile(sessionId: sessionId, fileName: clip.fileName)
        guard FileManager.default.fileExists(atPath: wav.path) else {
            toastMessage = "音频文件不存在"
            return
        }

        do {
            try AVAudioSession.sharedInstance().setCategory(.playback, mode: .default)
            try AVAudioSession.sharedInstance().setActive(true)
            let player = try AVAudioPlayer(contentsOf: wav)
            player.prepareToPlay()
            player.play()
            self.player = player
            playbackState = PlaybackUiState(
                playingClipId: clip.id,
                playingSessionId: sessionId,
                isPlaying: true,
                durationMs: Int((player.duration * 1000).rounded())
            )
            startProgressPolling()
        } catch {
            toastMessage = "播放失败: \(error.localizedDescription)"
            stopPlayback()
        }
    }

    func seekToFraction(_ fraction: Float) {
        guard let player else { return }
        let clamped = min(1, max(0, fraction))
        player.currentTime = player.duration * Double(clamped)
        playbackState.progress = clamped
        playbackState.positionMs = Int((player.currentTime * 1000).rounded())
    }

    func stopPlayback() {
        progressTimer?.invalidate()
        progressTimer = nil
        player?.stop()
        player = nil
        playbackState = PlaybackUiState()
    }

    func transcribeClip(sessionId: String, clip: SleepClip) {
        asr.enqueue(sessionId: sessionId, clipId: clip.id, wavFile: repository.clipFile(sessionId: sessionId, fileName: clip.fileName))
    }

    func transcribeAllPending(in session: SleepSession) {
        session.clips
            .filter { $0.transcriptState == .pending || $0.transcriptState == .failed }
            .forEach { transcribeClip(sessionId: session.sessionId, clip: $0) }
    }

    func toggleStarClip(sessionId: String, clipId: String) {
        Task { await repository.toggleClipStarred(sessionId: sessionId, clipId: clipId) }
    }

    func deleteClip(sessionId: String, clipId: String) {
        if playbackState.playingClipId == clipId { stopPlayback() }
        Task { await repository.deleteClip(sessionId: sessionId, clipId: clipId) }
    }

    func deleteSession(sessionId: String) {
        if playbackState.playingSessionId == sessionId { stopPlayback() }
        Task { await repository.deleteSession(sessionId: sessionId) }
    }

    func shareClip(sessionId: String, clip: SleepClip) {
        let file = repository.clipFile(sessionId: sessionId, fileName: clip.fileName)
        guard FileManager.default.fileExists(atPath: file.path) else {
            toastMessage = "音频文件不存在"
            return
        }
        shareItems = [file]
        showShareSheet = true
    }

    func exportSessionZip(_ session: SleepSession) {
        guard !isExportingZip else { return }
        isExportingZip = true
        Task {
            let result = await repository.exportSessionZip(session)
            isExportingZip = false
            switch result {
            case .success(let url):
                shareItems = [url]
                showShareSheet = true
            case .failure(let error):
                toastMessage = "打包失败: \(error.localizedDescription)"
            }
        }
    }

    private func startProgressPolling() {
        progressTimer?.invalidate()
        progressTimer = Timer.scheduledTimer(withTimeInterval: 0.075, repeats: true) { [weak self] _ in
            Task { @MainActor in
                guard let self, let player = self.player else { return }
                if player.isPlaying {
                    let duration = max(player.duration, 0.001)
                    self.playbackState.isPlaying = true
                    self.playbackState.positionMs = Int((player.currentTime * 1000).rounded())
                    self.playbackState.durationMs = Int((duration * 1000).rounded())
                    self.playbackState.progress = Float(player.currentTime / duration)
                } else if player.currentTime >= player.duration - 0.05 {
                    self.playbackState.isPlaying = false
                    self.playbackState.progress = 1
                    self.progressTimer?.invalidate()
                }
            }
        }
    }

    private func restoreBrightness() {
        if let previousBrightness {
            UIScreen.main.brightness = previousBrightness
            self.previousBrightness = nil
        }
    }
}

private extension UserSettings {
    func with(_ transform: (inout UserSettings) -> Void) -> UserSettings {
        var copy = self
        transform(&copy)
        return copy
    }
}
