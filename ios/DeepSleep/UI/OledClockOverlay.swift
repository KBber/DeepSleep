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
            VStack(spacing: 8) {
                Text(timeString)
                    .font(.system(size: 84, weight: .ultraLight))
                    .tracking(2)
                    .foregroundStyle(Color(red: 120 / 255, green: 113 / 255, blue: 108 / 255).opacity(0.68))
                Text(dateString)
                    .font(.system(size: 14))
                    .foregroundStyle(Color(red: 87 / 255, green: 83 / 255, blue: 78 / 255).opacity(0.62))

                HStack(spacing: 8) {
                    Circle()
                        .fill(dotColor(isRecording: isRecording))
                        .frame(width: 7, height: 7)
                    Text(statusText(isRecording: isRecording))
                        .font(.system(size: 12))
                        .foregroundStyle(Color(red: 87 / 255, green: 83 / 255, blue: 78 / 255).opacity(0.62))
                }
                .padding(.top, 14)

                Text("双击或长按屏幕任意处返回")
                    .font(.system(size: 11))
                    .foregroundStyle(Color(red: 63 / 255, green: 63 / 255, blue: 70 / 255).opacity(0.55))
                    .padding(.top, 26)
            }
            .offset(x: shiftX, y: shiftY)
            .padding(24)
        }
        .contentShape(Rectangle())
        .onTapGesture(count: 2, perform: onExit)
        .onLongPressGesture(perform: onExit)
        .onReceive(timer) { now = $0 }
        .statusBarHidden(true)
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
        if isRecording { return "捕获声音切片中 · 本晚 \(monitorState.capturedClipsCount) 段" }
        return "端侧静默守护中 · 本晚 \(monitorState.capturedClipsCount) 段"
    }

    private func dotColor(isRecording: Bool) -> Color {
        if !monitorState.isMonitoring { return Color(red: 68 / 255, green: 64 / 255, blue: 60 / 255) }
        if isRecording { return DSTheme.warmAmber.opacity(0.78) }
        return Color(red: 99 / 255, green: 102 / 255, blue: 241 / 255).opacity(0.55)
    }
}
