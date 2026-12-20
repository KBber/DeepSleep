import Combine
import SwiftUI

struct OledClockOverlay: View {
    let monitorState: LiveMonitorState
    let onExit: () -> Void

    @State private var now = Date()
    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    var body: some View {
        let minuteTick = now.timeIntervalSince1970 / 60
        let shiftX = sin(minuteTick * 0.55) * 26
        let shiftY = cos(minuteTick * 0.37) * 42
        let isRecording = monitorState.segmenterState == .recording

        ZStack {
            DSTheme.pureBlack.ignoresSafeArea()
            VStack(spacing: 10) {
                Text(timeString)
                    .font(.system(size: 84, weight: .ultraLight, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(Color(red: 120 / 255, green: 113 / 255, blue: 108 / 255).opacity(0.72))
                Text(dateString)
                    .font(.subheadline)
                    .foregroundStyle(Color(red: 87 / 255, green: 83 / 255, blue: 78 / 255).opacity(0.62))

                Label(statusText(isRecording: isRecording), systemImage: "waveform")
                    .font(.caption)
                    .foregroundStyle(dotColor(isRecording: isRecording))
                    .padding(.top, 16)

                Text("轻点两下或长按返回")
                    .font(.caption2)
                    .foregroundStyle(Color(red: 63 / 255, green: 63 / 255, blue: 70 / 255).opacity(0.55))
                    .padding(.top, 28)
            }
            .offset(x: shiftX, y: shiftY)
            .padding(24)
        }
        .contentShape(Rectangle())
        .onTapGesture(count: 2, perform: onExit)
        .onLongPressGesture(perform: onExit)
        .onReceive(timer) { now = $0 }
        .statusBarHidden(true)
        .accessibilityAddTraits(.isButton)
        .accessibilityLabel("夜间时钟，双击返回")
        .accessibilityAction(.default, onExit)
    }

    private var timeString: String {
        let f = DateFormatter()
        f.dateFormat = "HH:mm"
        return f.string(from: now)
    }

    private var dateString: String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "zh_CN")
        f.dateFormat = "MM月dd日 EEEE"
        return f.string(from: now)
    }

    private func statusText(isRecording: Bool) -> String {
        if !monitorState.isMonitoring { return "待机未监听" }
        if isRecording { return "正在记录 · 本晚 \(monitorState.capturedClipsCount) 段" }
        return "静默守护中 · 本晚 \(monitorState.capturedClipsCount) 段"
    }

    private func dotColor(isRecording: Bool) -> Color {
        if !monitorState.isMonitoring { return Color(red: 68 / 255, green: 64 / 255, blue: 60 / 255) }
        if isRecording { return DSTheme.warmAmber.opacity(0.78) }
        return Color(red: 99 / 255, green: 102 / 255, blue: 241 / 255).opacity(0.62)
    }
}
