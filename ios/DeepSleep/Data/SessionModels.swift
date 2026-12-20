import Foundation

enum AcousticTag: String, Codable, CaseIterable {
    case dreamTalk = "DREAM_TALK"
    case whisper = "WHISPER"
    case snoreBreath = "SNORE_BREATH"
    case nightNoise = "NIGHT_NOISE"

    var label: String {
        switch self {
        case .dreamTalk: return "疑似梦话"
        case .whisper: return "轻声呢喃"
        case .snoreBreath: return "鼾声/重呼吸"
        case .nightNoise: return "夜间响动"
        }
    }
}

enum TranscriptState: String, Codable {
    case pending = "PENDING"
    case running = "RUNNING"
    case done = "DONE"
    case empty = "EMPTY"
    case failed = "FAILED"

    var label: String {
        switch self {
        case .pending: return "待转写"
        case .running: return "离线转写中…"
        case .done: return "已转写"
        case .empty: return "未检出清晰词句"
        case .failed: return "转写失败"
        }
    }
}

struct SleepClip: Codable, Identifiable, Equatable {
    var id: String
    var fileName: String
    var capturedAtEpochMs: Int64
    var durationMs: Int64
    var peakVadProb: Float
    var avgVadProb: Float = 0
    var peakDbfs: Float = -40
    var avgRms: Float = 0
    var tag: AcousticTag = .dreamTalk
    var starred: Bool = false
    var transcript: String = ""
    var transcriptState: TranscriptState = .pending
    var waveformBars: [Float] = []
}

struct TimelineBucket: Codable, Equatable {
    var bucketStartEpochMs: Int64
    var avgDbfs: Float
    var peakDbfs: Float
    var maxVadProb: Float
    var activeSpeechSeconds: Float = 0
    var clipCount: Int = 0
}

struct SleepSession: Codable, Identifiable, Equatable {
    var sessionId: String
    var startedAtEpochMs: Int64
    var endedAtEpochMs: Int64? = nil
    var startThreshold: Float = 0.55
    var autoTranscribe: Bool = true
    var quietnessScore: Int = 96
    var avgAmbientDbfs: Float = -58
    var totalMonitoredMinutes: Int = 0
    var clips: [SleepClip] = []
    var timeline: [TimelineBucket] = []

    var id: String { sessionId }

    var dreamTalkCount: Int {
        clips.filter { $0.tag == .dreamTalk || $0.tag == .whisper }.count
    }

    var totalClipDurationSeconds: Int {
        Int(clips.reduce(Int64(0)) { $0 + $1.durationMs } / 1000)
    }

    static func computeQuietnessScore(
        monitoredMinutes: Int,
        avgAmbientDbfs: Float,
        clips: [SleepClip]
    ) -> Int {
        let effectiveHours = Float(max(monitoredMinutes, 15)) / 60
        let clipsPerHour = Float(clips.count) / effectiveHours
        let activeSecPerHour = (Float(clips.reduce(Int64(0)) { $0 + $1.durationMs }) / 1000) / effectiveHours
        let ambientPenalty = min(30, max(0, avgAmbientDbfs + 50) * 1.1)
        let eventPenalty = min(48, clipsPerHour * 2.8 + activeSecPerHour * 0.22)
        return min(100, max(35, Int((100 - ambientPenalty - eventPenalty).rounded())))
    }
}

struct UserSettings: Equatable {
    var startThreshold: Float = 0.40
    var micGainDb: Float = 12
    var autoTranscribe: Bool = true
    var captureLoudSnoreEvents: Bool = false

    var sensitivityLevel: Float {
        min(1, max(0, (0.75 - startThreshold) / 0.60))
    }

    static func thresholdFromSensitivity(_ sensitivity01: Float) -> Float {
        min(0.75, max(0.15, 0.75 - min(1, max(0, sensitivity01)) * 0.60))
    }
}

enum ClipFilter: String, CaseIterable, Identifiable {
    case all = "全部片段"
    case dreamTalkOnly = "疑似梦话"
    case withTranscript = "含转写文字"
    case starred = "★ 已收藏"

    var id: String { rawValue }
}
