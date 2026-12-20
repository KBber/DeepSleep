import SwiftUI

struct RecordingsScreen: View {
    @EnvironmentObject private var viewModel: MainViewModel
    @State private var collapsed: [String: Bool] = [:]
    @State private var sessionPendingDelete: SleepSession?

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("睡眠声学报告与梦话回放")
                .font(.system(size: 21, weight: .bold))
                .foregroundStyle(DSTheme.textPrimary)
            Text("按晚汇总安静度指数、夜间声学时间轴与离线语音转写结果")
                .font(.system(size: 12))
                .foregroundStyle(DSTheme.textMuted)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ClipFilter.allCases) { filter in
                        Button(filter.rawValue) { viewModel.clipFilter = filter }
                            .font(.system(size: 12))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .foregroundStyle(viewModel.clipFilter == filter ? DSTheme.moonlightIndigo : DSTheme.textSecondary)
                            .background(viewModel.clipFilter == filter ? DSTheme.moonlightIndigo.opacity(0.24) : DSTheme.obsidianCard)
                            .overlay(Capsule().stroke(viewModel.clipFilter == filter ? DSTheme.moonlightIndigo.opacity(0.65) : DSTheme.obsidianBorder, lineWidth: 1))
                            .clipShape(Capsule())
                    }
                }
            }

            if viewModel.sessions.isEmpty {
                Spacer()
                VStack(spacing: 10) {
                    Image(systemName: "waveform").font(.system(size: 40)).foregroundStyle(DSTheme.textMuted)
                    Text("暂无睡眠声音记录").font(.system(size: 16, weight: .semibold)).foregroundStyle(DSTheme.textSecondary)
                    Text("在「床头监测」页开启整晚睡眠监测后，捕获到的疑似梦话与声学报告将自动归档于此。")
                        .font(.system(size: 13))
                        .foregroundStyle(DSTheme.textMuted)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                Spacer()
            } else {
                ScrollView {
                    LazyVStack(spacing: 14) {
                        ForEach(viewModel.sessions) { session in
                            NightSessionReportCard(
                                session: session,
                                filteredClips: filtered(session),
                                isExpanded: !(collapsed[session.sessionId] ?? false),
                                playback: viewModel.playbackState,
                                isExportingZip: viewModel.isExportingZip,
                                onToggleExpand: { collapsed[session.sessionId] = !(collapsed[session.sessionId] ?? false) },
                                onPlay: { viewModel.togglePlayClip(sessionId: session.sessionId, clip: $0) },
                                onSeek: viewModel.seekToFraction,
                                onTranscribe: { viewModel.transcribeClip(sessionId: session.sessionId, clip: $0) },
                                onTranscribeAll: { viewModel.transcribeAllPending(in: session) },
                                onStar: { viewModel.toggleStarClip(sessionId: session.sessionId, clipId: $0) },
                                onShare: { viewModel.shareClip(sessionId: session.sessionId, clip: $0) },
                                onExport: { viewModel.exportSessionZip(session) },
                                onDeleteClip: { viewModel.deleteClip(sessionId: session.sessionId, clipId: $0) },
                                onDeleteSession: { sessionPendingDelete = session }
                            )
                        }
                    }
                    .padding(.bottom, 24)
                }
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 14)
        .background(DSTheme.pureBlack.ignoresSafeArea())
        .alert("删除整晚记录？", isPresented: Binding(
            get: { sessionPendingDelete != nil },
            set: { if !$0 { sessionPendingDelete = nil } }
        )) {
            Button("确认删除", role: .destructive) {
                if let sessionPendingDelete {
                    viewModel.deleteSession(sessionId: sessionPendingDelete.sessionId)
                }
                sessionPendingDelete = nil
            }
            Button("取消", role: .cancel) { sessionPendingDelete = nil }
        } message: {
            if let sessionPendingDelete {
                Text("将永久删除 \(sessionPendingDelete.sessionId) 当晚的所有 \(sessionPendingDelete.clips.count) 段 WAV 音频与声学时间轴报告。")
            }
        }
    }

    private func filtered(_ session: SleepSession) -> [SleepClip] {
        switch viewModel.clipFilter {
        case .all: return session.clips
        case .dreamTalkOnly: return session.clips.filter { $0.tag == .dreamTalk || $0.tag == .whisper }
        case .withTranscript: return session.clips.filter { !$0.transcript.isEmpty }
        case .starred: return session.clips.filter(\.starred)
        }
    }
}

private struct NightSessionReportCard: View {
    let session: SleepSession
    let filteredClips: [SleepClip]
    let isExpanded: Bool
    let playback: PlaybackUiState
    let isExportingZip: Bool
    let onToggleExpand: () -> Void
    let onPlay: (SleepClip) -> Void
    let onSeek: (Float) -> Void
    let onTranscribe: (SleepClip) -> Void
    let onTranscribeAll: () -> Void
    let onStar: (String) -> Void
    let onShare: (SleepClip) -> Void
    let onExport: () -> Void
    let onDeleteClip: (String) -> Void
    let onDeleteSession: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button(action: onToggleExpand) {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(dateTitle).font(.system(size: 16, weight: .bold)).foregroundStyle(DSTheme.textPrimary)
                        Text("\(rangeText) · 守护 \(formatMinutes(session.totalMonitoredMinutes))")
                            .font(.system(size: 12))
                            .foregroundStyle(DSTheme.textMuted)
                    }
                    Spacer()
                    QuietnessScoreRing(score: session.quietnessScore, tag: scoreTag, accent: scoreColor)
                    Image(systemName: isExpanded ? "chevron.up" : "chevron.down")
                        .foregroundStyle(DSTheme.textSecondary)
                }
            }

            HStack {
                mini("捕获片段", "\(session.clips.count) 段")
                mini("疑似梦话", "\(session.dreamTalkCount) 段")
                mini("发声总长", "\(session.totalClipDurationSeconds)s")
                mini("环境底噪", String(format: "%.0f dBFS", session.avgAmbientDbfs))
            }
            .padding(10)
            .background(DSTheme.obsidianElevated.opacity(0.65))
            .clipShape(RoundedRectangle(cornerRadius: 12))

            if !session.timeline.isEmpty || !session.clips.isEmpty {
                NightTimelineView(session: session)
            }

            if isExpanded {
                HStack {
                    if untranscribedCount > 0 {
                        Button("离线转写 (\(untranscribedCount))", action: onTranscribeAll)
                            .font(.system(size: 12))
                            .foregroundStyle(DSTheme.skyCyan)
                    }
                    Button(isExportingZip ? "正在打包…" : "导出整晚报告", action: onExport)
                        .font(.system(size: 12))
                        .foregroundStyle(DSTheme.moonlightIndigo)
                        .disabled(isExportingZip)
                    Spacer()
                    Button(action: onDeleteSession) {
                        Image(systemName: "trash").foregroundStyle(DSTheme.textMuted)
                    }
                }

                if filteredClips.isEmpty {
                    Text(session.clips.isEmpty ? "本晚非常安静，未触发任何疑似人声或梦话切片。" : "当前筛选条件下没有匹配的录音片段。")
                        .font(.system(size: 12))
                        .foregroundStyle(DSTheme.textMuted)
                } else {
                    ForEach(filteredClips) { clip in
                        ClipItemCard(
                            clip: clip,
                            isSelected: playback.playingClipId == clip.id,
                            isPlaying: playback.playingClipId == clip.id && playback.isPlaying,
                            progress: playback.playingClipId == clip.id ? playback.progress : 0,
                            onPlay: { onPlay(clip) },
                            onSeek: onSeek,
                            onTranscribe: { onTranscribe(clip) },
                            onStar: { onStar(clip.id) },
                            onShare: { onShare(clip) },
                            onDelete: { onDeleteClip(clip.id) }
                        )
                    }
                }
            }
        }
        .padding(16)
        .background(DSTheme.obsidianCard)
        .overlay(RoundedRectangle(cornerRadius: 20).stroke(DSTheme.obsidianBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    private var dateTitle: String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "zh_CN")
        f.dateFormat = "MM月dd日 EEEE"
        return f.string(from: Date(timeIntervalSince1970: Double(session.startedAtEpochMs) / 1000))
    }

    private var rangeText: String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        let start = f.string(from: Date(timeIntervalSince1970: Double(session.startedAtEpochMs) / 1000))
        let end = session.endedAtEpochMs.map { f.string(from: Date(timeIntervalSince1970: Double($0) / 1000)) } ?? "监测进行中"
        return "\(start) — \(end)"
    }

    private var scoreColor: Color {
        if session.quietnessScore >= 85 { return DSTheme.quietEmerald }
        if session.quietnessScore >= 70 { return DSTheme.skyCyan }
        return DSTheme.warmAmber
    }

    private var scoreTag: String {
        if session.quietnessScore >= 88 { return "深睡静谧" }
        if session.quietnessScore >= 72 { return "轻度声响" }
        return "夜间活跃"
    }

    private var untranscribedCount: Int {
        session.clips.filter { $0.transcriptState == .pending || $0.transcriptState == .failed }.count
    }

    private func mini(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(value).font(.system(size: 13, weight: .semibold)).foregroundStyle(DSTheme.textPrimary)
            Text(label).font(.system(size: 10)).foregroundStyle(DSTheme.textMuted)
        }
        .frame(maxWidth: .infinity)
    }

    private func formatMinutes(_ totalMin: Int) -> String {
        if totalMin <= 0 { return "<1分钟" }
        let h = totalMin / 60
        let m = totalMin % 60
        return h > 0 ? "\(h)小时\(m)分" : "\(m)分钟"
    }
}

private struct QuietnessScoreRing: View {
    let score: Int
    let tag: String
    let accent: Color

    var body: some View {
        HStack(spacing: 8) {
            ZStack {
                Circle().stroke(DSTheme.obsidianElevated, lineWidth: 4)
                Circle()
                    .trim(from: 0, to: CGFloat(min(100, max(0, score))) / 100)
                    .stroke(accent, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                Text("\(score)").font(.system(size: 14, weight: .bold)).foregroundStyle(accent)
            }
            .frame(width: 46, height: 46)
            Text(tag).font(.system(size: 11, weight: .medium)).foregroundStyle(accent)
        }
    }
}

private struct NightTimelineView: View {
    let session: SleepSession

    var body: some View {
        let startMs = session.startedAtEpochMs
        let endMs = max(
            startMs + 60_000,
            session.endedAtEpochMs
                ?? session.clips.map { $0.capturedAtEpochMs + $0.durationMs }.max()
                ?? session.timeline.map { $0.bucketStartEpochMs + 300_000 }.max()
                ?? (startMs + 60_000)
        )
        let span = max(60_000, endMs - startMs)

        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("夜间声音能量与梦话事件时间轴").font(.system(size: 11)).foregroundStyle(DSTheme.textMuted)
                Spacer()
                Text("琥珀立柱 = 呓语事件").font(.system(size: 10)).foregroundStyle(DSTheme.warmAmber.opacity(0.85))
            }
            Canvas { context, size in
                var baseline = Path()
                baseline.move(to: CGPoint(x: 0, y: size.height - 4))
                baseline.addLine(to: CGPoint(x: size.width, y: size.height - 4))
                context.stroke(baseline, with: .color(Color(red: 30 / 255, green: 41 / 255, blue: 59 / 255)), lineWidth: 1)

                if session.timeline.count >= 2 {
                    var path = Path()
                    for (idx, bucket) in session.timeline.enumerated() {
                        let x = min(size.width, max(0, CGFloat(bucket.bucketStartEpochMs - startMs) / CGFloat(span) * size.width))
                        let norm = min(0.92, max(0.08, (bucket.peakDbfs + 75) / 60))
                        let y = size.height - 4 - CGFloat(norm) * (size.height - 10)
                        if idx == 0 { path.move(to: CGPoint(x: x, y: y)) } else { path.addLine(to: CGPoint(x: x, y: y)) }
                    }
                    context.stroke(path, with: .color(DSTheme.moonlightIndigo.opacity(0.55)), lineWidth: 1.8)
                }

                for clip in session.clips {
                    let frac = min(0.99, max(0.01, CGFloat(clip.capturedAtEpochMs - startMs) / CGFloat(span)))
                    let x = frac * size.width
                    let spikeH = CGFloat(min(1, max(0.32, clip.peakVadProb))) * (size.height - 8)
                    let color: Color = {
                        switch clip.tag {
                        case .dreamTalk: return DSTheme.warmAmber
                        case .whisper: return DSTheme.skyCyan
                        case .snoreBreath: return DSTheme.moonlightIndigo
                        case .nightNoise: return DSTheme.recordingCoral
                        }
                    }()
                    context.fill(
                        Path(roundedRect: CGRect(x: x - 2, y: size.height - 4 - spikeH, width: 4, height: spikeH), cornerRadius: 2),
                        with: .color(color)
                    )
                }
            }
            .frame(height: 54)

            HStack {
                Text(timeLabel(startMs))
                Spacer()
                Text(timeLabel(startMs + span / 2))
                Spacer()
                Text(timeLabel(endMs))
            }
            .font(.system(size: 10))
            .foregroundStyle(DSTheme.textMuted)
        }
        .padding(12)
        .background(Color(red: 5 / 255, green: 8 / 255, blue: 17 / 255))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }

    private func timeLabel(_ ms: Int64) -> String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        return f.string(from: Date(timeIntervalSince1970: Double(ms) / 1000))
    }
}

private struct ClipItemCard: View {
    let clip: SleepClip
    let isSelected: Bool
    let isPlaying: Bool
    let progress: Float
    let onPlay: () -> Void
    let onSeek: (Float) -> Void
    let onTranscribe: () -> Void
    let onStar: () -> Void
    let onShare: () -> Void
    let onDelete: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(timeText).font(.system(size: 15, weight: .semibold)).foregroundStyle(DSTheme.textPrimary)
                Text(clip.tag.label)
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(tagColor)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 2)
                    .background(tagColor.opacity(0.16))
                    .clipShape(RoundedRectangle(cornerRadius: 6))
                Text("\(durText) · VAD \(Int((clip.peakVadProb * 100).rounded()))%")
                    .font(.system(size: 11))
                    .foregroundStyle(DSTheme.textMuted)
                Spacer()
                Button(action: onStar) {
                    Image(systemName: clip.starred ? "star.fill" : "star")
                        .foregroundStyle(clip.starred ? DSTheme.warmAmber : DSTheme.textMuted)
                }
                Button(action: onShare) { Image(systemName: "square.and.arrow.up").foregroundStyle(DSTheme.textSecondary) }
                Button(action: onDelete) { Image(systemName: "trash").foregroundStyle(DSTheme.textMuted) }
            }

            HStack(spacing: 10) {
                Button(action: onPlay) {
                    Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                        .foregroundStyle(Color(red: 9 / 255, green: 13 / 255, blue: 22 / 255))
                        .frame(width: 38, height: 38)
                        .background(isPlaying ? DSTheme.warmAmber : DSTheme.moonlightIndigo)
                        .clipShape(Circle())
                }
                WaveformScrubber(bars: clip.waveformBars, progress: progress, isActive: isSelected) { frac in
                    if isSelected { onSeek(frac) } else { onPlay() }
                }
                .frame(height: 34)
            }

            HStack {
                Text(transcriptDisplay)
                    .font(.system(size: 12))
                    .foregroundStyle(transcriptColor)
                Spacer()
                if clip.transcriptState != .running {
                    Button(clip.transcriptState == .done || clip.transcriptState == .empty ? "重转" : "转写", action: onTranscribe)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(DSTheme.skyCyan)
                }
            }
            .padding(8)
            .background(Color(red: 8 / 255, green: 12 / 255, blue: 23 / 255))
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
        .padding(12)
        .background(DSTheme.obsidianElevated.opacity(0.72))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(isSelected ? DSTheme.moonlightIndigo.opacity(0.65) : DSTheme.obsidianBorder, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    private var timeText: String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        return f.string(from: Date(timeIntervalSince1970: Double(clip.capturedAtEpochMs) / 1000))
    }

    private var durText: String { String(format: "%.1fs", Float(clip.durationMs) / 1000) }

    private var tagColor: Color {
        switch clip.tag {
        case .dreamTalk: return DSTheme.warmAmber
        case .whisper: return DSTheme.skyCyan
        case .snoreBreath: return DSTheme.moonlightIndigo
        case .nightNoise: return DSTheme.recordingCoral
        }
    }

    private var transcriptDisplay: String {
        switch clip.transcriptState {
        case .done: return "「\(clip.transcript)」"
        case .running: return "离线模型正在识别梦话内容…"
        case .empty: return "未识别出清晰词句（可能为轻声呢喃或呼吸声）"
        case .failed: return "离线转写未完成，点击右侧重试"
        case .pending: return "尚未转写，点击右侧按钮离线识别文字"
        }
    }

    private var transcriptColor: Color {
        switch clip.transcriptState {
        case .done: return DSTheme.textPrimary
        case .running: return DSTheme.skyCyan
        case .failed: return DSTheme.recordingCoral
        default: return DSTheme.textMuted
        }
    }
}

private struct WaveformScrubber: View {
    let bars: [Float]
    let progress: Float
    let isActive: Bool
    let onTap: (Float) -> Void

    var body: some View {
        let display = bars.isEmpty ? Array(repeating: Float(0.22), count: 36) : bars
        GeometryReader { geo in
            Canvas { context, size in
                let n = display.count
                let slotW = size.width / CGFloat(n)
                let barW = max(2, slotW * 0.58)
                for (i, amp) in display.enumerated() {
                    let barH = max(3, size.height * CGFloat(min(1, max(0.08, amp))))
                    let x = CGFloat(i) * slotW + (slotW - barW) / 2
                    let y = (size.height - barH) / 2
                    let frac = Float(i) + 0.5
                    let color: Color
                    if isActive && frac / Float(n) <= progress {
                        color = DSTheme.warmAmber
                    } else if isActive {
                        color = DSTheme.moonlightIndigo.opacity(0.45)
                    } else {
                        color = DSTheme.moonlightIndigo.opacity(0.62)
                    }
                    context.fill(Path(roundedRect: CGRect(x: x, y: y, width: barW, height: barH), cornerRadius: barW / 2), with: .color(color))
                }
            }
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0).onEnded { value in
                onTap(Float(min(1, max(0, value.location.x / max(geo.size.width, 1)))))
            })
        }
    }
}
