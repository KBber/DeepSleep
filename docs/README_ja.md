<div align="center">

<img src="assets/banner.jpg" alt="DeepSleep — Android 向け 100% オフライン寝言録音・睡眠音響レポートアプリ" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**100% オフライン・プライバシー最優先の Android / iOS ベッドサイド寝言録音＆睡眠音響コンパニオン**

*端末内 **Silero VAD v5 (ONNX Runtime)**、**+24 dB ソフトリミッター付き遠距離マイクプリアンプ**、**ローカル音声文字起こし**を搭載 — クラウド送信ゼロ、サブスク不要、完全黒 OLED 夜間 UI。*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=APK%20%E3%83%80%E3%82%A6%E3%83%B3%E3%83%AD%E3%83%BC%E3%83%89)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![Privacy](https://img.shields.io/badge/%E3%83%97%E3%83%A9%E3%82%A4%E3%83%90%E3%82%B7%E3%83%BC-100%25%20%E3%82%AA%E3%83%95%E3%83%A9%E3%82%A4%E3%83%B3-34D399?style=for-the-badge&logo=shield&logoColor=white)](#なぜ-deepsleep-なのか)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](../app/build.gradle.kts)

<br />

[English](../README.md) · [简体中文](README_zh-CN.md) · [Русский](README_ru.md) · [Deutsch](README_de.md) · [Français](README_fr.md) · [Español](README_es.md) · **日本語**

<br />

[📥 **最新 APK をダウンロード (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ 主な機能](#-主な機能) &nbsp;•&nbsp; [🛠️ ビルド手順](#%EF%B8%8F-ソースからビルド)

</div>

---

## 📱 iOS デモ

シミュレータで枕元の模擬音声をマイクに流し、クリップ分割、音響レポート、再生までを確認しました。下のプレビューは自動で再生されます。[MP4 デモ](assets/ios-demo.mp4) は音声付きの本編です。

<p align="center">
  <img src="assets/ios-demo.gif" alt="DeepSleep iOS デモ" width="280" />
</p>

## 📱 Android デモ

Android エミュレータで枕元の模擬音声をマイクに流しました。推奨のベッドサイド設定は **+14 dB** のままです。2つの寝言が端末内で切り出され、オフラインで文字起こしされ、音響レポートから再生されます。

<p align="center">
  <img src="assets/android-demo.gif" alt="DeepSleep Android アプリ：ベッドサイド監視、オフライン文字起こし、クリップ再生" width="320" />
</p>

<p align="center"><a href="assets/android-demo.mp4">MP4 デモを見る</a></p>
---

## 🛡️ なぜ DeepSleep なのか？

寝室は最もプライベートな空間です。多くの睡眠トラッカーアプリはクラウド登録や月額課金を求め、夜間の音声を外部サーバーへ送信します。**DeepSleep は `INTERNET` 権限すら要求しません** — すべてのニューラル推論・音声クリップ・文字起こしはスマートフォン内で完結します。

| 項目 | 🌙 **DeepSleep** | 一般的なクラウド睡眠アプリ |
| :--- | :---: | :---: |
| **100% オフライン（通信権限なし）** | ✅ OS レベルで完全保証 | ❌ アカウント登録・クラウド送信 |
| **端末内ニューラル VAD (Silero v5)** | ✅ 無音や空調ノイズを高精度に除外 | ⚠️ 単純な音量しきい値が多い |
| **2.5 秒リング・プリバッファ** | ✅ 寝言の最初のひと声を逃さない | ❌ 話し出しが切れやすい |
| **遠距離デジタルプリアンプ (+24 dB)** | ✅ サイドテーブル（50〜100 cm）でも鮮明 | ⚠️ 枕元に置かないと音が小さい |
| **オフライン文字起こし (Vosk)** | ✅ API キー不要・端末内完結 | ❌ 有料クラウド文字起こし |
| **サブスク / 広告 / トラッキング** | ✅ **完全無料・オープンソース** | ❌ 月額課金ペイウォール |

---

## ✨ 主な機能

- **🎙️ 遠距離集音プリアンプ & Silero VAD v5**：`AudioSource.MIC`＋最大 `+24 dB`（16 倍）の `tanh` ソフトリミッター付きプリアンプを搭載し、就寝中の小さなささやきも歪みなく明瞭に捉えます。
- **⏱️ 2.5 秒プリバッファ＆ヒステリシス制御**：発話検知の 2.5 秒前から自動遡及録音。160 ms デバウンスで寝返りの衣擦れを除外し、語尾の 2 秒間を自然に保持します。
- **📊 睡眠音響レポート＆タイムライン**：円形ゲージの **静粛スコア（0〜100）**、5 分毎の音響タイムライン、タップ再生対応波形シークバー、お気に入り機能、**一晩分の ZIP 一括エクスポート**に対応。
- **🌑 完全黒 OLED UI & 焼き付き防止ナイトクロック**：目に優しい `#000000` 設計、輝度 2%＋リサジュー画素シフト対応のベッドサイド時計、**Android 14 / 15 フォアグラウンドサービス**完全対応。

---

## 📥 クイックスタート

1. [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest) から `DeepSleep-v1.1.0-arm64-v8a.apk` をダウンロードしてインストールします。
2. ホーム画面上部の **バッテリー最適化の除外** をオンにして、夜間のバックグラウンド維持を有効にします。
3. 距離プリセット（**枕元 +6 dB** / **サイドテーブル +14 dB 推奨** / **超遠距離 +20 dB**）を選択します。
4. 充電器に接続し、50〜100 cm 離れた場所に置いて **モニタリング開始** をタップします。

---

## 🛠️ ソースからビルド

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep
./gradlew testDebugUnitTest
./gradlew assembleRelease

# iOS 17+ / Xcode 16+
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

> アプリ内からダウンロード可能な日本語オフライン音声モデル（`vosk-model-small-ja-0.22`）もロードマップに含まれています。気に入っていただけたらぜひ **⭐ Star** で応援してください！
