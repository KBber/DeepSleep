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

## On-device models

- Silero VAD v5 ships as `DeepSleep/Resources/SileroVAD.mlpackage`, converted from the same v5 weights used by the Android ONNX model.
- Dream-talk transcription uses Apple Speech with `requiresOnDeviceRecognition`.

To rebuild the Core ML package from Silero VAD v5 JIT weights:

```bash
python3 ios/scripts/convert_silero_vad_coreml.py
```

## Privacy

The iOS target does not request network access and does not include analytics or cloud SDKs. Microphone and speech-recognition usage strings are declared in `Info.plist`. Recordings live in the app Documents/`DeepSleep` folder and can be exported from the Files app or as a ZIP report.

## Offline checkout demo

`ios/DeepSleepCheckout/` is a separate SwiftUI companion that sells the same offline demo item as Android: **Night Report Unlock**.

- Apple Pay **look** only. This target does not link PassKit, StoreKit, or any payment SDK.
- Fake confirmation and a receipt stored in `UserDefaults` on the device.
- No network calls, no analytics, no real charges.

Open `ios/DeepSleepCheckout.xcodeproj` on a Mac with Xcode and run the `DeepSleepCheckout` scheme on an iPhone simulator.
