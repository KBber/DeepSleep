import Foundation
import Speech

/// 100% on-device speech-to-text using Apple's Speech framework with `requiresOnDeviceRecognition`.
final class OfflineAsrEngine {
    static func cleanTranscriptText(_ rawText: String) -> String {
        let trimmed = rawText.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
        guard !trimmed.isEmpty else { return "" }
        guard let regex = try? NSRegularExpression(pattern: "(?<=\\p{Han})\\s+(?=\\p{Han})") else {
            return trimmed
        }
        let range = NSRange(trimmed.startIndex..<trimmed.endIndex, in: trimmed)
        return regex.stringByReplacingMatches(in: trimmed, range: range, withTemplate: "")
    }

    func transcribeWav(_ wavFile: URL) async -> Result<String, Error> {
        let status = await withCheckedContinuation { (continuation: CheckedContinuation<SFSpeechRecognizerAuthorizationStatus, Never>) in
            SFSpeechRecognizer.requestAuthorization { continuation.resume(returning: $0) }
        }
        guard status == .authorized else {
            return .failure(Self.asrError("需要语音识别权限才能离线转写梦话"))
        }

        guard let recognizer = Self.bestOnDeviceRecognizer(), recognizer.isAvailable else {
            return .failure(Self.asrError("当前设备没有可用的离线语音识别模型"))
        }

        return await withCheckedContinuation { continuation in
            let request = SFSpeechURLRecognitionRequest(url: wavFile)
            request.requiresOnDeviceRecognition = true
            request.shouldReportPartialResults = false
            request.addsPunctuation = false

            var finished = false
            recognizer.recognitionTask(with: request) { result, error in
                guard !finished else { return }
                if let error {
                    finished = true
                    continuation.resume(returning: .failure(error))
                    return
                }
                guard let result, result.isFinal else { return }
                finished = true
                continuation.resume(returning: .success(Self.cleanTranscriptText(result.bestTranscription.formattedString)))
            }
        }
    }

    /// Prefer the first locale that can recognize entirely on device.
    /// A locale may vend a recognizer before its offline model is installed;
    /// skipping those keeps transcription local instead of failing closed on the first match.
    static func bestOnDeviceRecognizer(
        preferred: [Locale] = [
            Locale(identifier: "zh-CN"),
            Locale.current,
            Locale(identifier: "en-US")
        ]
    ) -> SFSpeechRecognizer? {
        var seen = Set<String>()
        for locale in preferred {
            let key = locale.identifier
            guard seen.insert(key).inserted else { continue }
            guard let recognizer = SFSpeechRecognizer(locale: locale),
                  recognizer.isAvailable,
                  recognizer.supportsOnDeviceRecognition else { continue }
            return recognizer
        }
        return nil
    }

    private static func asrError(_ message: String) -> NSError {
        NSError(domain: "DeepSleepASR", code: 2, userInfo: [NSLocalizedDescriptionKey: message])
    }
}
