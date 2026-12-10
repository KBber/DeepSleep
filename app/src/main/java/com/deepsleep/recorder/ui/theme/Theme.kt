package com.deepsleep.recorder.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PureBlack = Color(0xFF000000)
val ObsidianCard = Color(0xFF0B0F19)
val ObsidianElevated = Color(0xFF131A2A)
val ObsidianBorder = Color(0xFF1E293B)

val MoonlightIndigo = Color(0xFF818CF8)
val DeepIndigo = Color(0xFF4F46E5)
val SkyCyan = Color(0xFF38BDF8)
val WarmAmber = Color(0xFFF59E0B)
val RecordingCoral = Color(0xFFFB7185)
val QuietEmerald = Color(0xFF34D399)

val TextPrimaryNight = Color(0xFFE2E8F0)
val TextSecondaryNight = Color(0xFF94A3B8)
val TextMutedNight = Color(0xFF64748B)

private val DeepSleepColorScheme = darkColorScheme(
    primary = MoonlightIndigo,
    onPrimary = Color(0xFF090D16),
    primaryContainer = Color(0xFF1E1B4B),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = SkyCyan,
    onSecondary = Color(0xFF082F49),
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
