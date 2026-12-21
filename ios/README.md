# DeepSleep for iOS

Offline-first SwiftUI port of the Android bedside sleep-talk recorder. Audio stays on device: 16 kHz mono capture, +24 dB tanh far-field preamp, 2.5 s pre-buffer, Silero VAD v5, hysteresis slicing, WAV clips, and nightly acoustic reports.

## Requirements

- Xcode 16 or later (CI currently builds with the newest Xcode on the GitHub `macos-15` runner)
- iOS 17.0+
- Optional: [XcodeGen](https://github.com/yonaskolb/XcodeGen) if you edit `project.yml`

## Build & test

```bash
# From the repository root
xcodebuild \
  -project ios/DeepSleep.xcodeproj \
  -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  test

# Open in Xcode
open ios/DeepSleep.xcodeproj
```

Overnight monitoring uses the `audio` background mode. Keep DeepSleep running in the background; force-quitting from the app switcher stops the microphone.

## Demo

The Simulator walkthrough plays simulated bedside speech into the microphone, then shows clip slicing, the acoustic report, and playback. Start and stop stay pinned above the tab bar so the gain controls remain reachable. The preview below plays on its own. The [MP4 demo](../docs/assets/ios-demo.mp4) is the full recording with sound.

<p align="center">
  <img src="../docs/assets/ios-demo.gif" alt="DeepSleep iOS demo preview" width="280" />
</p>

## On-device models

- Silero VAD v5 ships as `DeepSleep/Resources/SileroVAD.mlpackage`, converted from the same v5 weights used by the Android ONNX model.
- Dream-talk transcription uses Apple Speech with `requiresOnDeviceRecognition`.

To rebuild the Core ML package from Silero VAD v5 JIT weights:

```bash
python3 ios/scripts/convert_silero_vad_coreml.py
```

## Privacy

The iOS target does not request network access and does not include analytics or cloud SDKs. Microphone and speech-recognition usage strings are declared in `Info.plist`. Recordings live in the app Documents/`DeepSleep` folder and can be exported from the Files app or as a ZIP report.
