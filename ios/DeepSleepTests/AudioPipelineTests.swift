import XCTest
@testable import DeepSleep

final class AudioPipelineTests: XCTestCase {
    func testRingAudioBufferPreservesChronologicalOrderAcrossWrapAround() {
        let ring = RingAudioBuffer(capacitySamples: 10)
        ring.write([1, 2, 3, 4, 5, 6])
        XCTAssertEqual(ring.snapshot(), [1, 2, 3, 4, 5, 6])

        ring.write([7, 8, 9, 10, 11, 12, 13])
        XCTAssertEqual(ring.size, 10)
        XCTAssertEqual(ring.snapshot(), [4, 5, 6, 7, 8, 9, 10, 11, 12, 13])

        ring.clear()
        XCTAssertEqual(ring.size, 0)
        XCTAssertTrue(ring.snapshot().isEmpty)
    }

    func testWavFileWriterWritesValidHeaderAndRoundTripsPcm16() throws {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("deepsleep_wav_test_\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let wavFile = tempDir.appendingPathComponent("sample.wav")
        let samples = (0..<16_000).map { idx -> Int16 in Int16(((idx % 200) - 100) * 120) }
        let writer = try WavFileWriter(outputFile: wavFile, sampleRate: 16_000)
        writer.writeSamples(samples)
        let summary = writer.finish(targetBars: 48)

        XCTAssertEqual(summary.totalSamples, 16_000)
        XCTAssertEqual(summary.durationMs, 1_000)
        XCTAssertEqual(summary.waveformBars.count, 48)
        let attrs = try FileManager.default.attributesOfItem(atPath: wavFile.path)
        XCTAssertEqual(attrs[.size] as? UInt64, UInt64(44 + samples.count * 2))

        let raw = try Data(contentsOf: wavFile)
        XCTAssertEqual(String(bytes: raw[0..<4], encoding: .ascii), "RIFF")
        XCTAssertEqual(String(bytes: raw[8..<12], encoding: .ascii), "WAVE")
        XCTAssertEqual(String(bytes: raw[36..<40], encoding: .ascii), "data")
        XCTAssertEqual(WavFileWriter.readPcm16Mono(wavFile), samples)
    }

    func testSpeechSegmenterRejectsShortTransientNoiseAndPreservesPreRoll() throws {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("deepsleep_seg_test_\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: tempDir) }

        var fakeClock: Int64 = 1_700_000_000_000
        var saved: [(SleepClip, URL)] = []
        let config = SegmenterConfig(
            sampleRate: 16_000,
            frameSamples: 512,
            preBufferMs: 640,
            startThreshold: 0.55,
            hysteresisMargin: 0.20,
            minSpeechFrames: 8,
            trailingSilenceFrames: 10,
            minRmsGate: 200
        )
        let segmenter = SpeechSegmenter(
            sessionDir: tempDir,
            initialConfig: config,
            clockMs: { fakeClock },
            onClipCompleted: { clip, file in saved.append((clip, file)) }
        )

        let quiet = [Int16](repeating: 40, count: 512)
        let loud = (0..<512).map { idx -> Int16 in idx % 2 == 0 ? 3200 : -3200 }

        for _ in 0..<15 {
            _ = segmenter.processFrame(quiet, vadProb: 0.05)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .idle)

        for _ in 0..<4 {
            _ = segmenter.processFrame(loud, vadProb: 0.80)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .candidate)

        for _ in 0..<12 {
            _ = segmenter.processFrame(quiet, vadProb: 0.04)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .idle)
        XCTAssertTrue(saved.isEmpty)

        for _ in 0..<25 {
            _ = segmenter.processFrame(loud, vadProb: 0.86)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .recording)

        for _ in 0..<5 {
            _ = segmenter.processFrame(loud, vadProb: 0.42)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .recording)

        for _ in 0..<10 {
            _ = segmenter.processFrame(quiet, vadProb: 0.03)
            fakeClock += 32
        }
        XCTAssertEqual(segmenter.state, .idle)
        XCTAssertEqual(saved.count, 1)

        let (clip, file) = saved[0]
        XCTAssertTrue(FileManager.default.fileExists(atPath: file.path))
        XCTAssertEqual(clip.tag, .dreamTalk)
        XCTAssertEqual(WavFileWriter.readPcm16Mono(file).count, 52 * 512)
    }

    func testOfflineAsrTextCleanerAndQuietnessScore() {
        XCTAssertEqual(OfflineAsrEngine.cleanTranscriptText("  今 天   晚 上 不 要 关 灯 "), "今天晚上不要关灯")
        XCTAssertEqual(OfflineAsrEngine.cleanTranscriptText("打 开 AI 模 式 hello   world 测 试"), "打开 AI 模式 hello world 测试")
        if let recognizer = OfflineAsrEngine.bestOnDeviceRecognizer() {
            XCTAssertTrue(recognizer.isAvailable)
            XCTAssertTrue(recognizer.supportsOnDeviceRecognition)
        }
        XCTAssertEqual(
            SleepSession.computeQuietnessScore(monitoredMinutes: 480, avgAmbientDbfs: -56, clips: []),
            100
        )
    }

    func testSileroVadEngineLoadsBundledCoreMLModelAndScoresSilenceLow() throws {
        let engine = try SileroVadEngine()
        let silence = [Int16](repeating: 0, count: 512)
        var last: Float = 1
        for _ in 0..<8 {
            last = engine.processFrame(silence)
        }
        XCTAssertLessThan(last, 0.20, "Silent frames should stay well below the default speech threshold, got \(last)")
        engine.resetState()
    }

    func testAudioGainProcessorAmplifiesWhispersAndSoftLimitsPeaks() {
        let processor = AudioGainProcessor()
        let whisper = [Int16](repeating: 80, count: 512)
        let boosted = processor.applyGain(whisper, gainDb: 12)
        XCTAssertTrue((305...330).contains(Int(boosted[0])), "Expected boosted whisper around 318, got \(boosted[0])")

        let loud = [Int16](repeating: 25_000, count: 512)
        let limited = processor.applyGain(loud, gainDb: 24)
        XCTAssertTrue((28_000...32_767).contains(Int(limited[0])), "Soft-limited peak should stay in range, got \(limited[0])")
    }
}
