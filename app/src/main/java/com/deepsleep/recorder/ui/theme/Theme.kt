package com.deepsleep.recorder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Nocturnal Minimalism OLED Design System (Stitch-inspired dark craft)
val PureBlack = Color(0xFF000000)
val ObsidianCard = Color(0xFF0A0D16)
val ObsidianElevated = Color(0xFF121726)
val ObsidianGlass = Color(0xFF161C2E)
val ObsidianBorder = Color(0xFF1F293D)
val HairlineGlow = Color(0xFF2B3754)

val MoonlightIndigo = Color(0xFF8B93FF)
val DeepIndigo = Color(0xFF5658E8)
val AuroraTeal = Color(0xFF2DD4BF)
val SkyCyan = Color(0xFF38BDF8)
val WarmAmber = Color(0xFFFBBF24)
val RecordingCoral = Color(0xFFFB7185)
val QuietEmerald = Color(0xFF34D399)

val TextPrimaryNight = Color(0xFFF1F5F9)
val TextSecondaryNight = Color(0xFF94A3B8)
val TextMutedNight = Color(0xFF64748B)

private val DeepSleepColorScheme = darkColorScheme(
    primary = MoonlightIndigo,
    onPrimary = Color(0xFF070A12),
    primaryContainer = Color(0xFF1E1E4A),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = AuroraTeal,
    onSecondary = Color(0xFF042F2E),
    tertiary = WarmAmber,
    background = PureBlack,
    onBackground = TextPrimaryNight,
    surface = ObsidianCard,
    onSurface = TextPrimaryNight,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondaryNight,
    outline = ObsidianBorder,
    error = RecordingCoral
)

@Composable
fun DeepSleepTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeepSleepColorScheme,
        content = content
    )
}
