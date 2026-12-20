import SwiftUI
import UIKit

struct RootView: View {
    @EnvironmentObject private var viewModel: MainViewModel
    @State private var selectedTab = 0

    var body: some View {
        Group {
            if viewModel.isOledClockMode {
                OledClockOverlay(monitorState: viewModel.monitorState) {
                    viewModel.setOledClockMode(false)
                }
            } else {
                TabView(selection: $selectedTab) {
                    MonitorScreen()
                        .tabItem { Label("床头监测", systemImage: "waveform") }
                        .tag(0)
                    RecordingsScreen()
                        .tabItem { Label("声学报告", systemImage: "chart.xyaxis.line") }
                        .badge(viewModel.sessions.reduce(0) { $0 + $1.clips.count })
                        .tag(1)
                }
                .tint(DSTheme.moonlightIndigo)
            }
        }
        .background(DSTheme.pureBlack.ignoresSafeArea())
        .sheet(isPresented: $viewModel.showShareSheet) {
            ShareSheet(items: viewModel.shareItems)
        }
        .alert("提示", isPresented: Binding(
            get: { viewModel.toastMessage != nil },
            set: { if !$0 { viewModel.toastMessage = nil } }
        )) {
            Button("好", role: .cancel) { viewModel.toastMessage = nil }
        } message: {
            Text(viewModel.toastMessage ?? "")
        }
        .onAppear {
            UITabBar.appearance().backgroundColor = UIColor(DSTheme.obsidianCard)
            UITabBar.appearance().barTintColor = UIColor(DSTheme.obsidianCard)
        }
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
