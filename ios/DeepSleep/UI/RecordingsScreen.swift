import SwiftUI

struct RecordingsScreen: View {
    @EnvironmentObject private var viewModel: MainViewModel
    @State private var sessionPendingDelete: SleepSession?

    var body: some View {
        NavigationStack {
            Group {
                if viewModel.sessions.isEmpty {
                    ContentUnavailableView(
                        "暂无睡眠记录",
                        systemImage: "waveform",
                        description: Text("在床头监测页开始整夜监测后，捕获到的梦话和声学报告会显示在这里。")
                    )
                } else {
                    List {
                        Section {
                            Picker("筛选", selection: $viewModel.clipFilter) {
                                ForEach(ClipFilter.allCases) { filter in
                                    Text(filter.shortLabel).tag(filter)
                                }
                            }
                            .pickerStyle(.segmented)
                            .listRowBackground(Color.clear)
                            .listRowInsets(EdgeInsets(top: 8, leading: 0, bottom: 8, trailing: 0))
                        }

                        ForEach(viewModel.sessions) { session in
                            Section {
                                NightSessionReportCard(
                                    session: session,
                                    filteredClips: filtered(session),
                                    playback: viewModel.playbackState,
                                    isExportingZip: viewModel.isExportingZip,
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
                                .listRowBackground(DSTheme.obsidianCard)
                                .listRowInsets(EdgeInsets(top: 12, leading: 16, bottom: 12, trailing: 16))
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                    .contentMargins(.bottom, 28, for: .scrollContent)
                }
            }
            .background(DSTheme.pureBlack.ignoresSafeArea())
            .safeAreaInset(edge: .bottom, spacing: 0) {
                Color.clear
                    .frame(height: 18)
                    .background(DSTheme.pureBlack)
                    .accessibilityHidden(true)
            }
            .navigationTitle("声学报告")
            .navigationBarTitleDisplayMode(.large)
            .toolbarBackground(DSTheme.pureBlack, for: .navigationBar)
        }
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
                Text("将删除 \(sessionPendingDelete.sessionId) 当晚的 \(sessionPendingDelete.clips.count) 段录音和声学报告。")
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

private extension ClipFilter {
    var shortLabel: String {
        switch self {
        case .all: return "全部"
        case .dreamTalkOnly: return "梦话"
        case .withTranscript: return "转写"
        case .starred: return "收藏"
        }
    }
}

private struct NightSessionReportCard: View {
    let session: SleepSession
    let filteredClips: [SleepClip]
    let playback: PlaybackUiState
    let isExportingZip: Bool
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
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .center) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(dateTitle)
                        .font(.headline)
                        .foregroundStyle(DSTheme.textPrimary)
                    Text("\(rangeText) · \(formatMinutes(session.totalMonitoredMinutes))")
                        .font(.caption)
                        .foregroundStyle(DSTheme.textMuted)
                }
                Spacer()
                QuietnessScoreRing(score: session.quietnessScore, tag: scoreTag, accent: scoreColor)
            }

            HStack {
                mini("片段", "\(session.clips.count)")
                mini("梦话", "\(session.dreamTalkCount)")
                mini("发声", "\(session.totalClipDurationSeconds)s")
                mini("底噪", String(format: "%.0f dB", session.avgAmbientDbfs))
            }

            if !session.timeline.isEmpty || !session.clips.isEmpty {
                NightTimelineView(session: session)
            }

            HStack(spacing: 10) {
                if untranscribedCount > 0 {
                    Button("转写 \(untranscribedCount) 段", action: onTranscribeAll)
                        .buttonStyle(.bordered)
                        .buttonBorderShape(.capsule)
                        .controlSize(.small)
                        .tint(DSTheme.moonlightIndigo)
                }
                Button(isExportingZip ? "正在导出…" : "导出报告", action: onExport)
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .controlSize(.small)
                    .tint(DSTheme.moonlightIndigo)
                    .disabled(isExportingZip)
                Spacer()
                Button(role: .destructive, action: onDeleteSession) {
                    Image(systemName: "trash")
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel("删除整晚记录")
            }

            if filteredClips.isEmpty {
                Text(session.clips.isEmpty ? "本晚很安静，没有捕获到人声切片。" : "当前筛选下没有匹配的片段。")
                    .font(.footnote)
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
        return "\(start) – \(end)"
    }

    private var scoreColor: Color {
        if session.quietnessScore >= 85 { return DSTheme.quietEmerald }
        if session.quietnessScore >= 70 { return DSTheme.skyCyan }
        return DSTheme.warmAmber
    }

    private var scoreTag: String {
        if session.quietnessScore >= 88 { return "静谧" }
        if session.quietnessScore >= 72 { return "轻响" }
        return "活跃"
    }

    private var untranscribedCount: Int {
        session.clips.filter { $0.transcriptState == .pending || $0.transcriptState == .failed }.count
    }

    private func mini(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(value).font(.subheadline.weight(.semibold)).foregroundStyle(DSTheme.textPrimary)
            Text(label).font(.caption2).foregroundStyle(DSTheme.textMuted)
        }
        .frame(maxWidth: .infinity)
    }

    private func formatMinutes(_ totalMin: Int) -> String {
        if totalMin <= 0 { return "不到 1 分钟" }
        let h = totalMin / 60
        let m = totalMin % 60
        return h > 0 ? "\(h) 小时 \(m) 分" : "\(m) 分钟"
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
                Text("\(score)").font(.caption.weight(.bold)).foregroundStyle(accent)
            }
            .frame(width: 42, height: 42)
            Text(tag).font(.caption.weight(.medium)).foregroundStyle(accent)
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
            Text("夜间能量时间轴")
                .font(.caption)
                .foregroundStyle(DSTheme.textMuted)
            Canvas { context, size in
                var baseline = Path()
                baseline.move(to: CGPoint(x: 0, y: size.height - 4))
                baseline.addLine(to: CGPoint(x: size.width, y: size.height - 4))
                context.stroke(baseline, with: .color(DSTheme.separator), lineWidth: 1)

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
            .frame(height: 52)

            HStack {
                Text(timeLabel(startMs))
                Spacer()
                Text(timeLabel(startMs + span / 2))
                Spacer()
                Text(timeLabel(endMs))
            }
            .font(.caption2)
            .foregroundStyle(DSTheme.textMuted)
        }
        .padding(12)
        .background(DSTheme.obsidianElevated, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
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
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Text(timeText)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(DSTheme.textPrimary)
                Text(clip.tag.label)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(tagColor)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(tagColor.opacity(0.16), in: Capsule())
                Spacer()
                Text(durText)
                    .font(.caption)
                    .foregroundStyle(DSTheme.textMuted)
            }

            HStack(spacing: 12) {
                Button(action: onPlay) {
                    Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                }
                .buttonStyle(DSIconButtonStyle())
                .accessibilityLabel(isPlaying ? "暂停" : "播放")

                WaveformScrubber(bars: clip.waveformBars, progress: progress, isActive: isSelected) { frac in
                    if isSelected { onSeek(frac) } else { onPlay() }
                }
                .frame(height: 36)
            }

            HStack(alignment: .top) {
                Text(transcriptDisplay)
                    .font(.footnote)
                    .foregroundStyle(transcriptColor)
                Spacer()
                if clip.transcriptState != .running {
                    Button(clip.transcriptState == .done || clip.transcriptState == .empty ? "重转" : "转写", action: onTranscribe)
                        .buttonStyle(.bordered)
                        .buttonBorderShape(.capsule)
                        .controlSize(.small)
                        .tint(DSTheme.moonlightIndigo)
                }
            }

            HStack(spacing: 4) {
                Button(action: onStar) {
                    Image(systemName: clip.starred ? "star.fill" : "star")
                }
                .foregroundStyle(clip.starred ? DSTheme.warmAmber : DSTheme.textMuted)
                .frame(width: 44, height: 44)
                .accessibilityLabel(clip.starred ? "取消收藏" : "收藏")
                Button(action: onShare) {
                    Image(systemName: "square.and.arrow.up")
                }
                .foregroundStyle(DSTheme.textSecondary)
                .frame(width: 44, height: 44)
                .accessibilityLabel("分享片段")
                Button(role: .destructive, action: onDelete) {
                    Image(systemName: "trash")
                }
                .foregroundStyle(DSTheme.textMuted)
                .frame(width: 44, height: 44)
                .accessibilityLabel("删除片段")
                Spacer()
            }
            .buttonStyle(.borderless)
        }
        .padding(12)
        .background(DSTheme.obsidianElevated, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(isSelected ? DSTheme.moonlightIndigo.opacity(0.7) : Color.clear, lineWidth: 1)
        )
        .contextMenu {
            Button(clip.starred ? "取消收藏" : "收藏", systemImage: clip.starred ? "star.slash" : "star", action: onStar)
            Button("分享", systemImage: "square.and.arrow.up", action: onShare)
            Button("删除", systemImage: "trash", role: .destructive, action: onDelete)
        }
    }

    private var timeText: String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        return f.string(from: Date(timeIntervalSince1970: Double(clip.capturedAtEpochMs) / 1000))
    }

    private var durText: String { String(format: "%.1f 秒", Float(clip.durationMs) / 1000) }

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
        case .done: return clip.transcript
        case .running: return "正在识别这段梦话…"
        case .empty: return "没有识别出清晰词句"
        case .failed: return "转写未完成，可重试"
        case .pending: return "尚未转写"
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
