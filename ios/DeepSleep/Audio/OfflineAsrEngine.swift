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

        guard let recognizer = Self.bestRecognizer(), recognizer.isAvailable else {
            return .failure(Self.asrError("当前设备没有可用的离线语音识别模型"))
        }
        guard recognizer.supportsOnDeviceRecognition else {
            return .failure(Self.asrError("当前语言尚未下载设备端识别模型，请在系统设置中启用听写语言"))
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

    private static func bestRecognizer() -> SFSpeechRecognizer? {
        let preferred = [
            Locale(identifier: "zh-CN"),
            Locale.current,
            Locale(identifier: "en-US")
        ]
        for locale in preferred {
            if let recognizer = SFSpeechRecognizer(locale: locale) {
                return recognizer
            }
        }
        return SFSpeechRecognizer()
    }

    private static func asrError(_ message: String) -> NSError {
        NSError(domain: "DeepSleepASR", code: 2, userInfo: [NSLocalizedDescriptionKey: message])
    }
}
