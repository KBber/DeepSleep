# DeepSleep（床头睡眠呓语捕捉与端侧睡眠声学报告）

**DeepSleep**（包名：`com.deepsleep.recorder`）是一款 **100% 离线隐私优先** 的 Android 原生夜间睡眠声音监测与梦话记录应用。利用端侧神经网络 **Silero VAD v5 (ONNX Runtime)** 实时过滤静音与底噪，结合 **2.5 秒环形预缓冲** 自动切片保存梦话音频，并通过内置的 **Vosk 中文离线语音识别模型** 在本地完成梦话转文字与整晚睡眠声学报告生成。

---

## 核心特性

1. **端侧 Silero VAD v5 人声检测 + 2.5s 环形预缓冲**
   - 严格遵循 Silero VAD v5 16kHz 规范（`64` 样本前置上下文 + `512` 样本 32ms 帧 + `float32[2, 1, 128]` 状态张量 + 长时间静音自动防漂移重置）。
   - 双阈值迟滞（Hysteresis）状态机：防翻身摩擦瞬时误触，开头带 2.5 秒预缓冲绝不丢字，句尾 2 秒自然拖尾。
2. **100% 端侧离线语音转文字（内置 Vosk 中文离线模型）**
   - APK 已内置 `vosk-model-small-cn` 模型，无需任何联网权限即可自动将捕获的梦话片段转写为中文文本，闲置 45 秒自动释放原生内存。
3. **夜间睡眠声学报告与时间轴**
   - 自动计算每晚 **睡眠安静度评分 (0–100)**、环境底噪均值 (dBFS)、5 分钟粒度声学能量走势与梦话事件立柱时间轴。
   - 支持按「全部片段 / 疑似梦话 / 含转写文字 / ★ 已收藏」筛选、交互式波形点击跳播、单条 WAV 分享及 **一键打包导出整晚报告 (ZIP)**。
4. **纯黑 OLED 护眼 UI + 防烧屏床头微光时钟**
   - 全局 `#000000` 纯黑背景避免夜间刺眼；内置极低亮度且每分钟像素微移防烧屏的 **OLED 床头微光时钟**（双击或长按退出）。
5. **Android 14 / 15 前台麦克风服务与省电白名单引导**
   - 完整适配 `FOREGROUND_SERVICE_MICROPHONE` + `PARTIAL_WAKE_LOCK`，内置一键申请电池优化豁免与国产系统后台锁定指引。

---

## 存储目录与 ADB 拉取

所有音频与会话元数据均存储在应用专属外部目录（无需额外存储权限）：

```bash
adb pull /sdcard/Android/data/com.deepsleep.recorder/files/Music/DeepSleep/ ./DeepSleepBackup/
```

每个夜晚会话独立成文件夹，内含标准 16kHz PCM16 `.wav` 切片与结构化 `session.json`。

---

## 编译与测试命令

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
```
