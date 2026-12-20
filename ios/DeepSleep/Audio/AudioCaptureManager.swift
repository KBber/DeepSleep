import AVFoundation
import Foundation

/// 16 kHz mono PCM16 capture that emits exact 512-sample frames for Silero VAD v5.
/// AVAudioEngine setup runs on the main thread; converted frames are delivered on `processQueue`.
final class AudioCaptureManager {
    private let sampleRate: Double
    private let frameSamples: Int
    private let engine = AVAudioEngine()
    private let processQueue = DispatchQueue(label: "com.deepsleep.recorder.capture")
    private var converter: AVAudioConverter?
    private var pending = [Int16]()
    private var frameBuf: [Int16]
    private var running = false

    var isCapturing: Bool { running }

    init(sampleRate: Int = 16_000, frameSamples: Int = 512) {
        self.sampleRate = Double(sampleRate)
        self.frameSamples = frameSamples
        self.frameBuf = [Int16](repeating: 0, count: frameSamples)
        pending.reserveCapacity(frameSamples * 8)
    }

    func start(onError: @escaping (String) -> Void, onFrame: @escaping ([Int16]) -> Void) {
        runOnMain {
            self.startOnMain(onError: onError, onFrame: onFrame)
        }
    }

    func stop() {
        runOnMain {
            self.stopOnMain()
        }
    }

    private func startOnMain(onError: @escaping (String) -> Void, onFrame: @escaping ([Int16]) -> Void) {
        guard !running else { return }

        do {
            let session = AVAudioSession.sharedInstance()
            // allowBluetooth and allowBluetoothHFP share raw value 0x4.
            // Xcode 16 / iOS 18.5 SDK only exposes allowBluetooth; newer SDKs rename it.
            try session.setCategory(
                .playAndRecord,
                mode: .measurement,
                options: [.defaultToSpeaker, AVAudioSession.CategoryOptions(rawValue: 0x4)]
            )
            try session.setPreferredSampleRate(sampleRate)
            try session.setPreferredIOBufferDuration(0.032)
            try session.setActive(true, options: [])
        } catch {
            onError("无法激活麦克风会话：\(error.localizedDescription)")
            return
        }

        let input = engine.inputNode
        let hwFormat = input.inputFormat(forBus: 0)
        let tapFormat = hwFormat.sampleRate > 0 ? hwFormat : input.outputFormat(forBus: 0)
        guard tapFormat.sampleRate > 0, tapFormat.channelCount > 0 else {
            onError("设备不支持麦克风采集")
            return
        }

        guard let targetFormat = AVAudioFormat(
            commonFormat: .pcmFormatInt16,
            sampleRate: sampleRate,
            channels: 1,
            interleaved: true
        ) else {
            onError("无法创建 16kHz 单声道 PCM16 格式")
            return
        }

        converter = AVAudioConverter(from: tapFormat, to: targetFormat)
        pending.removeAll(keepingCapacity: true)

        input.removeTap(onBus: 0)
        input.installTap(onBus: 0, bufferSize: 1024, format: tapFormat) { [weak self] buffer, _ in
            self?.processQueue.async {
                self?.handle(buffer: buffer, targetFormat: targetFormat, onFrame: onFrame, onError: onError)
            }
        }

        do {
            engine.prepare()
            try engine.start()
            running = true
        } catch {
            input.removeTap(onBus: 0)
            onError("麦克风启动失败，可能正被系统电话或其他录音应用占用")
        }
    }

    private func stopOnMain() {
        let wasRunning = running
        running = false
        if wasRunning {
            engine.inputNode.removeTap(onBus: 0)
            if engine.isRunning {
                engine.stop()
            }
        }
        processQueue.sync {
            pending.removeAll(keepingCapacity: true)
        }
        if wasRunning {
            try? AVAudioSession.sharedInstance().setActive(false, options: [.notifyOthersOnDeactivation])
        }
    }

    private func handle(
        buffer: AVAudioPCMBuffer,
        targetFormat: AVAudioFormat,
        onFrame: @escaping ([Int16]) -> Void,
        onError: @escaping (String) -> Void
    ) {
        guard running, let converter else { return }

        let ratio = targetFormat.sampleRate / buffer.format.sampleRate
        let capacity = AVAudioFrameCount(Double(buffer.frameLength) * ratio) + 32
        guard let converted = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: capacity) else { return }

        var consumed = false
        var convError: NSError?
        let status = converter.convert(to: converted, error: &convError) { _, outStatus in
            if consumed {
                outStatus.pointee = .noDataNow
                return nil
            }
            consumed = true
            outStatus.pointee = .haveData
            return buffer
        }

        if status == .error {
            onError("音频转换失败：\(convError?.localizedDescription ?? "unknown")")
            return
        }

        guard let channel = converted.int16ChannelData?[0] else { return }
        let count = Int(converted.frameLength)
        pending.append(contentsOf: UnsafeBufferPointer(start: channel, count: count))

        while pending.count >= frameSamples {
            for i in 0..<frameSamples {
                frameBuf[i] = pending[i]
            }
            pending.removeFirst(frameSamples)
            onFrame(frameBuf)
        }
    }

    private func runOnMain(_ work: () -> Void) {
        if Thread.isMainThread {
            work()
        } else {
            DispatchQueue.main.sync(execute: work)
        }
    }
}
