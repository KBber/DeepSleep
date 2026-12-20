<div align="center">

<img src="assets/banner.jpg" alt="DeepSleep — Grabador de somniloquia y acústica del sueño 100 % sin conexión para Android" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**Grabador de somniloquia y monitor acústico del sueño 100 % sin conexión para Android e iOS**

*Impulsado localmente por **Silero VAD v5 (ONNX Runtime)**, un **preamplificador digital de campo lejano de +24 dB con limitador suave** y **transcripción local sin conexión** — sin nube, sin suscripciones, negro puro OLED.*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=Descargar%20APK)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![Privacidad](https://img.shields.io/badge/Privacidad-100%25%20Sin%20conexi%C3%B3n-34D399?style=for-the-badge&logo=shield&logoColor=white)](#por-qué-deepsleep)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](../app/build.gradle.kts)

<br />

[English](../README.md) · [简体中文](README_zh-CN.md) · [Русский](README_ru.md) · [Deutsch](README_de.md) · [Français](README_fr.md) · **Español** · [日本語](README_ja.md)

<br />

[📥 **Descargar APK (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ Características](#-características-principales) &nbsp;•&nbsp; [🛠️ Compilar](#%EF%B8%8F-compilar-desde-el-código-fuente)

</div>

---

## 📱 Demo de iOS

En el simulador se reprodujo habla simulada junto a la cama. La app cortó los clips, abrió el informe acústico y reprodujo la grabación. La vista previa de abajo empieza sola. La [demo MP4](assets/ios-demo.mp4) es la grabación completa con sonido.

<p align="center">
  <img src="assets/ios-demo.gif" alt="Demo de DeepSleep para iOS" width="280" />
</p>

## 📱 Demo de Android

En el emulador de Android se reprodujo habla simulada junto a la cama. El ajuste recomendado de mesilla se mantiene en **+14 dB**. Dos frases de somniloquia se recortan en el teléfono, se transcriben sin conexión y se reproducen desde el informe acústico.

<p align="center">
  <img src="assets/android-demo.gif" alt="Aplicación Android DeepSleep: monitorización junto a la cama, transcripción sin conexión y reproducción" width="320" />
</p>

<p align="center"><a href="assets/android-demo.mp4">Ver la demo MP4</a></p>
---

## 🛡️ ¿Por qué DeepSleep?

Tu dormitorio es tu espacio más privado. La mayoría de las apps de seguimiento del sueño exigen cuentas en la nube, cuotas mensuales y suben el audio nocturno a servidores externos. **DeepSleep ni siquiera solicita el permiso `INTERNET`** — toda la inferencia neuronal, los clips WAV y las transcripciones permanecen exclusivamente en tu teléfono.

| Característica | 🌙 **DeepSleep** | Apps de sueño en la nube |
| :--- | :---: | :---: |
| **100 % sin conexión (sin permiso de Internet)** | ✅ Garantizado por el SO | ❌ Requiere cuenta y nube |
| **VAD neuronal local (Silero VAD v5)** | ✅ Filtra silencio y ruido ambiental | ⚠️ Umbral simple de volumen |
| **Pre-búfer circular de 2,5 s** | ✅ Nunca corta la primera palabra | ❌ Suele recortar el inicio |
| **Preamplificador de campo lejano (+24 dB)** | ✅ Captura nítida desde la mesita (50–100 cm) | ⚠️ Audio bajo a distancia |
| **Transcripción sin conexión (Vosk)** | ✅ Sin claves API ni servidores | ❌ Transcripción de pago |
| **Suscripciones / Anuncios / Rastreo** | ✅ **Gratis y Código Abierto** | ❌ Suscripciones mensuales |

---

## ✨ Características principales

- **🎙️ Preamplificador de campo lejano y Silero VAD v5**: utiliza `AudioSource.MIC` + ganancia digital de `0` a `+24 dB` (hasta **16×**) con limitador suave `tanh` para evitar distorsión, más inferencia Silero VAD v5 cada 32 ms (16 kHz).
- **⏱️ Pre-búfer de 2,5 s e histéresis**: conserva los 2,5 segundos previos a la activación de voz; filtrado rápido de 160 ms contra roces de sábanas y cola natural de 2 s.
- **📊 Informe acústico y línea de tiempo nocturna**: medidor circular de **Puntuación de Tranquilidad (0–100)**, gráfica de energía cada 5 min, reproductor interactivo de onda, favoritos y **exportación ZIP de toda la noche**.
- **🌑 Negro puro OLED y reloj anti-quemado**: diseño nocturno `#000000`, reloj de mesita al 2 % de brillo con desplazamiento de píxeles Lissajous y compatibilidad completa con **Android 14 / 15**.

---

## 📥 Inicio rápido

1. Descarga e instala `DeepSleep-v1.1.0-arm64-v8a.apk` desde [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest).
2. Activa la **exención de optimización de batería** en la parte superior de la pantalla principal.
3. Elige tu ajuste de distancia: **Cerca de la almohada (+6 dB)**, **Mesita de noche (+14 dB, recomendado)** o **Campo ultra lejano (+20 dB)**.
4. Conecta el cargador, coloca el móvil a 50–100 cm y pulsa **Iniciar monitoreo nocturno**.

---

## 🛠️ Compilar desde el código fuente

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep
./gradlew testDebugUnitTest
./gradlew assembleRelease

# iOS 17+ / Xcode 16+
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

> Los paquetes de modelos sin conexión descargables dentro de la app (incluido español `vosk-model-small-es`) forman parte de la hoja de ruta. Si **DeepSleep** te resulta útil, apóyanos con una **⭐ Star**!
