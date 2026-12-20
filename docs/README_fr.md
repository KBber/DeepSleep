<div align="center">

<img src="assets/banner.jpg" alt="DeepSleep — Enregistreur de somniloquie et acoustique du sommeil 100 % hors ligne pour Android" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**Enregistreur de somniloquie & compagnon d'acoustique du sommeil 100 % hors ligne pour Android et iOS**

*Propulsé en local par **Silero VAD v5 (ONNX Runtime)**, un **préampli numérique champ lointain +24 dB à limiteur doux** et une **transcription vocale hors ligne** — zéro cloud, zéro abonnement, noir pur OLED.*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=T%C3%A9l%C3%A9charger%20APK)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![Vie privée](https://img.shields.io/badge/Vie%20priv%C3%A9e-100%25%20Hors%20ligne-34D399?style=for-the-badge&logo=shield&logoColor=white)](#pourquoi-deepsleep)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](../app/build.gradle.kts)

<br />

[English](../README.md) · [简体中文](README_zh-CN.md) · [Русский](README_ru.md) · [Deutsch](README_de.md) · **Français** · [Español](README_es.md) · [日本語](README_ja.md)

<br />

[📥 **Télécharger l'APK (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ Fonctionnalités](#-fonctionnalités-clés) &nbsp;•&nbsp; [🧠 Architecture](#-pipeline-audio-local) &nbsp;•&nbsp; [🛠️ Compiler](#%EF%B8%8F-compiler-depuis-les-sources)

</div>

---

## 📱 Démo iOS

Sur le simulateur, une parole de chevet simulée a été envoyée au micro. L'app a découpé les extraits, ouvert le rapport acoustique et relu l'enregistrement. L'aperçu ci-dessous démarre tout seul. La [démo MP4](assets/ios-demo.mp4) est l'enregistrement complet avec le son.

<p align="center">
  <img src="assets/ios-demo.gif" alt="Démo iOS DeepSleep" width="280" />
</p>

## 📱 Démo Android

Sur l'émulateur Android, une parole de chevet simulée a été envoyée au micro. Le préréglage recommandé de table de nuit reste à **+14 dB**. Deux phrases de somniloquie sont découpées sur le téléphone, transcrites hors ligne, puis relues depuis le rapport acoustique.

<p align="center">
  <img src="assets/android-demo.gif" alt="Application Android DeepSleep : surveillance au chevet, transcription hors ligne et lecture" width="320" />
</p>

<p align="center"><a href="assets/android-demo.mp4">Voir la démo MP4</a></p>
---

## 🛡️ Pourquoi DeepSleep ?

Votre chambre est votre espace le plus intime. La plupart des applications de suivi du sommeil exigent un compte cloud, un abonnement mensuel et transfèrent vos enregistrements nocturnes vers des serveurs distants. **DeepSleep ne demande même pas la permission `INTERNET`** — chaque inférence IA, extrait WAV et transcription reste strictement sur votre téléphone (conforme RGPD par conception).

| Critère | 🌙 **DeepSleep** | Applications cloud classiques |
| :--- | :---: | :---: |
| **100 % hors ligne (aucune permission Internet)** | ✅ Garanti au niveau du système | ❌ Compte & synchronisation cloud |
| **VAD neuronal embarqué (Silero VAD v5)** | ✅ Filtre le silence et le bruit de fond | ⚠️ Simple seuil de volume |
| **Pré-tampon circulaire de 2,5 s** | ✅ Ne coupe jamais le premier mot | ❌ Début de phrase souvent tronqué |
| **Préampli champ lointain (+24 dB)** | ✅ Capture claire à 50–100 cm (table de nuit) | ⚠️ Captation faible à distance |
| **Transcription hors ligne (Vosk)** | ✅ Sans clé API ni serveur externe | ❌ Transcription cloud payante |
| **Abonnement / Publicité / Pistage** | ✅ **Gratuit & Open Source** | ❌ Abonnement mensuel |

---

## ✨ Fonctionnalités clés

- **🎙️ Préampli champ lointain & Silero VAD v5** : capture omnidirectionnelle `AudioSource.MIC` + préampli numérique (`0` à `+24 dB`, jusqu'à **16×**) avec limiteur doux `tanh` anti-saturation, couplé au modèle Silero VAD v5 sur trames de 32 ms (16 kHz).
- **⏱️ Pré-tampon 2,5 s & hystérésis** : capture automatiquement les 2,5 secondes précédant la détection vocale ; anti-rebond rapide de 160 ms et maintien de fin de phrase de 2 s.
- **📊 Rapport acoustique & chronologie nocturne** : jauge circulaire de **Score de Calme (0–100)**, courbe énergétique par tranches de 5 min, lecteur de forme d'onde interactif, favoris et **export ZIP complet de la nuit**.
- **🌑 Noir pur OLED & anti-marquage** : interface minimaliste `#000000`, horloge de chevet à 2 % de luminosité avec décalage continu de pixels Lissajous, et service premier plan **Android 14 / 15**.

---

## 📥 Démarrage rapide

1. Téléchargez et installez `DeepSleep-v1.1.0-arm64-v8a.apk` sur [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest).
2. Activez l'**exemption d'optimisation de la batterie** en haut de l'écran d'accueil.
3. Sélectionnez votre distance : **Près de l'oreiller (+6 dB)**, **Table de nuit (+14 dB, recommandé)** ou **Champ très lointain (+20 dB)**.
4. Branchez le chargeur, posez le téléphone à 50–100 cm et lancez la surveillance nocturne.

---

## 🛠️ Compiler depuis les sources

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep
./gradlew testDebugUnitTest
./gradlew assembleRelease

# iOS 17+ / Xcode 16+
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

> Les packs de modèles vocaux hors ligne téléchargeables dans l'application (incluant le français `vosk-model-small-fr`) sont prévus dans la feuille de route. N'hésitez pas à soutenir le projet avec une **⭐ Star** !
