# AGENTS.md

Instructions for AI coding agents working on **DeepSleep** (`com.deepsleep.recorder`), an offline-first Android (Kotlin 2.0 + Jetpack Compose) bedside sleep-talk recorder and acoustic report app.

## Project Overview

- **App module**: `app/src/main/java/com/deepsleep/recorder/`
  - `audio/` — Real-time 16 kHz Mono PCM16 capture (`AudioCaptureManager`), soft-clipping far-field preamp (`AudioGainProcessor`), 2.5s circular pre-buffer (`RingAudioBuffer`), Silero VAD v5 ONNX wrapper (`SileroVadEngine`), dual-threshold hysteresis slicer (`SpeechSegmenter`), WAV writer + envelope extractor (`WavFileWriter`), and Vosk offline ASR (`OfflineAsrEngine`, `OfflineAsrCoordinator`).
  - `service/` — Android 14/15 `FOREGROUND_SERVICE_MICROPHONE` + `PARTIAL_WAKE_LOCK` orchestrator (`SleepMonitorService`).
  - `data/` — Atomic `session.json` repository, quietness scoring, and ZIP report export (`SessionModels.kt`, `RecordingRepository.kt`).
  - `ui/` — Pure-black `#000000` OLED Compose screens (`MonitorScreen`, `RecordingsScreen`, `OledClockOverlay`, `MainViewModel`, `theme/Theme.kt`).
- **Tests**: `app/src/test/java/com/deepsleep/recorder/audio/AudioPipelineTest.kt`
- **Bundled models**: `app/src/main/assets/models/silero_vad.onnx` (committed) and `vosk-model-small-cn.zip` (fetched in CI; kept out of git history).
- **Docs**: `README.md` (English) and `docs/README_*.md` (zh-CN, ru, de, fr, es, ja).
- **Promo Video**: `promo-video/` (Remotion + TypeScript 1080p nocturnal promotional video project).

## Build & Test Commands

Requires **JDK 17 or 21** and **Android SDK 35** (`minSdk = 26`, `targetSdk = 35`).

```bash
# Run all JVM unit tests (always run before committing audio/data changes)
./gradlew testDebugUnitTest

# Run a single unit test class
./gradlew testDebugUnitTest --tests "com.deepsleep.recorder.audio.AudioPipelineTest"

# Assemble debug APK
./gradlew assembleDebug

# Assemble signed arm64-v8a & universal Release APKs
./gradlew assembleRelease
```

## Non-Negotiable Architecture & Privacy Invariants

1. **100% Offline Privacy**: Never add `android.permission.INTERNET` or any analytics/telemetry/cloud SDK to `AndroidManifest.xml` or `app/build.gradle.kts`.
2. **Silero VAD v5 Tensor Contract**: Maintain `16000 Hz`, `512`-sample frames (`32 ms`), `64`-sample prepended context (`float32[1, 576]`), `state` (`float32[2, 1, 128]`), and periodic hidden-state reset during prolonged silence to prevent overnight FP drift.
3. **Zero-Allocation Hot Loop**: Avoid per-frame heap allocations inside `SleepMonitorService.processAudioFrame`, `AudioGainProcessor.applyGain`, and `RingAudioBuffer.write` (runs ~31.25 times/sec for 8+ hours overnight).
4. **Far-Field Bedside Sensitivity**: Keep `MediaRecorder.AudioSource.MIC` as the primary audio source and apply `AudioGainProcessor` (soft-knee `tanh` limiter) before VAD and WAV writing.
5. **Android 14/15 Keep-Alive**: `SleepMonitorService` must call `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_MICROPHONE` immediately and release `WakeLock`, `AudioRecord`, and `OrtSession` cleanly on stop/destroy.
6. **Pure-Black OLED UI**: Preserve `#000000` backgrounds and low-luminance night tokens in `ui/theme/Theme.kt`; never introduce bright white surfaces.

## Files Not to Commit or Modify

- Do not commit `local.properties`, `*.apk`, `dist/`, `build/`, `.gradle/`, or multi-dozen-MB Vosk `.zip` model archives into git history.
- Keep `AGENTS.md` concise and update it whenever build commands, module boundaries, or audio pipeline invariants change.



离线睡眠录音 · Android sleep recorder

- 入口 `gradlew.bat`。Windows 运行 `tools\start.cmd`，用 Windows Gradle Wrapper 测试并构建调试包。
- 验收要求为以下内容。执行调试单元测试与构建，真机验证录音权限和本地存储。
- 新文档放 docs/，开发工具放 tools/。保留既有路径与上游署名。禁止提交凭据、个人数据、虚拟环境和构建产物。

## 版本与交接

1. 核对 origin、工作树和 HEAD。先执行 `git fetch origin --prune`，从 `origin/main` 创建独立分支，如 `fix/short-name`。遇到本地改动先停下核对。
2. 使用 Conventional Commits，例如 `fix: handle missing input`。逐文件暂存，检查 `git diff --cached --check` 和内容。运行对应测试并记录命令、结果和未覆盖项。
3. 检查现有 hooks，确认无冲突后执行 `git config --local core.hooksPath .githooks`。只允许同名工作分支快进推送。禁止绕过钩子、强推、删除远端引用及直推默认分支。
4. PR 写明范围、测试、风险和回滚方式。通过检查和人工复核后再合并。发布需单独批准，按 SemVer 区分修复、兼容新增、破坏性变更，仅从已验证的默认分支打不可变 vX.Y.Z 标签。
5. 交接记录负责人、分支、完整 SHA、测试证据、阻塞和下一步。不得把本机路径或私有项目清单提交到公开仓库。
