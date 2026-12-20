import CoreML
import Foundation

protocol VadInferenceEngine: AnyObject {
    func processFrame(_ pcm512: [Int16]) -> Float
    func resetState()
}

/// On-device Silero VAD v5 wrapper using the Core ML conversion of the Android ONNX model.
/// Contract: 16 kHz, 512-sample frames, 64-sample context, state [2, 1, 128], silence drift reset.
final class SileroVadEngine: VadInferenceEngine {
    static let sampleRate = 16_000
    static let frameSamples = 512
    static let contextSamples = 64
    static let windowSamples = contextSamples + frameSamples
    static let stateElements = 2 * 1 * 128
    private static let silenceDriftResetFrames = 312

    private let model: MLModel
    private let audioArray: MLMultiArray
    private let stateArray: MLMultiArray
    private var contextWindow = [Float](repeating: 0, count: contextSamples)
    private var continuousQuietFrames = 0

    init(modelURL: URL? = nil) throws {
        let url = try modelURL ?? Self.bundledModelURL()
        let config = MLModelConfiguration()
        config.computeUnits = .cpuAndNeuralEngine
        model = try MLModel(contentsOf: url, configuration: config)
        audioArray = try MLMultiArray(shape: [1, NSNumber(value: Self.windowSamples)], dataType: .float32)
        stateArray = try MLMultiArray(shape: [2, 1, 128], dataType: .float32)
        resetState()
    }

    func processFrame(_ pcm512: [Int16]) -> Float {
        precondition(pcm512.count >= Self.frameSamples, "Silero VAD v5 requires 512 samples")

        for i in 0..<Self.contextSamples {
            audioArray[i] = NSNumber(value: contextWindow[i])
        }
        for i in 0..<Self.frameSamples {
            audioArray[Self.contextSamples + i] = NSNumber(value: Float(pcm512[i]) / 32768)
        }
        for i in 0..<Self.contextSamples {
            contextWindow[i] = audioArray[Self.windowSamples - Self.contextSamples + i].floatValue
        }

        let provider = try? MLDictionaryFeatureProvider(dictionary: [
            "audio": MLFeatureValue(multiArray: audioArray),
            "recurrent_state": MLFeatureValue(multiArray: stateArray)
        ])
        guard let provider,
              let result = try? model.prediction(from: provider),
              let probabilityArray = result.featureValue(for: "probability")?.multiArrayValue,
              let nextState = result.featureValue(for: "state_out")?.multiArrayValue
        else {
            return 0
        }

        let prob = min(1, max(0, probabilityArray[0].floatValue))
        for i in 0..<Self.stateElements {
            stateArray[i] = nextState[i]
        }

        if prob < 0.12 {
            continuousQuietFrames += 1
            if continuousQuietFrames >= Self.silenceDriftResetFrames {
                resetState()
            }
        } else {
            continuousQuietFrames = 0
        }
        return prob
    }

    func resetState() {
        contextWindow = [Float](repeating: 0, count: Self.contextSamples)
        for i in 0..<Self.stateElements {
            stateArray[i] = 0
        }
        continuousQuietFrames = 0
    }

    private static func bundledModelURL() throws -> URL {
        if let compiled = Bundle.main.url(forResource: "SileroVAD", withExtension: "mlmodelc") {
            return compiled
        }
        if let package = Bundle.main.url(forResource: "SileroVAD", withExtension: "mlpackage") {
            return package
        }
        throw NSError(domain: "DeepSleep", code: 1, userInfo: [NSLocalizedDescriptionKey: "未找到端侧 Silero VAD 模型"])
    }
}
