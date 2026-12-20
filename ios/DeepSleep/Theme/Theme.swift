import SwiftUI

enum DSTheme {
    static let pureBlack = Color.black
    static let groupedBackground = Color(red: 8 / 255, green: 10 / 255, blue: 16 / 255)
    static let obsidianCard = Color(red: 18 / 255, green: 20 / 255, blue: 28 / 255)
    static let obsidianElevated = Color(red: 28 / 255, green: 30 / 255, blue: 40 / 255)
    static let obsidianGlass = Color(red: 22 / 255, green: 28 / 255, blue: 46 / 255)
    static let obsidianBorder = Color(red: 44 / 255, green: 48 / 255, blue: 62 / 255)
    static let hairlineGlow = Color(red: 58 / 255, green: 64 / 255, blue: 86 / 255)
    static let separator = Color.white.opacity(0.08)

    static let moonlightIndigo = Color(red: 139 / 255, green: 147 / 255, blue: 255 / 255)
    static let deepIndigo = Color(red: 86 / 255, green: 88 / 255, blue: 232 / 255)
    static let auroraTeal = Color(red: 45 / 255, green: 212 / 255, blue: 191 / 255)
    static let skyCyan = Color(red: 56 / 255, green: 189 / 255, blue: 248 / 255)
    static let warmAmber = Color(red: 251 / 255, green: 191 / 255, blue: 36 / 255)
    static let recordingCoral = Color(red: 251 / 255, green: 113 / 255, blue: 133 / 255)
    static let quietEmerald = Color(red: 52 / 255, green: 211 / 255, blue: 153 / 255)

    static let textPrimary = Color(red: 241 / 255, green: 245 / 255, blue: 249 / 255)
    static let textSecondary = Color(red: 148 / 255, green: 163 / 255, blue: 184 / 255)
    static let textMuted = Color(red: 120 / 255, green: 128 / 255, blue: 148 / 255)

    static let cardRadius: CGFloat = 16
    static let controlRadius: CGFloat = 12
}

struct DSPrimaryButtonStyle: ButtonStyle {
    var fill: Color = DSTheme.deepIndigo
    var foreground: Color = .white

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .frame(maxWidth: .infinity)
            .frame(minHeight: 50)
            .foregroundStyle(foreground)
            .background(fill.opacity(configuration.isPressed ? 0.78 : 1), in: Capsule())
            .scaleEffect(configuration.isPressed ? 0.98 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

struct DSSecondaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.semibold))
            .padding(.horizontal, 14)
            .frame(minHeight: 36)
            .foregroundStyle(DSTheme.moonlightIndigo)
            .background(DSTheme.obsidianElevated.opacity(configuration.isPressed ? 0.7 : 1), in: Capsule())
    }
}

struct DSIconButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.body.weight(.semibold))
            .frame(width: 44, height: 44)
            .foregroundStyle(DSTheme.textPrimary)
            .background(DSTheme.obsidianElevated.opacity(configuration.isPressed ? 0.7 : 1), in: Circle())
    }
}
