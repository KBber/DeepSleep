import Foundation

struct SegmenterConfig {
    var sampleRate: Int = 16_000
    var frameSamples: Int = 512
    var preBufferMs: Int = 2500
    var startThreshold: Float = 0.40
    var hysteresisMargin: Float = 0.14
    var minSpeechFrames: Int = 5
    var trailingSilenceFrames: Int = 63
    var maxClipFrames: Int = 1875
    var minRmsGate: Float = 45
    var captureLoudSnoreEvents: Bool = false

    var endThreshold: Float { max(0.10, startThreshold - hysteresisMargin) }

    var effectiveMinRmsGate: Float {
        if startThreshold <= 0.28 { return min(minRmsGate, 20) }
        if startThreshold <= 0.42 { return min(minRmsGate, 45) }
        return minRmsGate
    }

    var preBufferSamples: Int { (sampleRate * preBufferMs) / 1000 }
}

struct FrameTelemetry {
    var vadProb: Float
    var rms: Float
    var dbfs: Float
    var state: SpeechSegmenter.State
    var currentClipDurationMs: Int64
}

/// Dual-threshold hysteresis slicer with a 2.5 s pre-roll ring and 5-minute timeline buckets.
final class SpeechSegmenter {
    enum State: Equatable {
        case idle, candidate, recording
    }

    var config: SegmenterConfig
    private let sessionDir: URL
    private let clockMs: () -> Int64
    private let onClipCompleted: (SleepClip, URL) -> Void
    private let ringBuffer: RingAudioBuffer

    private(set) var state: State = .idle
    private var candidateSpeechFrames = 0
    private var trailingSilentFrames = 0
    private var recordedLiveFrames = 0

    private var activeWriter: WavFileWriter?
    private var activeTempFile: URL?
    private var activeClipStartEpochMs: Int64 = 0
    private var activePeakVad: Float = 0
    private var activeVadSum: Double = 0
    private var activeVadCount = 0
    private var activeTriggeredByLoudNoise = false

    private var bucketStartMs: Int64 = 0
    private var bucketDbfsSum: Double = 0
    private var bucketFrames: Int64 = 0
    private var bucketPeakDbfs: Float = -90
    private var bucketMaxVad: Float = 0
    private var bucketSpeechFrames: Int64 = 0
    private var bucketClips = 0
    private var completedBuckets: [TimelineBucket] = []

    private var ambientDbfsSum: Double = 0
    private var ambientFrames: Int64 = 0

    var avgAmbientDbfs: Float {
        ambientFrames > 0 ? Float(ambientDbfsSum / Double(ambientFrames)) : -58
    }

    init(
        sessionDir: URL,
        initialConfig: SegmenterConfig = SegmenterConfig(),
        clockMs: @escaping () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) },
        onClipCompleted: @escaping (SleepClip, URL) -> Void
    ) {
        self.sessionDir = sessionDir
        self.config = initialConfig
        self.clockMs = clockMs
        self.onClipCompleted = onClipCompleted
        self.ringBuffer = RingAudioBuffer(capacitySamples: initialConfig.preBufferSamples)
    }

    func processFrame(_ pcmFrame: [Int16], vadProb: Float) -> FrameTelemetry {
        let nowMs = clockMs()
        let rms = Self.computeRms(pcmFrame)
        let dbfs = Self.rmsToDbfs(rms)
        let cfg = config

        updateTimelineBucket(nowMs: nowMs, dbfs: dbfs, vadProb: vadProb, cfg: cfg)

        let isVoiceActive = vadProb >= cfg.startThreshold && rms >= cfg.effectiveMinRmsGate
        let isLoudSnoreActive = cfg.captureLoudSnoreEvents && rms >= Self.loudSnoreRmsGate && vadProb >= 0.18

        switch state {
        case .idle:
            ringBuffer.write(pcmFrame)
            ambientDbfsSum += Double(dbfs)
            ambientFrames += 1
            if isVoiceActive || isLoudSnoreActive {
                state = .candidate
                candidateSpeechFrames = 1
                activePeakVad = vadProb
                activeVadSum = Double(vadProb)
                activeVadCount = 1
                activeTriggeredByLoudNoise = !isVoiceActive && isLoudSnoreActive
            }

        case .candidate:
            ringBuffer.write(pcmFrame)
            if isVoiceActive || isLoudSnoreActive {
                candidateSpeechFrames += 1
                if vadProb > activePeakVad { activePeakVad = vadProb }
                activeVadSum += Double(vadProb)
                activeVadCount += 1
                if isVoiceActive { activeTriggeredByLoudNoise = false }

                if candidateSpeechFrames >= cfg.minSpeechFrames {
                    let preRoll = ringBuffer.snapshot()
                    let preRollMs = Int64(preRoll.count * 1000) / Int64(cfg.sampleRate)
                    activeClipStartEpochMs = nowMs - preRollMs
                    let tmpFile = sessionDir.appendingPathComponent(".recording_\(UUID().uuidString).wav.tmp")
                    if let writer = try? WavFileWriter(outputFile: tmpFile, sampleRate: cfg.sampleRate) {
                        writer.writeSamples(preRoll)
                        activeTempFile = tmpFile
                        activeWriter = writer
                        state = .recording
                        trailingSilentFrames = 0
                        recordedLiveFrames = candidateSpeechFrames
                    } else {
                        state = .idle
                        candidateSpeechFrames = 0
                    }
                }
            } else {
                state = .idle
                candidateSpeechFrames = 0
            }

        case .recording:
            activeWriter?.writeSamples(pcmFrame)
            recordedLiveFrames += 1
            if vadProb > activePeakVad { activePeakVad = vadProb }
            activeVadSum += Double(vadProb)
            activeVadCount += 1

            let stillSpeaking = vadProb >= cfg.endThreshold
                || (cfg.captureLoudSnoreEvents && rms >= Self.loudSnoreRmsGate * 0.75)
            if stillSpeaking {
                trailingSilentFrames = 0
            } else {
                trailingSilentFrames += 1
            }

            if trailingSilentFrames >= cfg.trailingSilenceFrames || recordedLiveFrames >= cfg.maxClipFrames {
                finalizeActiveClip()
            }
        }

        let currentDurMs: Int64
        if state == .recording {
            currentDurMs = Int64((ringBuffer.size + recordedLiveFrames * cfg.frameSamples) * 1000) / Int64(cfg.sampleRate)
        } else {
            currentDurMs = 0
        }

        return FrameTelemetry(
            vadProb: vadProb,
            rms: rms,
            dbfs: dbfs,
            state: state,
            currentClipDurationMs: currentDurMs
        )
    }

    func flushAndStop() -> [TimelineBucket] {
        if state == .recording {
            finalizeActiveClip()
        } else {
            state = .idle
            candidateSpeechFrames = 0
        }
        ringBuffer.clear()
        flushCurrentBucketIfNonEmpty()
        return completedBuckets
    }

    func snapshotTimeline() -> [TimelineBucket] {
        var list = completedBuckets
        if bucketFrames > 0 {
            list.append(buildCurrentBucket())
        }
        return list
    }

    private func finalizeActiveClip() {
        let writer = activeWriter
        let tmpFile = activeTempFile
        activeWriter = nil
        activeTempFile = nil
        state = .idle
        candidateSpeechFrames = 0
        trailingSilentFrames = 0
        recordedLiveFrames = 0
        ringBuffer.clear()

        guard let writer, let tmpFile else { return }
        let summary = writer.finish(targetBars: 48)
        if summary.durationMs < 600 {
            try? FileManager.default.removeItem(at: tmpFile)
            return
        }

        let durationSec = max(1, Int((Double(summary.durationMs) / 1000.0).rounded()))
        let stamp = Self.fileStamp.string(from: Date(timeIntervalSince1970: Double(activeClipStartEpochMs) / 1000))
        var finalFile = sessionDir.appendingPathComponent(String(format: "%@_%03ds.wav", stamp, durationSec))
        var suffix = 1
        while FileManager.default.fileExists(atPath: finalFile.path) {
            finalFile = sessionDir.appendingPathComponent(String(format: "%@_%03ds_%d.wav", stamp, durationSec, suffix))
            suffix += 1
        }

        do {
            if FileManager.default.fileExists(atPath: finalFile.path) {
                try FileManager.default.removeItem(at: finalFile)
            }
            try FileManager.default.moveItem(at: tmpFile, to: finalFile)
        } catch {
            try? FileManager.default.copyItem(at: tmpFile, to: finalFile)
            try? FileManager.default.removeItem(at: tmpFile)
        }

        let avgVad = activeVadCount > 0 ? Float(activeVadSum / Double(activeVadCount)) : activePeakVad
        let tag = classifyAcousticEvent(
            peakVad: activePeakVad,
            avgVad: avgVad,
            avgRms: summary.avgRms,
            peakDbfs: summary.peakDbfs,
            triggeredByLoudNoise: activeTriggeredByLoudNoise
        )
        bucketClips += 1

        let clip = SleepClip(
            id: UUID().uuidString,
            fileName: finalFile.lastPathComponent,
            capturedAtEpochMs: activeClipStartEpochMs,
            durationMs: summary.durationMs,
            peakVadProb: activePeakVad,
            avgVadProb: avgVad,
            peakDbfs: summary.peakDbfs,
            avgRms: summary.avgRms,
            tag: tag,
            waveformBars: summary.waveformBars
        )
        onClipCompleted(clip, finalFile)
    }

    private func classifyAcousticEvent(
        peakVad: Float,
        avgVad: Float,
        avgRms: Float,
        peakDbfs: Float,
        triggeredByLoudNoise: Bool
    ) -> AcousticTag {
        if triggeredByLoudNoise && peakVad < config.startThreshold {
            return avgRms > 900 ? .snoreBreath : .nightNoise
        }
        if peakVad >= 0.68 && peakDbfs >= -26 {
            return .dreamTalk
        }
        if peakVad >= config.startThreshold && peakDbfs < -26 {
            return .whisper
        }
        return avgVad >= 0.30 ? .dreamTalk : .snoreBreath
    }

    private func updateTimelineBucket(nowMs: Int64, dbfs: Float, vadProb: Float, cfg: SegmenterConfig) {
        if bucketStartMs == 0 {
            bucketStartMs = nowMs
        } else if nowMs - bucketStartMs >= Self.bucketWindowMs {
            flushCurrentBucketIfNonEmpty()
            bucketStartMs = nowMs
        }
        bucketDbfsSum += Double(dbfs)
        bucketFrames += 1
        if dbfs > bucketPeakDbfs { bucketPeakDbfs = dbfs }
        if vadProb > bucketMaxVad { bucketMaxVad = vadProb }
        if vadProb >= cfg.startThreshold { bucketSpeechFrames += 1 }
    }

    private func flushCurrentBucketIfNonEmpty() {
        guard bucketFrames > 0 else { return }
        completedBuckets.append(buildCurrentBucket())
        bucketDbfsSum = 0
        bucketFrames = 0
        bucketPeakDbfs = -90
        bucketMaxVad = 0
        bucketSpeechFrames = 0
        bucketClips = 0
    }

    private func buildCurrentBucket() -> TimelineBucket {
        let avgDb = bucketFrames > 0 ? Float(bucketDbfsSum / Double(bucketFrames)) : -65
        let activeSec = Float(bucketSpeechFrames * Int64(config.frameSamples)) / Float(config.sampleRate)
        return TimelineBucket(
            bucketStartEpochMs: bucketStartMs,
            avgDbfs: min(0, max(-90, avgDb)),
            peakDbfs: min(0, max(-90, bucketPeakDbfs)),
            maxVadProb: min(1, max(0, bucketMaxVad)),
            activeSpeechSeconds: activeSec,
            clipCount: bucketClips
        )
    }

    static func computeRms(_ samples: [Int16], length: Int? = nil) -> Float {
        let count = min(length ?? samples.count, samples.count)
        guard count > 0 else { return 0 }
        var sumSq = 0.0
        for i in 0..<count {
            let s = Double(samples[i])
            sumSq += s * s
        }
        return Float(sqrt(sumSq / Double(count)))
    }

    static func rmsToDbfs(_ rms: Float) -> Float {
        if rms <= 0.5 { return -90 }
        return min(0, max(-90, Float(20.0 * log10(Double(rms) / 32768.0))))
    }

    private static let bucketWindowMs: Int64 = 5 * 60 * 1000
    private static let loudSnoreRmsGate: Float = 1850
    private static let fileStamp: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyyMMdd_HHmmss"
        return f
    }()
}
