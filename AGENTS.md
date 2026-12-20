# AGENTS.md

Instructions for AI coding agents working on **DeepSleep** (`com.deepsleep.recorder`), an offline-first bedside sleep-talk recorder and acoustic report app for Android (Kotlin 2.0 + Jetpack Compose) and iOS (SwiftUI).

## Project Overview

- **Android app module**: `app/src/main/java/com/deepsleep/recorder/`
  - `audio/` — Real-time 16 kHz Mono PCM16 capture (`AudioCaptureManager`), soft-clipping far-field preamp (`AudioGainProcessor`), 2.5s circular pre-buffer (`RingAudioBuffer`), Silero VAD v5 ONNX wrapper (`SileroVadEngine`), dual-threshold hysteresis slicer (`SpeechSegmenter`), WAV writer + envelope extractor (`WavFileWriter`), and Vosk offline ASR (`OfflineAsrEngine`, `OfflineAsrCoordinator`).
  - `service/` — Android 14/15 `FOREGROUND_SERVICE_MICROPHONE` + `PARTIAL_WAKE_LOCK` orchestrator (`SleepMonitorService`).
  - `data/` — Atomic `session.json` repository, quietness scoring, and ZIP report export (`SessionModels.kt`, `RecordingRepository.kt`).
  - `checkout/` — Offline demo express checkout (`CheckoutController`, on-device receipt store). Google Pay-style sheet only; no payment SDK.
  - `ui/` — Pure-black `#000000` OLED Compose screens (`MonitorScreen`, `RecordingsScreen`, `CheckoutScreen`, `OledClockOverlay`, `MainViewModel`, `theme/Theme.kt`).
- **iOS app**: `ios/` (XcodeGen `project.yml`, SwiftUI, iOS 17+)
  - `DeepSleep/Audio/` — Same 16 kHz / 512-sample pipeline. `AVAudioEngine` capture must start on the main thread. Silero VAD v5 runs through Core ML (`SileroVadEngine`). ASR uses Apple Speech with `requiresOnDeviceRecognition`.
  - `DeepSleep/Monitor/` — Overnight orchestrator (`SleepMonitorController`) using `UIBackgroundModes=audio`.
  - `DeepSleep/Data/` — Atomic `session.json` store under Documents/`DeepSleep`, quietness scoring, ZIP export.
  - `DeepSleep/UI/` — Pure-black OLED SwiftUI screens matching the Android monitor, reports, and clock overlay.
- **Tests**: `app/src/test/java/com/deepsleep/recorder/audio/AudioPipelineTest.kt`, `app/src/test/java/com/deepsleep/recorder/checkout/CheckoutControllerTest.kt`, and `ios/DeepSleepTests/AudioPipelineTests.swift`
- **Companion demos**: `ios/DeepSleepCheckout/` (SwiftUI, Apple Pay look) and `windows/DeepSleepCheckout/` (WinUI 3 card sheet). Same demo item, fake confirmation, and on-device receipt. Windows card fields are validated locally in `DemoCardValidator`; `windows/DeepSleepCheckout.Logic` rehearses that state machine without WinUI.
- **Bundled models**: `app/src/main/assets/models/silero_vad.onnx` and `ios/DeepSleep/Resources/SileroVAD.mlpackage` (committed). Android `vosk-model-small-cn.zip` is fetched in CI and kept out of git history.
- **Docs**: `README.md` (English), `docs/README_*.md` (zh-CN, ru, de, fr, es, ja), and `ios/README.md`.
- **Promo Video**: `promo-video/` (Remotion + TypeScript 1080p nocturnal promotional video project).

## Build & Test Commands

Android requires **JDK 17 or 21** and **Android SDK 35** (`minSdk = 26`, `targetSdk = 35`). iOS requires **Xcode 16+** and **iOS 17+**.

```bash
# Run all JVM unit tests (always run before committing audio/data changes)
./gradlew testDebugUnitTest

# Run a single unit test class
./gradlew testDebugUnitTest --tests "com.deepsleep.recorder.audio.AudioPipelineTest"
./gradlew testDebugUnitTest --tests "com.deepsleep.recorder.checkout.CheckoutControllerTest"

# Assemble debug APK
./gradlew assembleDebug

# Assemble signed arm64-v8a & universal Release APKs
./gradlew assembleRelease

# Run iOS unit tests on a simulator
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test

# Regenerate the Xcode project after editing ios/project.yml
cd ios && xcodegen generate
```

## Non-Negotiable Architecture & Privacy Invariants

1. **100% Offline Privacy**: Never add `android.permission.INTERNET` or any analytics/telemetry/cloud SDK to `AndroidManifest.xml` or `app/build.gradle.kts`. The iOS target must likewise avoid network entitlements, analytics, and cloud SDKs.
2. **Silero VAD v5 Tensor Contract**: Maintain `16000 Hz`, `512`-sample frames (`32 ms`), `64`-sample prepended context (`float32[1, 576]`), `state` (`float32[2, 1, 128]`), and periodic hidden-state reset during prolonged silence to prevent overnight FP drift. iOS Core ML I/O names are `audio`, `recurrent_state`, `probability`, and `state_out`.
3. **Zero-Allocation Hot Loop**: Avoid per-frame heap allocations inside `SleepMonitorService.processAudioFrame`, `AudioGainProcessor.applyGain`, and `RingAudioBuffer.write` (runs ~31.25 times/sec for 8+ hours overnight).
4. **Far-Field Bedside Sensitivity**: Keep `MediaRecorder.AudioSource.MIC` as the primary audio source and apply `AudioGainProcessor` (soft-knee `tanh` limiter) before VAD and WAV writing. On iOS, apply the same preamp before VAD and WAV writing.
5. **Keep-Alive**: Android `SleepMonitorService` must call `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MICROPHONE` immediately and release `WakeLock`, `AudioRecord`, and `OrtSession` cleanly on stop/destroy. iOS overnight capture depends on `UIBackgroundModes=audio` and must start/stop `AVAudioEngine` on the main thread.
6. **Pure-Black OLED UI**: Preserve `#000000` backgrounds and low-luminance night tokens in Android `ui/theme/Theme.kt` and iOS `Theme/Theme.swift`; never introduce bright white surfaces.

## Files Not to Commit or Modify

- Do not commit `local.properties`, `*.apk`, `*.ipa`, `dist/`, `build/`, `ios/build/`, `.gradle/`, or multi-dozen-MB Vosk `.zip` model archives into git history.
- Keep `AGENTS.md` concise and update it whenever build commands, module boundaries, or audio pipeline invariants change.
