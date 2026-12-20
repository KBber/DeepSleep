import Combine
import Foundation

/// Thread-safe nightly session store with atomic session.json writes and ZIP report export.
final class RecordingRepository: ObservableObject {
    static let shared = RecordingRepository()

    @Published private(set) var sessions: [SleepSession] = []
    @Published private(set) var settings: UserSettings

    private let ioQueue = DispatchQueue(label: "com.deepsleep.recorder.repository")
    private let defaults = UserDefaults.standard
    private let launchEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
    private let encoder: JSONEncoder = {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return encoder
    }()
    private let decoder = JSONDecoder()

    private init() {
        settings = Self.loadSettings(from: UserDefaults.standard)
        ioQueue.async { [weak self] in
            self?.reloadAllSessionsLocked()
        }
    }

    func rootStorageDir() -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let root = docs.appendingPathComponent("DeepSleep", isDirectory: true)
        try? FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        return root
    }

    func sessionDir(_ sessionId: String) -> URL {
        rootStorageDir().appendingPathComponent(sessionId, isDirectory: true)
    }

    func clipFile(sessionId: String, fileName: String) -> URL {
        sessionDir(sessionId).appendingPathComponent(fileName)
    }

    func updateSettings(_ transform: (UserSettings) -> UserSettings) -> UserSettings {
        var updated = transform(settings)
        updated.startThreshold = min(0.75, max(0.15, updated.startThreshold))
        updated.micGainDb = min(24, max(0, updated.micGainDb))
        defaults.set(updated.startThreshold, forKey: "start_threshold")
        defaults.set(updated.micGainDb, forKey: "mic_gain_db")
        defaults.set(updated.autoTranscribe, forKey: "auto_transcribe")
        defaults.set(updated.captureLoudSnoreEvents, forKey: "capture_snore")
        DispatchQueue.main.async { self.settings = updated }
        settings = updated
        return updated
    }

    func reloadAllSessions() async {
        await withCheckedContinuation { continuation in
            ioQueue.async {
                self.reloadAllSessionsLocked()
                continuation.resume()
            }
        }
    }

    func createNewSession(startThreshold: Float, autoTranscribe: Bool) async -> (SleepSession, URL) {
        await withCheckedContinuation { continuation in
            ioQueue.async {
                let now = Int64(Date().timeIntervalSince1970 * 1000)
                let formatter = DateFormatter()
                formatter.locale = Locale(identifier: "en_US_POSIX")
                formatter.dateFormat = "yyyy-MM-dd_HH-mm-ss"
                let baseId = formatter.string(from: Date(timeIntervalSince1970: Double(now) / 1000))
                var sessionId = baseId
                var idx = 1
                while FileManager.default.fileExists(atPath: self.sessionDir(sessionId).path) {
                    sessionId = "\(baseId)_\(idx)"
                    idx += 1
                }
                let dir = self.sessionDir(sessionId)
                try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
                let session = SleepSession(
                    sessionId: sessionId,
                    startedAtEpochMs: now,
                    startThreshold: startThreshold,
                    autoTranscribe: autoTranscribe,
                    quietnessScore: 100
                )
                self.writeSessionAtomicLocked(dir: dir, session: session)
                DispatchQueue.main.async {
                    self.sessions = [session] + self.sessions.filter { $0.sessionId != sessionId }
                }
                continuation.resume(returning: (session, dir))
            }
        }
    }

    func appendClipAndCheckpoint(
        sessionId: String,
        clip: SleepClip,
        avgAmbientDbfs: Float,
        timeline: [TimelineBucket]
    ) async -> SleepSession? {
        await updateSession(sessionId) { existing in
            let now = Int64(Date().timeIntervalSince1970 * 1000)
            let monitoredMin = max(1, Int((now - existing.startedAtEpochMs) / 60_000))
            var updated = existing
            updated.avgAmbientDbfs = avgAmbientDbfs
            updated.totalMonitoredMinutes = monitoredMin
            updated.clips.append(clip)
            updated.timeline = timeline
            updated.quietnessScore = SleepSession.computeQuietnessScore(
                monitoredMinutes: monitoredMin,
                avgAmbientDbfs: avgAmbientDbfs,
                clips: updated.clips
            )
            return updated
        }
    }

    func checkpointProgress(
        sessionId: String,
        avgAmbientDbfs: Float,
        timeline: [TimelineBucket],
        endedAtEpochMs: Int64?
    ) async -> SleepSession? {
        await updateSession(sessionId) { existing in
            let endRef = endedAtEpochMs ?? Int64(Date().timeIntervalSince1970 * 1000)
            let monitoredMin = max(1, Int((endRef - existing.startedAtEpochMs) / 60_000))
            var updated = existing
            if let endedAtEpochMs {
                updated.endedAtEpochMs = endedAtEpochMs
            }
            updated.avgAmbientDbfs = avgAmbientDbfs
            updated.totalMonitoredMinutes = monitoredMin
            updated.timeline = timeline
            updated.quietnessScore = SleepSession.computeQuietnessScore(
                monitoredMinutes: monitoredMin,
                avgAmbientDbfs: avgAmbientDbfs,
                clips: updated.clips
            )
            return updated
        }
    }

    func updateClipTranscript(sessionId: String, clipId: String, state: TranscriptState, transcript: String) async {
        _ = await updateSession(sessionId) { session in
            var updated = session
            updated.clips = session.clips.map { clip in
                guard clip.id == clipId else { return clip }
                var next = clip
                next.transcriptState = state
                next.transcript = transcript
                return next
            }
            return updated
        }
    }

    func toggleClipStarred(sessionId: String, clipId: String) async {
        _ = await updateSession(sessionId) { session in
            var updated = session
            updated.clips = session.clips.map { clip in
                guard clip.id == clipId else { return clip }
                var next = clip
                next.starred.toggle()
                return next
            }
            return updated
        }
    }

    func deleteClip(sessionId: String, clipId: String) async {
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            ioQueue.async {
                guard var session = self.sessions.first(where: { $0.sessionId == sessionId })
                        ?? self.readSessionFileLocked(self.sessionDir(sessionId)),
                      let clip = session.clips.first(where: { $0.id == clipId })
                else {
                    continuation.resume()
                    return
                }
                try? FileManager.default.removeItem(at: self.clipFile(sessionId: sessionId, fileName: clip.fileName))
                session.clips.removeAll { $0.id == clipId }
                session.quietnessScore = SleepSession.computeQuietnessScore(
                    monitoredMinutes: session.totalMonitoredMinutes,
                    avgAmbientDbfs: session.avgAmbientDbfs,
                    clips: session.clips
                )
                self.writeSessionAtomicLocked(dir: self.sessionDir(sessionId), session: session)
                DispatchQueue.main.async {
                    self.sessions = self.sessions.map { $0.sessionId == sessionId ? session : $0 }
                }
                continuation.resume()
            }
        }
    }

    func deleteSession(sessionId: String) async {
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            ioQueue.async {
                try? FileManager.default.removeItem(at: self.sessionDir(sessionId))
                DispatchQueue.main.async {
                    self.sessions.removeAll { $0.sessionId == sessionId }
                }
                continuation.resume()
            }
        }
    }

    func exportSessionZip(_ session: SleepSession) async -> Result<URL, Error> {
        await withCheckedContinuation { continuation in
            ioQueue.async {
                do {
                    let exportDir = FileManager.default.temporaryDirectory.appendingPathComponent("exports", isDirectory: true)
                    try FileManager.default.createDirectory(at: exportDir, withIntermediateDirectories: true)
                    let zipURL = exportDir.appendingPathComponent("DeepSleep_\(session.sessionId).zip")
                    var files: [(String, Data)] = [
                        ("睡眠声学报告_\(session.sessionId).txt", Data(self.buildReadableReport(session).utf8))
                    ]
                    let dir = self.sessionDir(session.sessionId)
                    let items = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)) ?? []
                    for file in items.sorted(by: { $0.lastPathComponent < $1.lastPathComponent }) {
                        var isDir: ObjCBool = false
                        guard FileManager.default.fileExists(atPath: file.path, isDirectory: &isDir), !isDir.boolValue else { continue }
                        if file.lastPathComponent.hasSuffix(".tmp") { continue }
                        files.append((file.lastPathComponent, try Data(contentsOf: file)))
                    }
                    try ZipArchiveWriter.write(zipURL: zipURL, files: files)
                    continuation.resume(returning: .success(zipURL))
                } catch {
                    continuation.resume(returning: .failure(error))
                }
            }
        }
    }

    private func updateSession(_ sessionId: String, updater: @escaping (SleepSession) -> SleepSession) async -> SleepSession? {
        await withCheckedContinuation { continuation in
            ioQueue.async {
                let existing = self.sessions.first(where: { $0.sessionId == sessionId })
                    ?? self.readSessionFileLocked(self.sessionDir(sessionId))
                guard let existing else {
                    continuation.resume(returning: nil)
                    return
                }
                let updated = updater(existing)
                self.writeSessionAtomicLocked(dir: self.sessionDir(sessionId), session: updated)
                DispatchQueue.main.async {
                    if let idx = self.sessions.firstIndex(where: { $0.sessionId == sessionId }) {
                        self.sessions[idx] = updated
                    } else {
                        self.sessions = ([updated] + self.sessions).sorted { $0.startedAtEpochMs > $1.startedAtEpochMs }
                    }
                }
                continuation.resume(returning: updated)
            }
        }
    }

    private func reloadAllSessionsLocked() {
        let root = rootStorageDir()
        let dirs = (try? FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: [.isDirectoryKey])) ?? []
        let loaded = dirs.compactMap { readSessionFileLocked($0) }.sorted { $0.startedAtEpochMs > $1.startedAtEpochMs }
        let finalized = finalizeOrphanedSessionsLocked(loaded)
        DispatchQueue.main.async { self.sessions = finalized }
    }

    /// Close sessions left open by a crash or force-quit so the morning report is not stuck on "监测进行中".
    private func finalizeOrphanedSessionsLocked(_ sessions: [SleepSession]) -> [SleepSession] {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        return sessions.map { session in
            guard session.endedAtEpochMs == nil, session.startedAtEpochMs < launchEpochMs else { return session }
            var next = session
            next.endedAtEpochMs = now
            next.totalMonitoredMinutes = max(1, Int((now - session.startedAtEpochMs) / 60_000))
            next.quietnessScore = SleepSession.computeQuietnessScore(
                monitoredMinutes: next.totalMonitoredMinutes,
                avgAmbientDbfs: next.avgAmbientDbfs,
                clips: next.clips
            )
            writeSessionAtomicLocked(dir: sessionDir(session.sessionId), session: next)
            return next
        }
    }

    private func readSessionFileLocked(_ dir: URL) -> SleepSession? {
        let file = dir.appendingPathComponent("session.json")
        guard let data = try? Data(contentsOf: file),
              var session = try? decoder.decode(SleepSession.self, from: data)
        else { return nil }
        session.clips = session.clips.filter {
            FileManager.default.fileExists(atPath: dir.appendingPathComponent($0.fileName).path)
        }
        return session
    }

    private func writeSessionAtomicLocked(dir: URL, session: SleepSession) {
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let tmp = dir.appendingPathComponent("session.json.tmp")
        let dst = dir.appendingPathComponent("session.json")
        guard let data = try? encoder.encode(session) else { return }
        try? data.write(to: tmp, options: .atomic)
        try? FileManager.default.removeItem(at: dst)
        try? FileManager.default.moveItem(at: tmp, to: dst)
    }

    private func buildReadableReport(_ session: SleepSession) -> String {
        let fmt = DateFormatter()
        fmt.dateFormat = "yyyy-MM-dd HH:mm:ss"
        let clipFmt = DateFormatter()
        clipFmt.dateFormat = "HH:mm:ss"
        var lines: [String] = [
            "=== DeepSleep 夜间睡眠声学报告 ===",
            "会话编号: \(session.sessionId)",
            "开始时间: \(fmt.string(from: Date(timeIntervalSince1970: Double(session.startedAtEpochMs) / 1000)))"
        ]
        if let ended = session.endedAtEpochMs {
            lines.append("结束时间: \(fmt.string(from: Date(timeIntervalSince1970: Double(ended) / 1000)))")
        }
        lines.append("监测时长: \(session.totalMonitoredMinutes) 分钟")
        lines.append("睡眠安静度评分: \(session.quietnessScore) / 100")
        lines.append(String(format: "环境底噪均值: %.1f dBFS", session.avgAmbientDbfs))
        lines.append("捕获声音片段: \(session.clips.count) 段 (疑似梦话/呢喃 \(session.dreamTalkCount) 段)")
        lines.append("")
        lines.append("--- 声音片段明细 ---")
        for (index, clip) in session.clips.enumerated() {
            let dur = String(format: "%.1fs", Float(clip.durationMs) / 1000)
            let star = clip.starred ? " [★收藏]" : ""
            let time = clipFmt.string(from: Date(timeIntervalSince1970: Double(clip.capturedAtEpochMs) / 1000))
            lines.append("\(index + 1). [\(time)] \(clip.tag.label)\(star) (\(dur), VAD峰值 \(Int(clip.peakVadProb * 100))%) -> \(clip.fileName)")
            if !clip.transcript.isEmpty {
                lines.append("   离线转写: 「\(clip.transcript)」")
            }
        }
        return lines.joined(separator: "\n") + "\n"
    }

    private static func loadSettings(from defaults: UserDefaults) -> UserSettings {
        UserSettings(
            startThreshold: {
                guard defaults.object(forKey: "start_threshold") != nil else { return 0.40 }
                return min(0.75, max(0.15, defaults.float(forKey: "start_threshold")))
            }(),
            micGainDb: {
                guard defaults.object(forKey: "mic_gain_db") != nil else { return 12 }
                return min(24, max(0, defaults.float(forKey: "mic_gain_db")))
            }(),
            autoTranscribe: defaults.object(forKey: "auto_transcribe") as? Bool ?? true,
            captureLoudSnoreEvents: defaults.bool(forKey: "capture_snore")
        )
    }
}
