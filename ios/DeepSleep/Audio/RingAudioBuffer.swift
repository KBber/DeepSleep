import Foundation

/// Fixed-capacity circular PCM16 buffer that retains pre-trigger audio with no per-frame heap growth.
final class RingAudioBuffer {
    let capacitySamples: Int
    private var buffer: [Int16]
    private var writePos = 0
    private(set) var size = 0

    init(capacitySamples: Int) {
        precondition(capacitySamples > 0, "capacitySamples must be positive")
        self.capacitySamples = capacitySamples
        self.buffer = [Int16](repeating: 0, count: capacitySamples)
    }

    func write(_ samples: [Int16], length: Int? = nil) {
        samples.withUnsafeBufferPointer { ptr in
            write(ptr.baseAddress!, length: min(length ?? samples.count, samples.count))
        }
    }

    func write(_ samples: UnsafePointer<Int16>, length: Int) {
        guard length > 0 else { return }
        let srcOffset = length > capacitySamples ? length - capacitySamples : 0
        let toCopy = length - srcOffset

        let firstChunk = min(toCopy, capacitySamples - writePos)
        buffer.withUnsafeMutableBufferPointer { dst in
            dst.baseAddress!.advanced(by: writePos).update(from: samples.advanced(by: srcOffset), count: firstChunk)
            let remaining = toCopy - firstChunk
            if remaining > 0 {
                dst.baseAddress!.update(from: samples.advanced(by: srcOffset + firstChunk), count: remaining)
            }
        }

        writePos = (writePos + toCopy) % capacitySamples
        size = min(capacitySamples, size + toCopy)
    }

    func snapshot() -> [Int16] {
        guard size > 0 else { return [] }
        var out = [Int16](repeating: 0, count: size)
        if size < capacitySamples {
            out.replaceSubrange(0..<size, with: buffer[0..<size])
        } else {
            let tailLen = capacitySamples - writePos
            out.replaceSubrange(0..<tailLen, with: buffer[writePos..<capacitySamples])
            if writePos > 0 {
                out.replaceSubrange(tailLen..<size, with: buffer[0..<writePos])
            }
        }
        return out
    }

    func clear() {
        writePos = 0
        size = 0
    }
}
