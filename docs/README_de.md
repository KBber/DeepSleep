<div align="center">

<img src="assets/banner.jpg" alt="DeepSleep — 100 % Offline Schlafakustik & Schlafreden-Rekorder für Android" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**100 % Offline, datenschutzfreundlicher Schlafreden-Rekorder & Schlafakustik-Begleiter für Android und iOS**

*Angetrieben durch lokales **Silero VAD v5 (ONNX Runtime)**, einen **+24 dB Soft-Limiting-Fernfeld-Vorverstärker** und **lokale Offline-Spracherkennung** — ohne Cloud, ohne Abo, reines OLED-Schwarz.*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=APK%20herunterladen)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![Datenschutz](https://img.shields.io/badge/Datenschutz-100%25%20Offline-34D399?style=for-the-badge&logo=shield&logoColor=white)](#warum-deepsleep)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](../app/build.gradle.kts)

<br />

[English](../README.md) · [简体中文](README_zh-CN.md) · [Русский](README_ru.md) · **Deutsch** · [Français](README_fr.md) · [Español](README_es.md) · [日本語](README_ja.md)

<br />

[📥 **Neueste APK (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ Funktionen](#-hauptfunktionen) &nbsp;•&nbsp; [🧠 Architektur](#-lokale-audio-pipeline) &nbsp;•&nbsp; [🛠️ Selbst kompilieren](#%EF%B8%8F-aus-dem-quellcode-bauen)

</div>

---

## 📱 iOS-Demo

Im Simulator wurde simulierte Nachtsprache ins Mikrofon gespielt. Die App schnitt Clips, öffnete den Akustikbericht und spielte die Aufnahme ab. Die Vorschau unten startet von selbst. Die [MP4-Demo](assets/ios-demo.mp4) ist die vollständige Aufnahme mit Ton.

<p align="center">
  <img src="assets/ios-demo.gif" alt="DeepSleep iOS-Demo" width="280" />
</p>

## 📱 Android-Demo

Im Android-Emulator wurde simulierte Nachtsprache ins Mikrofon gespielt. Die empfohlene Nachttisch-Voreinstellung bleibt bei **+14 dB**. Zwei Schlafsprech-Sätze werden auf dem Telefon geschnitten, offline transkribiert und im Akustikbericht abgespielt.

<p align="center">
  <img src="assets/android-demo.gif" alt="DeepSleep Android-App: Messung am Bett, Offline-Transkript und Wiedergabe" width="320" />
</p>

<p align="center"><a href="assets/android-demo.mp4">MP4-Demo ansehen</a></p>
---

## 🛡️ Warum DeepSleep?

Das Schlafzimmer ist Ihr persönlichster Rückzugsort. Viele Schlaf-Apps verlangen Cloud-Konten, teure Abonnements und laden nächtliche Audioaufnahmen auf fremde Server hoch. **DeepSleep fordert nicht einmal die Berechtigung `INTERNET` an** — jede KI-Analyse, WAV-Aufnahme und Transkription verbleibt strikt auf Ihrem Smartphone (DSGVO-freundlich durch Design).

| Eigenschaft | 🌙 **DeepSleep** | Typische Cloud-Schlaf-Apps |
| :--- | :---: | :---: |
| **100 % Offline (keine Internet-Berechtigung)** | ✅ Auf Betriebssystem-Ebene garantiert | ❌ Cloud-Sync & Benutzerkonto nötig |
| **On-Device Neural VAD (Silero VAD v5)** | ✅ Filtert Stille & Grundrauschen | ⚠️ Oft nur simpler Lautstärke-Schwellwert |
| **2,5 s Ring-Vorlaufpuffer (Zero-Allocation)** | ✅ Schneidet nie das erste Wort ab | ❌ Häufig abgehackter Satzanfang |
| **Fernfeld-Vorverstärker (+24 dB Soft-Limiter)** | ✅ Klarer Empfang vom Nachttisch (50–100 cm) | ⚠️ Zu leise ohne Nähe zum Kissen |
| **Lokale Offline-Transkription (Vosk)** | ✅ Ohne API-Schlüssel oder Cloud | ❌ Kostenpflichtige Cloud-Transkription |
| **Abo / Werbung / Tracking** | ✅ **Kostenlos & Open Source** | ❌ Monatliche Abo-Paywalls |

---

## ✨ Hauptfunktionen

- **🎙️ Fernfeld-Mikrofonverstärkung & Silero VAD v5**: Nutzt `AudioSource.MIC` statt aggressiv gedämpftem Nahfeld-Beamforming, kombiniert mit einem **digitalen Vorverstärker (0 bis +24 dB / bis zu 16×)** und sanftem `tanh`-Limiter.
- **⏱️ 2,5-Sekunden-Vorlaufpuffer & Hysterese**: Speichert automatisch die 2,5 Sekunden vor dem Auslösen; 160 ms Entprellzeit filtern Rascheln heraus, 2 s Nachlauf sichern natürliche Satzenden.
- **📊 Nächtlicher Schlafakustik-Bericht**: Ringförmiger **Schlafruhe-Score (0–100)**, 5-Minuten-Energieverlauf mit Ereignismarkierungen, interaktiver Wellenform-Player, Favoriten und **Ein-Klick-ZIP-Export** der gesamten Nacht.
- **🌑 OLED-Schwarz & Burn-in-Schutz**: Minimalistisches `#000000`-Design, Nachttischuhr mit 2 % Helligkeit und Lissajous-Pixelverschiebung sowie volle **Android 14/15 Foreground-Service-Unterstützung**.

---

## 🧠 Lokale Audio-Pipeline

```mermaid
flowchart LR
    A["🎙️ Fernfeld-MIC<br/>16 kHz · Mono · PCM16"] --> B["⚡ Soft-Limiter Preamp<br/>0 bis +24 dB (tanh)"]
    B --> C["🔄 2,5 s Ringpuffer<br/>40.000 Samples"]
    B --> D["🧠 Silero VAD v5<br/>ONNX · 32 ms + 64 Kontext"]
    D --> E{"🔀 Hysterese-Automat<br/>IDLE → CANDIDATE → RECORDING"}
    C -. "Vorlauf bei Auslösung" .-> E
    E --> F["💾 RIFF WAV + Wellenform<br/>+ 5-Min-Zeitachse"]
    F --> G["🗣️ Lokale Vosk-Queue<br/>RAM-Freigabe im Leerlauf"]
    G --> H["📊 Akustik-Bericht<br/>Score · Zeitachse · ZIP"]
```

---

## 📥 Schnellstart

1. Laden Sie `DeepSleep-v1.1.0-arm64-v8a.apk` über [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest) herunter und installieren Sie die App.
2. Aktivieren Sie die **Akku-Optimierungs-Ausnahme** oben auf dem Startbildschirm für unterbrechungsfreies nächtliches Monitoring.
3. Wählen Sie das passende Distanz-Preset: **Am Kissen (+6 dB)**, **Nachttisch (+14 dB, empfohlen)** oder **Maximales Fernfeld (+20 dB)**.
4. Ladekabel anschließen, Smartphone 50–100 cm entfernt ablegen, Überwachung starten und Bildschirm ausschalten oder die **OLED-Uhr** öffnen.

---

## 🛠️ Aus dem Quellcode bauen

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep
./gradlew testDebugUnitTest
./gradlew assembleRelease

# iOS 17+ / Xcode 16+
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

> Herunterladbare Offline-Sprachpakete (inkl. Deutsch `vosk-model-small-de`) direkt in der App stehen auf der Roadmap. Wenn Ihnen **DeepSleep** gefällt, freuen wir uns über einen **⭐ Star**!
