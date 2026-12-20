<div align="center">

<img src="docs/assets/banner.jpg" alt="DeepSleep — Intelligent Offline Sleep Acoustics for Android" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**100% Offline, Privacy-First Bedside Sleep-Talk Recorder & Acoustic Health Companion for Android and iOS**

*Powered by on-device **Silero VAD v5**, a **+24 dB soft-limiting far-field preamp**, and **local offline speech-to-text** — zero cloud uploads, zero subscriptions, pure OLED black.*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=Download%20APK)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![iOS](https://img.shields.io/badge/iOS-17%2B-111827?style=for-the-badge&logo=apple&logoColor=white)](ios/README.md)
[![Privacy](https://img.shields.io/badge/Privacy-100%25%20Offline-34D399?style=for-the-badge&logo=shield&logoColor=white)](#why-deepsleep)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![CI](https://img.shields.io/github/actions/workflow/status/KBber/DeepSleep/build-apk.yml?style=for-the-badge&label=CI%20Build)](https://github.com/KBber/DeepSleep/actions)

<br />

**English** · [简体中文](docs/README_zh-CN.md) · [Русский](docs/README_ru.md) · [Deutsch](docs/README_de.md) · [Français](docs/README_fr.md) · [Español](docs/README_es.md) · [日本語](docs/README_ja.md)

</div>

---

## 📱 iOS Demo

This walkthrough was recorded on the iOS Simulator. Simulated bedside speech was played into the microphone: DeepSleep started overnight monitoring, sliced three dream-talk clips, opened the acoustic report, and played the first clip back.

<p align="center">
  <a href="docs/assets/ios-demo.mp4">
    <img src="docs/assets/ios-demo-poster.jpg" alt="DeepSleep iOS demo: simulated speech captured during overnight monitoring" width="280" />
  </a>
</p>

<p align="center">
  <video src="docs/assets/ios-demo.mp4" controls poster="docs/assets/ios-demo-poster.jpg" width="280"></video>
</p>

<p align="center">
  <a href="docs/assets/ios-demo.mp4"><strong>Watch the iOS demo video</strong></a>
</p>

The demo shows the monitor screen with the start and stop controls pinned above the tab bar, the far-field preset, live VAD slicing, the nightly report, clip playback, and the OLED clock. On-device transcription runs when the device has an offline speech model installed.

<div align="center">

<br />

[📥 **Download Latest APK (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ Features](#-key-features) &nbsp;•&nbsp; [🧠 Architecture](#-on-device-audio-pipeline) &nbsp;•&nbsp; [🛠️ Build Guide](#%EF%B8%8F-build-from-source)

</div>

---

## 📱 Android Demo

Recorded on the Android emulator. Simulated bedside speech was played into the microphone. The recommended nightstand preset stays at **+14 dB**. Two sleep-talk phrases are sliced on the phone, transcribed offline, and played back from the acoustic report.

<p align="center">
  <img src="docs/assets/android-demo.gif" alt="DeepSleep Android app: bedside monitoring, offline transcripts, and clip playback" width="320" />
</p>

<p align="center"><a href="docs/assets/android-demo.mp4">Watch the MP4 demo</a></p>

---

## 🛡️ Why DeepSleep?

Your bedroom is your most private space. Most sleep-tracking apps require cloud accounts, charge recurring monthly fees, and stream overnight bedroom audio to remote servers. **DeepSleep never even requests `INTERNET` permission** — every neural inference, audio clip, and transcript stays strictly on your phone.

| Capability | 🌙 **DeepSleep** | Typical Cloud Sleep Trackers |
| :--- | :---: | :---: |
| **100% Offline (No Internet Permission)** | ✅ Guaranteed at OS level | ❌ Requires cloud sync & login |
| **On-Device Neural VAD (Silero VAD v5)** | ✅ Filters silence & ambient hum | ⚠️ Often simple volume threshold |
| **Android + iOS clients** | ✅ Same overnight pipeline on both platforms | ❌ Often a single-store companion app |
| **2.5s Zero-Allocation Ring Pre-Buffer** | ✅ Never cuts off the first word | ❌ Frequently clips start of speech |
| **Far-Field Digital Preamp (+24 dB Soft Limiter)** | ✅ Clear pickup from 50–100 cm away | ⚠️ Weak pickup unless near pillow |
| **Local Offline Speech-to-Text** | ✅ Built-in Vosk engine (no API keys) | ❌ Paid cloud transcription |
| **Subscription / Ads / Tracking** | ✅ **Free & Open Source forever** | ❌ $5–$12 / month paywalls |

---

## ✨ Key Features

<table>
<tr>
<td width="50%" valign="top">

### 🎙️ Far-Field Preamp & Silero VAD v5
- **Far-field `AudioSource.MIC`** avoids aggressive near-field phone beamforming.
- **Soft-clipping digital preamp** (`0` to `+24 dB`, up to **16× gain**) with smooth `tanh` limiting boosts quiet bedside whispers without harsh distortion.
- **Silero VAD v5** runs locally on 32 ms frames (`512` samples @ 16 kHz) with a 64-sample context window and periodic silence drift reset. Android uses ONNX Runtime; iOS uses a Core ML conversion of the same v5 weights.

</td>
<td width="50%" valign="top">

### ⏱️ 2.5s Pre-Buffer & Hysteresis Slicing
- Continuous **2.5-second circular PCM16 buffer** captures the exact beginning of every sleep-talk utterance before VAD triggers.
- **Dual-threshold hysteresis state machine** with 160 ms debounce rejects brief blanket rustles while naturally preserving 2-second trailing pauses.
- Automatic acoustic tagging: *Dream Talk*, *Whisper*, *Snore/Breath*, *Night Noise*.

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 📊 Sleep Acoustic Report & Timeline
- **0–100 Sleep Quietness Score** rendered in a circular OLED gauge from ambient dBFS floor, event frequency, and vocal duration.
- **Nightly Acoustic Timeline** plotting 5-minute energy contours and color-coded speech event spikes.
- Interactive **tap-to-seek waveform player**, favorites filtering, single-clip WAV sharing, and **one-tap full-night ZIP export** (report + JSON + WAVs).

</td>
<td width="50%" valign="top">

### 🌑 Pure-Black OLED UI & Keep-Alive
- **Nocturnal Minimalism** `#000000` OLED design protects dark adaptation at bedtime.
- **Burn-in-Safe Bedside Clock** at 2% luminance with continuous Lissajous pixel shifting (double-tap or long-press to exit).
- Full **Android 14 / 15 `FOREGROUND_SERVICE_MICROPHONE`** + `PARTIAL_WAKE_LOCK` + one-tap battery optimization exemption.
- **iOS overnight capture** via the `audio` background mode, with on-device Speech transcription (`requiresOnDeviceRecognition`).

</td>
</tr>
</table>

---

## 🧠 On-Device Audio Pipeline

```mermaid
flowchart LR
    A["🎙️ Far-Field MIC<br/>16kHz · Mono · PCM16"] --> B["⚡ Soft-Clipping Preamp<br/>0 to +24 dB (tanh limiter)"]
    B --> C["🔄 2.5s Ring Buffer<br/>40,000 samples"]
    B --> D["🧠 Silero VAD v5<br/>ONNX / Core ML · 32ms frame + 64 ctx"]
    D --> E{"🔀 Hysteresis State Machine<br/>IDLE → CANDIDATE → RECORDING"}
    C -. "Pre-roll flush on trigger" .-> E
    E --> F["💾 RIFF WAV + Waveform Bars<br/>+ 5-min Timeline Bucket"]
    F --> G["🗣️ Offline ASR Queue<br/>Vosk on Android · on-device Speech on iOS"]
    G --> H["📊 Sleep Acoustic Report<br/>Score · Timeline · ZIP Export"]
```

---

## 📥 Quick Start (Android)

1. **Download & Install** the signed APK from [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest) (`DeepSleep-v1.1.0-arm64-v8a.apk` for modern 64-bit Android 8.0–15 phones).
2. **Enable Keep-Alive**: Tap **"Battery Optimization Exemption"** at the top of the home screen so Android does not suspend overnight monitoring.
   > *Tip for Xiaomi HyperOS / MIUI, OPPO ColorOS, vivo OriginOS, and Huawei HarmonyOS: also lock DeepSleep in the Recent Apps switcher and set Battery Saver to "No restrictions".*
3. **Choose Your Distance Preset**: Pick **Near Pillow (+6 dB)**, **Nightstand Far-Field (+14 dB, Recommended)**, or **Ultra Far-Field (+20 dB)** — or fine-tune gain & sensitivity live.
4. **Sleep Tight**: Plug in your charger, place your phone 50–100 cm away, tap **Start Overnight Monitoring**, and either turn off the screen or open the **Dim OLED Clock**.

### Local Storage & ADB Export
All recordings are stored in app-scoped external storage (no `READ/WRITE_EXTERNAL_STORAGE` needed):

```bash
adb pull /sdcard/Android/data/com.deepsleep.recorder/files/Music/DeepSleep/ ./DeepSleepBackup/
```

---

## 🛠️ Build from Source

### Android
- **JDK 17 / 21** & **Android SDK 35** (`minSdk = 26`, `targetSdk = 35`)
- Optional offline ASR model (`vosk-model-small-cn-0.22.zip` or any [Vosk small model](https://alphacephei.com/vosk/models) in your preferred language — English, Russian, German, French, Spanish, Japanese, etc.) placed at `app/src/main/assets/models/vosk-model-small-cn.zip`.

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep

# Run JVM unit tests (RingAudioBuffer, WavFileWriter, SpeechSegmenter, AudioGainProcessor)
./gradlew testDebugUnitTest

# Build signed arm64-v8a & universal Release APKs
./gradlew assembleRelease
```

### iOS
- **Xcode 16+** and **iOS 17+**
- Open `ios/DeepSleep.xcodeproj`, or see [`ios/README.md`](ios/README.md)

```bash
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

On iPhone, grant microphone access, plug in the charger, and leave DeepSleep running in the background. Force-quitting the app from the switcher stops overnight capture.

---

## 🗺️ Roadmap & Contributions

- [x] End-to-end 16 kHz capture, Silero VAD v5 ONNX engine, 2.5s pre-buffer, and WAV slicing
- [x] Far-field soft-limiting digital preamp (`+24 dB`) & Nocturnal Minimalism OLED UI
- [x] Built-in offline Vosk ASR transcription & nightly sleep acoustic report with ZIP export
- [x] Native iOS adaptation with Core ML Silero VAD v5, on-device Speech transcription, and the same OLED overnight UI
- [ ] In-app downloadable multi-language offline ASR packs (EN / RU / DE / FR / ES / JA)
- [ ] Wear OS / smartwatch sleep-stage correlation companion
- [ ] Optional gentle acoustic snoring analytics & trend charts across weeks

Contributions, translations, and acoustic tuning feedback are warmly welcome! If **DeepSleep** helps you understand your sleep privately, please consider giving this repository a **⭐ Star**.
