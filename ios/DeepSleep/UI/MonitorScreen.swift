import SwiftUI

struct MonitorScreen: View {
    @EnvironmentObject private var viewModel: MainViewModel
    @State private var showKeepAliveHelp = false

    var body: some View {
        let monitor = viewModel.monitorState
        let settings = viewModel.settings

        NavigationStack {
            TimelineView(.periodic(from: .now, by: 1)) { context in
                ScrollView {
                    VStack(spacing: 12) {
                        if let error = monitor.lastError {
                            errorBanner(error)
                        }
                        liveCard(monitor: monitor, settings: settings, now: context.date)
                        if viewModel.pendingAsrCount > 0 {
                            asrBanner
                        }
                        keepAliveRow
                        settingsGroup(settings: settings)
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 4)
                    .padding(.bottom, 12)
                }
                .scrollIndicators(.hidden)
            }
            .background(DSTheme.pureBlack.ignoresSafeArea())
            .safeAreaInset(edge: .bottom, spacing: 0) {
                primaryAction(isMonitoring: monitor.isMonitoring)
                    .padding(.horizontal, 20)
                    .padding(.top, 10)
                    .padding(.bottom, 8)
                    .background(DSTheme.pureBlack.opacity(0.96))
            }
            .navigationTitle("床头监测")
            .navigationBarTitleDisplayMode(.large)
            .toolbarBackground(DSTheme.pureBlack, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Image(systemName: "checkmark.shield.fill")
                        .foregroundStyle(DSTheme.auroraTeal)
                        .accessibilityLabel("全离线")
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        viewModel.setOledClockMode(true)
                    } label: {
                        Image(systemName: "moon.zzz.fill")
                    }
                    .accessibilityLabel("时钟")
                }
            }
            .sheet(isPresented: $showKeepAliveHelp) {
                keepAliveSheet
            }
            .sensoryFeedback(.impact(flexibility: .soft), trigger: monitor.isMonitoring)
        }
    }

    private func liveCard(monitor: LiveMonitorState, settings: UserSettings, now: Date) -> some View {
            VStack(spacing: 6) {
            statusPill(monitor: monitor, gain: settings.micGainDb)

            Text(elapsedText(monitor, now: now))
                .font(.system(size: 36, weight: .light, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(monitor.isMonitoring ? DSTheme.textPrimary : DSTheme.textMuted)

            Text(monitor.isMonitoring ? "正在分析 16 kHz 远场音频，2.5 秒预缓冲已待命" : "将手机放在床头 50–100 cm 处即可开始")
                .font(.footnote)
                .foregroundStyle(DSTheme.textMuted)
                .multilineTextAlignment(.center)

            LiveVadWaveformView(
                waveHistory: monitor.liveWaveHistory,
                vadProb: monitor.currentVadProb,
                threshold: settings.startThreshold,
                segmenterState: monitor.segmenterState,
                isMonitoring: monitor.isMonitoring
            )
            .frame(height: 56)

            HStack(spacing: 10) {
                telemetry("人声", monitor.isMonitoring ? "\(Int((monitor.currentVadProb * 100).rounded()))%" : "—", monitor.currentVadProb >= settings.startThreshold ? DSTheme.warmAmber : DSTheme.moonlightIndigo)
                telemetry("声压", monitor.isMonitoring ? "\(Int(monitor.currentDbfs.rounded())) dB" : "—", DSTheme.textPrimary)
                telemetry("片段", "\(monitor.capturedClipsCount)", DSTheme.auroraTeal)
                telemetry("梦话", "\(monitor.dreamTalkClipsCount)", DSTheme.skyCyan)
            }
        }
        .padding(12)
        .background(DSTheme.obsidianCard, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    @ViewBuilder
    private func primaryAction(isMonitoring: Bool) -> some View {
        if isMonitoring {
            Button(action: viewModel.stopMonitoring) {
                Label("结束监测并生成睡眠报告", systemImage: "stop.fill")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .controlSize(.large)
            .tint(Color(red: 0.72, green: 0.18, blue: 0.28))
            .accessibilityLabel("结束监测并生成睡眠报告")
        } else {
            Button(action: viewModel.startMonitoring) {
                Label("开始整晚睡眠监测", systemImage: "waveform")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .controlSize(.large)
            .tint(DSTheme.deepIndigo)
            .accessibilityLabel("开始整晚睡眠监测")
        }
    }

    private var asrBanner: some View {
        Label("正在用设备端语音识别转写 \(viewModel.pendingAsrCount) 段录音", systemImage: "text.bubble")
            .font(.footnote)
            .foregroundStyle(DSTheme.skyCyan)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(DSTheme.skyCyan.opacity(0.12), in: RoundedRectangle(cornerRadius: DSTheme.controlRadius, style: .continuous))
    }

    private var keepAliveRow: some View {
        Button {
            showKeepAliveHelp = true
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "lock.iphone")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(DSTheme.quietEmerald)
                    .frame(width: 32, height: 32)
                    .background(DSTheme.quietEmerald.opacity(0.14), in: Circle())
                VStack(alignment: .leading, spacing: 2) {
                    Text("锁屏后继续监测")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(DSTheme.textPrimary)
                    Text("后台音频保活 · 点此查看整夜使用提示")
                        .font(.caption)
                        .foregroundStyle(DSTheme.textMuted)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(DSTheme.textMuted)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(DSTheme.obsidianCard, in: RoundedRectangle(cornerRadius: DSTheme.cardRadius, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("锁屏提示")
    }

    private var keepAliveSheet: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Label("整夜监测需要保持应用运行", systemImage: "moon.stars.fill")
                    .font(.headline)
                    .foregroundStyle(DSTheme.textPrimary)
                Text("请插上充电器，并让 DeepSleep 留在后台。从多任务界面划掉应用会停止麦克风。低电量模式可能缩短整夜监测。")
                    .font(.body)
                    .foregroundStyle(DSTheme.textSecondary)
                Spacer()
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(DSTheme.pureBlack)
            .navigationTitle("锁屏提示")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("完成") { showKeepAliveHelp = false }
                }
            }
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
    }

    private func settingsGroup(settings: UserSettings) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("拾音与灵敏度")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(DSTheme.textMuted)
                .padding(.horizontal, 4)

            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 10) {
                    Text("距离预设")
                        .font(.subheadline)
                        .foregroundStyle(DSTheme.textSecondary)
                    presetPicker(settings: settings)
                }
                .padding(16)

                Divider().overlay(DSTheme.separator)

                sliderRow(
                    title: "麦克风增益",
                    valueText: String(format: "+%.0f dB", settings.micGainDb),
                    footnote: "软限幅可避免爆音，床头 1 米也能听清轻声呢喃"
                ) {
                    Slider(value: Binding(
                        get: { Double(settings.micGainDb) },
                        set: { viewModel.updateMicGainDb(Float($0)) }
                    ), in: 0...24)
                    .tint(DSTheme.skyCyan)
                }

                Divider().overlay(DSTheme.separator)

                sliderRow(
                    title: "梦话灵敏度",
                    valueText: "\(Int((settings.sensitivityLevel * 100).rounded()))%",
                    footnote: "越往右越容易触发切片，阈值 \(String(format: "%.2f", settings.startThreshold))"
                ) {
                    Slider(value: Binding(
                        get: { Double(settings.sensitivityLevel) },
                        set: { viewModel.updateSensitivityLevel(Float($0)) }
                    ), in: 0...1)
                    .tint(DSTheme.moonlightIndigo)
                }

                Divider().overlay(DSTheme.separator)

                Toggle(isOn: Binding(get: { settings.autoTranscribe }, set: viewModel.updateAutoTranscribe)) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("自动转写梦话")
                        Text("切片保存后使用设备端语音识别")
                            .font(.caption)
                            .foregroundStyle(DSTheme.textMuted)
                    }
                }
                .tint(DSTheme.deepIndigo)
                .padding(16)

                Divider().overlay(DSTheme.separator)

                Toggle(isOn: Binding(get: { settings.captureLoudSnoreEvents }, set: viewModel.updateCaptureLoudSnore)) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("记录鼾声与响动")
                        Text("关闭时专注人声呓语")
                            .font(.caption)
                            .foregroundStyle(DSTheme.textMuted)
                    }
                }
                .tint(DSTheme.deepIndigo)
                .padding(16)
            }
            .background(DSTheme.obsidianCard, in: RoundedRectangle(cornerRadius: DSTheme.cardRadius, style: .continuous))
        }
    }

    private func presetPicker(settings: UserSettings) -> some View {
        Picker("距离预设", selection: Binding(
            get: { matchedPreset(settings) },
            set: { preset in
                guard let preset else { return }
                viewModel.applyAcousticPreset(startThreshold: preset.startThreshold, micGainDb: preset.micGainDb)
            }
        )) {
            ForEach(DistancePreset.allCases) { preset in
                Text(preset.title).tag(Optional(preset))
            }
        }
        .pickerStyle(.segmented)
        .accessibilityLabel("距离预设")
    }

    private func matchedPreset(_ settings: UserSettings) -> DistancePreset? {
        DistancePreset.allCases.first { preset in
            abs(settings.micGainDb - preset.micGainDb) <= 0.6
                && abs(settings.startThreshold - preset.startThreshold) <= 0.02
        }
    }

    private func sliderRow<Content: View>(title: String, valueText: String, footnote: String, @ViewBuilder slider: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(title).font(.body).foregroundStyle(DSTheme.textPrimary)
                Spacer()
                Text(valueText).font(.subheadline.weight(.semibold)).foregroundStyle(DSTheme.skyCyan)
            }
            slider()
            Text(footnote).font(.caption).foregroundStyle(DSTheme.textMuted)
        }
        .padding(16)
    }

    private func errorBanner(_ error: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundStyle(DSTheme.recordingCoral)
            Text(error)
                .font(.footnote)
                .foregroundStyle(DSTheme.textPrimary)
            Spacer()
            Button("关闭") { viewModel.dismissError() }
                .buttonStyle(DSSecondaryButtonStyle())
        }
        .padding(14)
        .background(Color(red: 42 / 255, green: 12 / 255, blue: 20 / 255), in: RoundedRectangle(cornerRadius: DSTheme.cardRadius, style: .continuous))
    }

    private func telemetry(_ label: String, _ value: String, _ accent: Color) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(accent)
                .monospacedDigit()
            Text(label)
                .font(.caption2)
                .foregroundStyle(DSTheme.textMuted)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 7)
        .background(DSTheme.obsidianElevated, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func statusPill(monitor: LiveMonitorState, gain: Float) -> some View {
        let text: String
        let color: Color
        if !monitor.isMonitoring {
            text = "待机 · 增益 +\(Int(gain.rounded())) dB"
            color = DSTheme.textMuted
        } else if monitor.segmenterState == .recording {
            text = String(format: "正在记录切片 · %.1f 秒", Float(monitor.currentClipDurationMs) / 1000)
            color = DSTheme.warmAmber
        } else if monitor.segmenterState == .candidate {
            text = "检测到人声"
            color = DSTheme.skyCyan
        } else {
            text = "正在静默监听"
            color = DSTheme.auroraTeal
        }
        return Label(text, systemImage: monitor.isMonitoring ? "waveform.circle.fill" : "pause.circle")
            .font(.caption.weight(.semibold))
            .foregroundStyle(color)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(color.opacity(0.12), in: Capsule())
    }

    private func elapsedText(_ monitor: LiveMonitorState, now: Date) -> String {
        guard monitor.isMonitoring, monitor.startedAtEpochMs > 0 else { return "00:00:00" }
        let sec = max(0, Int(now.timeIntervalSince1970 - Double(monitor.startedAtEpochMs) / 1000))
        return String(format: "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
    }
}

private enum DistancePreset: String, CaseIterable, Identifiable {
    case pillow
    case nightstand
    case ultra

    var id: String { rawValue }

    var title: String {
        switch self {
        case .pillow: return "枕边"
        case .nightstand: return "床头"
        case .ultra: return "超远"
        }
    }

    var startThreshold: Float {
        switch self {
        case .pillow: return 0.48
        case .nightstand: return 0.35
        case .ultra: return 0.22
        }
    }

    var micGainDb: Float {
        switch self {
        case .pillow: return 6
        case .nightstand: return 14
        case .ultra: return 20
        }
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
        .background(Color(red: 4 / 255, green: 7 / 255, blue: 16 / 255), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}
