import Foundation

/// Soft-clipping digital preamp for far-field bedside capture (0...+24 dB) with a tanh knee.
final class AudioGainProcessor {
    static let minGainDb: Float = 0
    static let maxGainDb: Float = 24
    static let defaultGainDb: Float = 12

    private static let knee: Float = 0.82
    private static let headroom: Float = 1 - knee

    static func dbToLinear(_ gainDb: Float) -> Float {
        let clamped = min(max(gainDb, minGainDb), maxGainDb)
        return pow(10, clamped / 20)
    }

    func applyGain(input: UnsafePointer<Int16>, output: UnsafeMutablePointer<Int16>, gainDb: Float, length: Int) {
        let linear = Self.dbToLinear(gainDb)
        if linear <= 1.001 {
            if input != UnsafePointer(output) {
                output.update(from: input, count: length)
            }
            return
        }

        for i in 0..<length {
            let norm = (Float(input[i]) / 32768) * linear
            let absNorm = abs(norm)
            let limited: Float
            if absNorm <= Self.knee {
                limited = norm
            } else {
                let sign: Float = norm >= 0 ? 1 : -1
                let excess = (absNorm - Self.knee) / Self.headroom
                limited = sign * (Self.knee + Self.headroom * tanh(excess))
            }
            let pcm = Int((limited * 32767).rounded())
            output[i] = Int16(clamping: min(max(pcm, Int(Int16.min)), Int(Int16.max)))
        }
    }

    func applyGain(_ input: [Int16], gainDb: Float) -> [Int16] {
        var output = [Int16](repeating: 0, count: input.count)
        input.withUnsafeBufferPointer { src in
            output.withUnsafeMutableBufferPointer { dst in
                applyGain(input: src.baseAddress!, output: dst.baseAddress!, gainDb: gainDb, length: input.count)
            }
        }
        return output
    }
}
