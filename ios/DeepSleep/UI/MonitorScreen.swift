import SwiftUI

struct MonitorScreen: View {
    @EnvironmentObject private var viewModel: MainViewModel
    @State private var expandedKeepAlive = false

    var body: some View {
        let monitor = viewModel.monitorState
        let settings = viewModel.settings

        TimelineView(.periodic(from: .now, by: 1)) { context in
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    header
                    if let error = monitor.lastError {
                        errorBanner(error)
                    }
                    keepAliveBanner
                    heroCard(monitor: monitor, settings: settings, now: context.date)
                    tuningCard(settings: settings)
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
            }
        }
        .background(DSTheme.pureBlack.ignoresSafeArea())
    }

    private var header: some View {
        HStack {
            HStack(spacing: 12) {
                RoundedRectangle(cornerRadius: 12)
                    .fill(LinearGradient(colors: [DSTheme.deepIndigo.opacity(0.35), DSTheme.skyCyan.opacity(0.18)], startPoint: .topLeading, endPoint: .bottomTrailing))
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(DSTheme.moonlightIndigo.opacity(0.35), lineWidth: 1))
                    .frame(width: 36, height: 36)
                    .overlay(Image(systemName: "moon.stars").foregroundStyle(DSTheme.moonlightIndigo))
                VStack(alignment: .leading, spacing: 2) {
                    Text("DeepSleep").font(.system(size: 20, weight: .semibold)).foregroundStyle(DSTheme.textPrimary)
                    Text("端侧 VAD · 离线声学守护").font(.system(size: 11)).foregroundStyle(DSTheme.textMuted)
                }
            }
            Spacer()
            HStack(spacing: 8) {
                Label("全离线", systemImage: "checkmark.shield")
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(DSTheme.auroraTeal)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 5)
                    .background(DSTheme.obsidianCard)
                    .overlay(Capsule().stroke(DSTheme.obsidianBorder, lineWidth: 1))
                    .clipShape(Capsule())
                Button {
                    viewModel.setOledClockMode(true)
                } label: {
                    Label("时钟", systemImage: "bed.double")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(DSTheme.textPrimary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(DSTheme.obsidianElevated)
                        .overlay(Capsule().stroke(DSTheme.hairlineGlow, lineWidth: 1))
                        .clipShape(Capsule())
                }
            }
        }
    }

    private func errorBanner(_ error: String) -> some View {
        HStack {
            Text(error).font(.system(size: 12)).foregroundStyle(Color(red: 254 / 255, green: 205 / 255, blue: 211 / 255))
            Spacer()
            Button("关闭") { viewModel.dismissError() }
                .font(.system(size: 12))
                .foregroundStyle(DSTheme.recordingCoral)
        }
        .padding(12)
        .background(Color(red: 40 / 255, green: 10 / 255, blue: 19 / 255))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(DSTheme.recordingCoral.opacity(0.5), lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    private var keepAliveBanner: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Circle().fill(DSTheme.quietEmerald).frame(width: 7, height: 7)
                Text("后台音频保活 · 锁屏后继续监测")
                    .font(.system(size: 12))
                    .foregroundStyle(DSTheme.textSecondary)
                Spacer()
                Button(expandedKeepAlive ? "收起" : "锁屏提示") { expandedKeepAlive.toggle() }
                    .font(.system(size: 11))
                    .foregroundStyle(DSTheme.moonlightIndigo)
            }
            if expandedKeepAlive {
                Text("请插上充电器，并保持 DeepSleep 在后台运行。从多任务界面划掉应用会停止麦克风。低电量模式可能缩短整夜监测。")
                    .font(.system(size: 11))
                    .foregroundStyle(DSTheme.textMuted)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(DSTheme.obsidianCard)
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(DSTheme.obsidianBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }

    private func heroCard(monitor: LiveMonitorState, settings: UserSettings, now: Date) -> some View {
        VStack(spacing: 16) {
            statusPill(monitor: monitor, gain: settings.micGainDb)
            VStack(spacing: 4) {
                Text(elapsedText(monitor, now: now))
                    .font(.system(size: 42, weight: .light))
                    .tracking(2)
                    .foregroundStyle(monitor.isMonitoring ? DSTheme.textPrimary : DSTheme.textMuted)
                Text(monitor.isMonitoring ? "正在实时分析 16kHz 远场音频流 · 2.5s 预缓冲待命" : "准备就绪 · 放于床头 50~100cm 即可清晰拾音")
                    .font(.system(size: 11))
                    .foregroundStyle(DSTheme.textMuted)
            }
            LiveVadWaveformView(
                waveHistory: monitor.liveWaveHistory,
                vadProb: monitor.currentVadProb,
                threshold: settings.startThreshold,
                segmenterState: monitor.segmenterState,
                isMonitoring: monitor.isMonitoring
            )
            .frame(height: 112)

            HStack {
                telemetry("人声概率", monitor.isMonitoring ? "\(Int((monitor.currentVadProb * 100).rounded()))%" : "--", monitor.currentVadProb >= settings.startThreshold ? DSTheme.warmAmber : DSTheme.moonlightIndigo)
                telemetry("增益声压", monitor.isMonitoring ? "\(Int(monitor.currentDbfs.rounded())) dB" : "--", DSTheme.textPrimary)
                telemetry("已捕获", "\(monitor.capturedClipsCount) 段", DSTheme.auroraTeal)
                telemetry("疑似梦话", "\(monitor.dreamTalkClipsCount) 段", DSTheme.skyCyan)
            }
            .padding(.vertical, 11)
            .background(DSTheme.obsidianElevated.opacity(0.72))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(DSTheme.obsidianBorder, lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 16))

            if viewModel.pendingAsrCount > 0 {
                Text("本地离线引擎正在转写 \(viewModel.pendingAsrCount) 段语音…")
                    .font(.system(size: 12))
                    .foregroundStyle(DSTheme.skyCyan)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(10)
                    .background(DSTheme.skyCyan.opacity(0.10))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            if monitor.isMonitoring {
                Button(action: viewModel.stopMonitoring) {
                    Label("结束监测并生成睡眠报告", systemImage: "stop.fill")
                        .font(.system(size: 15, weight: .semibold))
                        .frame(maxWidth: .infinity)
                        .frame(height: 56)
                        .foregroundStyle(Color(red: 253 / 255, green: 164 / 255, blue: 175 / 255))
                        .background(Color(red: 58 / 255, green: 18 / 255, blue: 30 / 255))
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(DSTheme.recordingCoral.opacity(0.4), lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 18))
                }
            } else {
                Button(action: viewModel.startMonitoring) {
                    Label("开始整晚睡眠监测", systemImage: "waveform")
                        .font(.system(size: 16, weight: .semibold))
                        .frame(maxWidth: .infinity)
                        .frame(height: 56)
                        .foregroundStyle(.white)
                        .background(DSTheme.deepIndigo)
                        .clipShape(RoundedRectangle(cornerRadius: 18))
                }
            }
        }
        .padding(20)
        .background(DSTheme.obsidianCard)
        .overlay(RoundedRectangle(cornerRadius: 28).stroke(heroBorder(monitor), lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 28))
    }

    private func tuningCard(settings: UserSettings) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Label("远场拾音与触发灵敏度", systemImage: "slider.horizontal.3")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(DSTheme.textPrimary)
                Spacer()
                Text("实时生效").font(.system(size: 11)).foregroundStyle(DSTheme.auroraTeal)
            }

            HStack(spacing: 8) {
                preset("枕边近场", "+6dB · 标准", selected: abs(settings.micGainDb - 6) <= 2 && abs(settings.startThreshold - 0.48) <= 0.05) {
                    viewModel.applyAcousticPreset(startThreshold: 0.48, micGainDb: 6)
                }
                preset("床头远场", "+14dB · 推荐", selected: abs(settings.micGainDb - 14) <= 2.5 && abs(settings.startThreshold - 0.35) <= 0.06) {
                    viewModel.applyAcousticPreset(startThreshold: 0.35, micGainDb: 14)
                }
                preset("极致远场", "+20dB · 超敏", selected: settings.micGainDb >= 18 && settings.startThreshold <= 0.26) {
                    viewModel.applyAcousticPreset(startThreshold: 0.22, micGainDb: 20)
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text("麦克风远场增益").foregroundStyle(DSTheme.textPrimary)
                    Spacer()
                    Text(String(format: "+%.0f dB (%.1f×)", settings.micGainDb, AudioGainProcessor.dbToLinear(settings.micGainDb)))
                        .foregroundStyle(DSTheme.skyCyan)
                        .fontWeight(.semibold)
                }
                .font(.system(size: 14))
                Text("带软限幅防爆音，手机放床头柜 1 米处也能清晰拾取轻声呢喃")
                    .font(.system(size: 11))
                    .foregroundStyle(DSTheme.textMuted)
                Slider(value: Binding(
                    get: { Double(settings.micGainDb) },
                    set: { viewModel.updateMicGainDb(Float($0)) }
                ), in: 0...24)
                .tint(DSTheme.skyCyan)
            }

            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text("梦话触发灵敏度（越往右越灵敏）").foregroundStyle(DSTheme.textPrimary)
                    Spacer()
                    Text("\(Int((settings.sensitivityLevel * 100).rounded()))% (阈值 \(String(format: "%.2f", settings.startThreshold)))")
                        .foregroundStyle(DSTheme.moonlightIndigo)
                        .fontWeight(.semibold)
                }
                .font(.system(size: 13))
                Slider(value: Binding(
                    get: { Double(settings.sensitivityLevel) },
                    set: { viewModel.updateSensitivityLevel(Float($0)) }
                ), in: 0...1)
                .tint(DSTheme.moonlightIndigo)
            }

            toggleRow("自动端侧离线转写梦话", "使用设备端语音识别，切片保存后自动转为文字", settings.autoTranscribe, viewModel.updateAutoTranscribe)
            toggleRow("同时记录明显鼾声与夜间响动", "默认专注人声呓语；开启后也记录高分贝呼噜声", settings.captureLoudSnoreEvents, viewModel.updateCaptureLoudSnore)
        }
        .padding(18)
        .background(DSTheme.obsidianCard)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(DSTheme.obsidianBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    private func preset(_ title: String, _ subtitle: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 2) {
                Text(title).font(.system(size: 12, weight: selected ? .semibold : .medium))
                Text(subtitle).font(.system(size: 10)).foregroundStyle(selected ? DSTheme.moonlightIndigo : DSTheme.textMuted)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 9)
            .foregroundStyle(selected ? DSTheme.textPrimary : DSTheme.textSecondary)
            .background(selected ? DSTheme.moonlightIndigo.opacity(0.16) : DSTheme.obsidianElevated.opacity(0.65))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(selected ? DSTheme.moonlightIndigo.opacity(0.75) : DSTheme.obsidianBorder, lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 14))
        }
    }

    private func toggleRow(_ title: String, _ subtitle: String, _ checked: Bool, _ onChange: @escaping (Bool) -> Void) -> some View {
        Toggle(isOn: Binding(get: { checked }, set: onChange)) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 14, weight: .medium)).foregroundStyle(DSTheme.textPrimary)
                Text(subtitle).font(.system(size: 11)).foregroundStyle(DSTheme.textMuted)
            }
        }
        .tint(DSTheme.deepIndigo)
        .padding(12)
        .background(DSTheme.obsidianElevated.opacity(0.55))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }

    private func telemetry(_ label: String, _ value: String, _ accent: Color) -> some View {
        VStack(spacing: 2) {
            Text(value).font(.system(size: 14, weight: .semibold)).foregroundStyle(accent)
            Text(label).font(.system(size: 10)).foregroundStyle(DSTheme.textMuted)
        }
        .frame(maxWidth: .infinity)
    }

    private func statusPill(monitor: LiveMonitorState, gain: Float) -> some View {
        let text: String
        let color: Color
        if !monitor.isMonitoring {
            text = "待机 · 远场增益 +\(Int(gain.rounded()))dB"
            color = DSTheme.textMuted
        } else if monitor.segmenterState == .recording {
            text = String(format: "捕获梦话切片中 · %.1fs", Float(monitor.currentClipDurationMs) / 1000)
            color = DSTheme.warmAmber
        } else if monitor.segmenterState == .candidate {
            text = "检测到人声信号…"
            color = DSTheme.skyCyan
        } else {
            text = "远场静默监听中 (+\(Int(gain.rounded()))dB)"
            color = DSTheme.auroraTeal
        }
        return HStack(spacing: 7) {
            Circle().fill(color).frame(width: 7, height: 7)
            Text(text).font(.system(size: 12, weight: .medium)).foregroundStyle(DSTheme.textPrimary)
        }
        .padding(.horizontal, 13)
        .padding(.vertical, 6)
        .background(DSTheme.obsidianGlass)
        .overlay(Capsule().stroke(color.opacity(0.35), lineWidth: 1))
        .clipShape(Capsule())
    }

    private func elapsedText(_ monitor: LiveMonitorState, now: Date) -> String {
        guard monitor.isMonitoring, monitor.startedAtEpochMs > 0 else { return "00:00:00" }
        let sec = max(0, Int(now.timeIntervalSince1970 - Double(monitor.startedAtEpochMs) / 1000))
        return String(format: "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
    }

    private func heroBorder(_ monitor: LiveMonitorState) -> Color {
        if !monitor.isMonitoring { return DSTheme.obsidianBorder }
        if monitor.segmenterState == .recording { return DSTheme.warmAmber.opacity(0.7) }
        if monitor.segmenterState == .candidate { return DSTheme.skyCyan.opacity(0.6) }
        return DSTheme.moonlightIndigo.opacity(0.38)
    }
}

private struct LiveVadWaveformView: View {
    let waveHistory: [Float]
    let vadProb: Float
    let threshold: Float
    let segmenterState: SpeechSegmenter.State
    let isMonitoring: Bool

    var body: some View {
        Canvas { context, size in
            let bars = waveHistory.isEmpty ? Array(repeating: Float(0.04), count: 42) : waveHistory
            let count = bars.count
            let slotW = (size.width - 8) / CGFloat(count)
            let barW = max(2, slotW * 0.52)
            let centerY = size.height / 2

            var horizon = Path()
            horizon.move(to: CGPoint(x: 0, y: centerY))
            horizon.addLine(to: CGPoint(x: size.width - 8, y: centerY))
            context.stroke(horizon, with: .color(DSTheme.obsidianBorder.opacity(0.55)), lineWidth: 1)

            let threshY = size.height * (1 - CGFloat(min(0.92, max(0.08, threshold))))
            var dash = Path()
            dash.move(to: CGPoint(x: 0, y: threshY))
            dash.addLine(to: CGPoint(x: size.width - 8, y: threshY))
            context.stroke(dash, with: .color(DSTheme.moonlightIndigo.opacity(0.45)), style: StrokeStyle(lineWidth: 1.2, dash: [8, 8]))

            for (index, value) in bars.enumerated() {
                let clamped = isMonitoring ? min(1, max(0.05, value)) : 0.05
                let barH = max(4, size.height * CGFloat(clamped) * 0.92)
                let x = CGFloat(index) * slotW + (slotW - barW) / 2
                let y = (size.height - barH) / 2
                let color: Color
                if !isMonitoring {
                    color = Color(red: 30 / 255, green: 41 / 255, blue: 59 / 255)
                } else if segmenterState == .recording && index >= count - 10 {
                    color = DSTheme.warmAmber
                } else if clamped >= threshold {
                    color = DSTheme.skyCyan
                } else {
                    color = DSTheme.moonlightIndigo.opacity(0.7)
                }
                let rect = CGRect(x: x, y: y, width: barW, height: barH)
                context.fill(Path(roundedRect: rect, cornerRadius: barW / 2), with: .color(color))
            }

            if isMonitoring {
                let trackX = size.width - 3
                context.fill(Path(roundedRect: CGRect(x: trackX, y: 0, width: 3, height: size.height), cornerRadius: 2), with: .color(DSTheme.obsidianElevated))
                let probH = size.height * CGFloat(min(1, max(0.03, vadProb)))
                context.fill(
                    Path(roundedRect: CGRect(x: trackX, y: size.height - probH, width: 3, height: probH), cornerRadius: 2),
                    with: .color(vadProb >= threshold ? DSTheme.warmAmber : DSTheme.auroraTeal)
                )
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(Color(red: 4 / 255, green: 7 / 255, blue: 16 / 255))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(DSTheme.obsidianBorder.opacity(0.7), lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }
}
