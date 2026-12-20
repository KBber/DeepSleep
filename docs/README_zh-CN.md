<div align="center">

<img src="assets/banner.jpg" alt="DeepSleep — Android 端侧离线睡眠声学与梦话捕捉" width="100%" />

<br />
<br />

# 🌙 DeepSleep

**100% 离线隐私优先的 Android / iOS 床头睡眠呓语捕捉与睡眠声学健康助手**

*内置端侧 **Silero VAD v5 (ONNX Runtime)**、**+24 dB 软限幅远场数字前级**与 **本地离线语音转文字引擎** —— 零云端上传、零付费订阅、纯黑 OLED 护眼设计。*

<br />

[![Latest Release](https://img.shields.io/github/v/release/KBber/DeepSleep?style=for-the-badge&color=5658E8&label=%E4%B8%8B%E8%BD%BD%E6%9C%80%E6%96%B0%20APK)](https://github.com/KBber/DeepSleep/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%20--%2015-2DD4BF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/KBber/DeepSleep/releases/latest)
[![iOS](https://img.shields.io/badge/iOS-17%2B-111827?style=for-the-badge&logo=apple&logoColor=white)](../ios/README.md)
[![Privacy](https://img.shields.io/badge/%E9%9A%90%E7%A7%81-100%25%20%E7%A6%BB%E7%BA%BF-34D399?style=for-the-badge&logo=shield&logoColor=white)](#为什么选择-deepsleep)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose-8B93FF?style=for-the-badge&logo=kotlin&logoColor=white)](../app/build.gradle.kts)
[![CI](https://img.shields.io/github/actions/workflow/status/KBber/DeepSleep/build-apk.yml?style=for-the-badge&label=CI%20Build)](https://github.com/KBber/DeepSleep/actions)

<br />

[English](../README.md) · **简体中文** · [Русский](README_ru.md) · [Deutsch](README_de.md) · [Français](README_fr.md) · [Español](README_es.md) · [日本語](README_ja.md)

</div>

---

## 📱 iOS 演示

下面这段视频在 iOS 模拟器上录制。测试时向麦克风播放了模拟床头人声：DeepSleep 开始整夜监测，切出三段梦话，打开声学报告，并回放第一段切片。

<p align="center">
  <a href="assets/ios-demo.mp4">
    <img src="assets/ios-demo-poster.jpg" alt="DeepSleep iOS 演示：模拟人声触发整夜监测切片" width="280" />
  </a>
</p>

<p align="center">
  <video src="assets/ios-demo.mp4" controls poster="assets/ios-demo-poster.jpg" width="280"></video>
</p>

<p align="center">
  <a href="assets/ios-demo.mp4"><strong>观看 iOS 演示视频</strong></a>
</p>

演示覆盖新的监测页、床头预设、实时人声切片、夜间报告、片段回放和 OLED 时钟。设备端转写会在本机已安装离线语音模型时完成。

<div align="center">

<br />

[📥 **下载最新安装包 (v1.1.0)**](https://github.com/KBber/DeepSleep/releases/latest) &nbsp;•&nbsp; [✨ 核心亮点](#-核心亮点) &nbsp;•&nbsp; [🧠 技术架构](#-端侧音频流水线) &nbsp;•&nbsp; [🛠️ 本地编译](#%EF%B8%8F-源码编译)

</div>

---

## 📱 Android 演示

这段演示在 Android 模拟器上录制。测试时向麦克风播放了模拟床头人声。推荐的床头远场保持 **+14 dB**。两句梦话在手机上完成切片和离线转写，并在声学报告里回放。

<p align="center">
  <img src="assets/android-demo.gif" alt="DeepSleep Android 应用：床头监测、离线转写与切片回放" width="320" />
</p>

<p align="center"><a href="assets/android-demo.mp4">观看 MP4 演示</a></p>

---

## 🛡️ 为什么选择 DeepSleep？

卧室是最私密的空间。市面上大多数睡眠监测 App 不仅需要注册账号、收取高额月费，还会把整晚卧室录音上传到云端服务器。**DeepSleep 甚至不申请 `INTERNET` 联网权限** —— 从神经网络推理、音频切片到梦话转文字，一切都在你的手机本地闭环完成。

| 核心维度 | 🌙 **DeepSleep** | 常见云端睡眠追踪 App |
| :--- | :---: | :---: |
| **100% 纯离线（无联网权限）** | ✅ 系统级隐私保障 | ❌ 需注册登录并上传云端 |
| **端侧神经网络 VAD (Silero v5)** | ✅ 精准过滤静音与风扇底噪 | ⚠️ 多为简单音量阈值触发 |
| **2.5 秒零分配环形预缓冲** | ✅ 梦话开头绝不丢字 | ❌ 经常漏录前 1–2 个字 |
| **远场软限幅数字前级 (+24 dB)** | ✅ 床头 50–100 cm 清晰拾音 | ⚠️ 必须贴近枕边才能录清 |
| **端侧离线梦话转文字** | ✅ 内置 Vosk 中文离线模型 | ❌ 付费云端语音识别 |
| **订阅付费 / 广告 / 追踪** | ✅ **永久免费开源** | ❌ 动辄 30–80 元/月订阅 |

---

## ✨ 核心亮点

<table>
<tr>
<td width="50%" valign="top">

### 🎙️ 远场数字前级 + Silero VAD v5
- 优先采用 **远场全向 `AudioSource.MIC`**，避开国产 ROM 近场波束降噪对床头轻声的衰减。
- 内置 **软限幅数字前级放大器**（`0` ~ `+24 dB`，最高 **16 倍增益**）与平滑 `tanh` 限幅防爆音，放床头柜 1 米处也能清晰捕获轻声呢喃。
- 端侧 **Silero VAD v5 (ONNX Runtime)** 逐帧推理（16 kHz / 32 ms 帧 + 64 样本上下文窗口），长静音自动重置防漂移。

</td>
<td width="50%" valign="top">

### ⏱️ 2.5s 环形预缓冲与迟滞切片
- 持续运行 **2.5 秒 PCM16 环形预缓冲**，一旦人声触发立即回溯落盘，说梦话开头不漏字。
- **双阈值迟滞状态机**（160 ms 快速防抖 + 2 秒自然拖尾），有效过滤翻身摩擦并保留完整语句。
- 自动声学分类打标：*疑似梦话*、*轻声呢喃*、*鼾声/重呼吸*、*夜间响动*。

</td>
</tr>
<tr>
<td width="50%" valign="top">

### 📊 睡眠声学报告与时间轴
- **0–100 环形安静度评分仪表盘**，综合整晚底噪水平、发声频次与持续时长自动评估。
- **整晚声学时间轴**，直观呈现每 5 分钟环境能量走势与彩色梦话事件立柱。
- 支持 **点击波形进度条跳播**、收藏筛选、单条 WAV 分享及 **一键打包导出整晚报告 (ZIP)**。

</td>
<td width="50%" valign="top">

### 🌑 纯黑 OLED 美学与息屏保活
- **Nocturnal Minimalism** 纯黑 `#000000` 界面，夜间不刺眼、省电护眼。
- 内置 **防烧屏 OLED 床头微光时钟**（2% 极低亮度 + 每分钟 Lissajous 像素微移，双击或长按退出）。
- 完整适配 **Android 14 / 15 `FOREGROUND_SERVICE_MICROPHONE`**、`PARTIAL_WAKE_LOCK` 与省电白名单一键引导。

</td>
</tr>
</table>

---

## 🧠 端侧音频流水线

```mermaid
flowchart LR
    A["🎙️ 远场 MIC 采集<br/>16kHz · 单声道 · PCM16"] --> B["⚡ 软限幅数字前级<br/>0 ~ +24 dB (tanh 限幅)"]
    B --> C["🔄 2.5s 环形预缓冲<br/>40,000 samples"]
    B --> D["🧠 Silero VAD v5<br/>ONNX · 32ms 帧 + 64 上下文"]
    D --> E{"🔀 双阈值迟滞状态机<br/>IDLE → CANDIDATE → RECORDING"}
    C -. "触发时回溯写入预缓冲" .-> E
    E --> F["💾 RIFF WAV + 48段波形包络<br/>+ 5分钟声学时间桶"]
    F --> G["🗣️ 本地 Vosk 离线转写队列<br/>闲置自动释放原生内存"]
    G --> H["📊 夜间睡眠声学报告<br/>安静度评分 · 时间轴 · ZIP 导出"]
```

---

## 📥 手机快速上手

1. **下载安装**：前往 [**GitHub Releases**](https://github.com/KBber/DeepSleep/releases/latest) 下载 `DeepSleep-v1.1.0-arm64-v8a.apk`（主流 64 位 Android 8.0–15 真机直接安装，已内置双模型）。
2. **开启后台保活**：打开 App 后点击首页顶部 **「去开启」** 加入省电白名单。
   > *澎湃 OS / MIUI / ColorOS / OriginOS / 鸿蒙用户建议同时在系统多任务界面下拉锁定 DeepSleep，并在应用详情将省电策略设为“无限制”。*
3. **选择距离预设**：一键选择 **枕边近场 (+6 dB)**、**床头远场 (+14 dB · 推荐)** 或 **极致远场 (+20 dB)**，也可实时拖动增益与灵敏度滑块。
4. **安心入睡**：插上充电器放于床头 50–100 cm 处，点击 **开始整晚睡眠监测**，直接锁屏息屏或点右上角 **时钟** 进入微光时钟模式即可。

### 音频存储路径与 ADB 拉取
所有录音均保存在应用专属外部目录（无需额外存储权限）：

```bash
adb pull /sdcard/Android/data/com.deepsleep.recorder/files/Music/DeepSleep/ ./DeepSleepBackup/
```

---

## 🛠️ 源码编译

```bash
git clone https://github.com/KBber/DeepSleep.git
cd DeepSleep

# 运行核心音频与增益单元测试
./gradlew testDebugUnitTest

# 编译签名版 arm64-v8a 与通用 Release APK
./gradlew assembleRelease
```

### iOS

需要 **Xcode 16+** 与 **iOS 17+**。打开 `ios/DeepSleep.xcodeproj`，或执行：

```bash
xcodebuild -project ios/DeepSleep.xcodeproj -scheme DeepSleep \
  -destination 'platform=iOS Simulator,name=iPhone 17' test
```

iOS 版使用同一套 16 kHz 采集、远场预放大、2.5 秒预缓冲与 Silero VAD v5（Core ML）。梦话转写走设备端语音识别。整夜监测依赖后台音频模式，请保持 DeepSleep 在后台运行。

---

## 🗺️ 后续路线图与共建

- [x] 16 kHz 采集、Silero VAD v5 推理、2.5s 环形预缓冲与 WAV 自动切片
- [x] 远场软限幅数字前级 (`+24 dB`) 与纯黑 OLED 极简视觉重构
- [x] 内置 Vosk 离线语音转写与整晚声学报告 ZIP 打包导出
- [x] iOS 原生适配：Core ML Silero VAD v5、设备端语音转写与同一套 OLED 整夜界面
- [ ] App 内按需下载多语种离线语音包（中 / 英 / 俄 / 德 / 法 / 西 / 日）
- [ ] 智能手表 / Wear OS 睡眠分期联动
- [ ] 多周睡眠安静度与鼾声趋势统计图表

如果 **DeepSleep** 帮你在完全保护隐私的前提下更了解自己的夜间睡眠，欢迎点亮右上角的 **⭐ Star** 支持我们！
