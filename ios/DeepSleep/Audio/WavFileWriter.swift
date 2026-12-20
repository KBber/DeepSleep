import Foundation

struct WavWriteSummary {
    let file: URL
    let totalSamples: Int64
    let durationMs: Int64
    let avgRms: Float
    let peakRms: Float
    let peakDbfs: Float
    let waveformBars: [Float]
}

/// Streams 16-bit little-endian PCM mono into a 44-byte RIFF WAV and builds a compact envelope.
final class WavFileWriter {
    let outputFile: URL
    private let sampleRate: Int
    private let channels: Int
    private var handle: FileHandle?
    private var ioBuffer = Data()

    private var totalSamplesWritten: Int64 = 0
    private var rmsSum: Double = 0
    private var rmsChunks: Int64 = 0
    private var peakRms: Float = 0
    private var maxAbsSample: Int = 1

    private var rawEnvelopePeaks = [Float](repeating: 0, count: 4096)
    private var envelopeSize = 0
    private var envelopeStride = 1
    private var strideAccumulatorPeak: Float = 0
    private var strideCounter = 0
    private var finished = false

    init(outputFile: URL, sampleRate: Int = 16_000, channels: Int = 1) throws {
        self.outputFile = outputFile
        self.sampleRate = sampleRate
        self.channels = channels
        try FileManager.default.createDirectory(at: outputFile.deletingLastPathComponent(), withIntermediateDirectories: true)
        FileManager.default.createFile(atPath: outputFile.path, contents: nil)
        handle = try FileHandle(forWritingTo: outputFile)
        try handle?.truncate(atOffset: 0)
        try writeWavHeader(dataBytes: 0)
        ioBuffer.reserveCapacity(4096)
    }

    func writeSamples(_ samples: [Int16], length: Int? = nil) {
        guard !finished else { return }
        let count = min(length ?? samples.count, samples.count)
        guard count > 0 else { return }

        let windowSize = 256
        var winStart = 0
        while winStart < count {
            let winLen = min(windowSize, count - winStart)
            var sumSq = 0.0
            var winPeak = 0
            for i in 0..<winLen {
                let v = Int(samples[winStart + i])
                let av = abs(v)
                if av > winPeak { winPeak = av }
                sumSq += Double(v * v)
            }
            if winPeak > maxAbsSample { maxAbsSample = winPeak }
            let winRms = Float(sqrt(sumSq / Double(winLen)))
            rmsSum += Double(winRms)
            rmsChunks += 1
            if winRms > peakRms { peakRms = winRms }
            recordEnvelopePeak(min(1, Float(winPeak) / 32768))
            winStart += winLen
        }

        samples.withUnsafeBytes { raw in
            let byteCount = count * 2
            ioBuffer.append(raw.bindMemory(to: UInt8.self).baseAddress!, count: byteCount)
        }
        if ioBuffer.count >= 4096 {
            flushByteBuffer()
        }
        totalSamplesWritten += Int64(count)
    }

    func finish(targetBars: Int = 48) -> WavWriteSummary {
        if !finished {
            if strideCounter > 0 && envelopeSize < rawEnvelopePeaks.count {
                rawEnvelopePeaks[envelopeSize] = strideAccumulatorPeak
                envelopeSize += 1
            }
            flushByteBuffer()
            let dataBytes = totalSamplesWritten * Int64(channels) * 2
            try? handle?.seek(toOffset: 0)
            try? writeWavHeader(dataBytes: dataBytes)
            try? handle?.close()
            handle = nil
            finished = true
        }

        let durationMs = (totalSamplesWritten * 1000) / Int64(sampleRate)
        let avgRms = rmsChunks > 0 ? Float(rmsSum / Double(rmsChunks)) : 0
        let peakDbfs = Float(20.0 * log10(Double(max(1, maxAbsSample)) / 32768.0))
        return WavWriteSummary(
            file: outputFile,
            totalSamples: totalSamplesWritten,
            durationMs: durationMs,
            avgRms: avgRms,
            peakRms: peakRms,
            peakDbfs: peakDbfs,
            waveformBars: buildDownsampledBars(targetBars)
        )
    }

    func abortAndDelete() {
        if !finished {
            try? handle?.close()
            handle = nil
            finished = true
        }
        try? FileManager.default.removeItem(at: outputFile)
    }

    static func readPcm16Mono(_ wavFile: URL) -> [Int16] {
        guard let bytes = try? Data(contentsOf: wavFile), bytes.count > 44 else { return [] }
        var offset = 12
        var dataOffset = 44
        var dataByteLen = bytes.count - 44

        while offset + 8 <= bytes.count {
            let id = String(bytes: bytes[offset..<(offset + 4)], encoding: .ascii) ?? ""
            let chunkSize = Int(bytes.leUInt32(at: offset + 4))
            if id == "data" {
                dataOffset = offset + 8
                dataByteLen = min(chunkSize, bytes.count - dataOffset)
                break
            }
            offset += 8 + chunkSize + (chunkSize & 1)
        }

        guard dataOffset < bytes.count, dataByteLen > 1 else { return [] }
        let sampleCount = dataByteLen / 2
        var pcm = [Int16](repeating: 0, count: sampleCount)
        pcm.withUnsafeMutableBytes { dest in
            bytes.copyBytes(to: dest.bindMemory(to: UInt8.self), from: dataOffset..<(dataOffset + sampleCount * 2))
        }
        return pcm
    }

    private func recordEnvelopePeak(_ normPeak: Float) {
        strideAccumulatorPeak = max(strideAccumulatorPeak, normPeak)
        strideCounter += 1
        if strideCounter >= envelopeStride {
            if envelopeSize >= rawEnvelopePeaks.count {
                let half = envelopeSize / 2
                for i in 0..<half {
                    rawEnvelopePeaks[i] = max(rawEnvelopePeaks[i * 2], rawEnvelopePeaks[i * 2 + 1])
                }
                envelopeSize = half
                envelopeStride *= 2
            }
            rawEnvelopePeaks[envelopeSize] = strideAccumulatorPeak
            envelopeSize += 1
            strideAccumulatorPeak = 0
            strideCounter = 0
        }
    }

    private func flushByteBuffer() {
        guard !ioBuffer.isEmpty else { return }
        try? handle?.write(contentsOf: ioBuffer)
        ioBuffer.removeAll(keepingCapacity: true)
    }

    private func buildDownsampledBars(_ targetBars: Int) -> [Float] {
        guard envelopeSize > 0, targetBars > 0 else { return [] }
        if envelopeSize <= targetBars {
            return (0..<envelopeSize).map { i in
                min(1, max(0.02, (rawEnvelopePeaks[i] * 1000).rounded() / 1000))
            }
        }
        var bars: [Float] = []
        bars.reserveCapacity(targetBars)
        for b in 0..<targetBars {
            let start = (b * envelopeSize) / targetBars
            let end = max(start + 1, ((b + 1) * envelopeSize) / targetBars)
            var peak: Float = 0
            for i in start..<min(end, envelopeSize) {
                if rawEnvelopePeaks[i] > peak { peak = rawEnvelopePeaks[i] }
            }
            bars.append(min(1, max(0.02, (peak * 1000).rounded() / 1000)))
        }
        return bars
    }

    private func writeWavHeader(dataBytes: Int64) throws {
        let byteRate = sampleRate * channels * 2
        let blockAlign = UInt16(channels * 2)
        let riffChunkSize = UInt32(min(36 + dataBytes, Int64(UInt32.max)))
        let subchunk2Size = UInt32(min(dataBytes, Int64(UInt32.max)))

        var header = Data()
        header.append(contentsOf: Array("RIFF".utf8))
        header.append(le32: riffChunkSize)
        header.append(contentsOf: Array("WAVE".utf8))
        header.append(contentsOf: Array("fmt ".utf8))
        header.append(le32: 16)
        header.append(le16: 1)
        header.append(le16: UInt16(channels))
        header.append(le32: UInt32(sampleRate))
        header.append(le32: UInt32(byteRate))
        header.append(le16: blockAlign)
        header.append(le16: 16)
        header.append(contentsOf: Array("data".utf8))
        header.append(le32: subchunk2Size)
        try handle?.write(contentsOf: header)
    }
}

private extension Data {
    func leUInt32(at offset: Int) -> UInt32 {
        UInt32(self[offset])
            | UInt32(self[offset + 1]) << 8
            | UInt32(self[offset + 2]) << 16
            | UInt32(self[offset + 3]) << 24
    }

    mutating func append(le16 value: UInt16) {
        var v = value.littleEndian
        Swift.withUnsafeBytes(of: &v) { append(contentsOf: $0) }
    }

    mutating func append(le32 value: UInt32) {
        var v = value.littleEndian
        Swift.withUnsafeBytes(of: &v) { append(contentsOf: $0) }
    }
}
