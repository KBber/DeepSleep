import Combine
import Foundation

/// Process-wide offline transcription queue shared by overnight monitoring and morning review.
final class OfflineAsrCoordinator: ObservableObject {
    static let shared = OfflineAsrCoordinator()

    @Published private(set) var pendingCount = 0

    private struct TaskItem {
        let sessionId: String
        let clipId: String
        let wavFile: URL
    }

    private let engine = OfflineAsrEngine()
    private let repository = RecordingRepository.shared
    private let stateQueue = DispatchQueue(label: "com.deepsleep.recorder.asr")
    private var queue: [TaskItem] = []
    private var working = false

    func enqueue(sessionId: String, clipId: String, wavFile: URL) {
        guard FileManager.default.fileExists(atPath: wavFile.path) else { return }
        Task {
            await repository.updateClipTranscript(sessionId: sessionId, clipId: clipId, state: .running, transcript: "")
        }
        let shouldStart: Bool = stateQueue.sync {
            queue.append(TaskItem(sessionId: sessionId, clipId: clipId, wavFile: wavFile))
            if working { return false }
            working = true
            return true
        }
        DispatchQueue.main.async { self.pendingCount += 1 }
        if shouldStart {
            Task { await drain() }
        }
    }

    private func drain() async {
        while true {
            let next: TaskItem? = stateQueue.sync {
                if queue.isEmpty {
                    working = false
                    return nil
                }
                return queue.removeFirst()
            }
            guard let task = next else { return }

            let result = await engine.transcribeWav(task.wavFile)
            switch result {
            case .success(let text):
                let state: TranscriptState = text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? .empty : .done
                await repository.updateClipTranscript(sessionId: task.sessionId, clipId: task.clipId, state: state, transcript: text)
            case .failure:
                await repository.updateClipTranscript(sessionId: task.sessionId, clipId: task.clipId, state: .failed, transcript: "")
            }

            await MainActor.run {
                self.pendingCount = max(0, self.pendingCount - 1)
            }
        }
    }
}
