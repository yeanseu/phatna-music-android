package com.phatna.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B1020)
val SurfaceCard = Color(0xFF141B31)
val SurfaceCardActive = Color(0xFF1E2949)
val BorderColor = Color(0xFF28365C)
val TextPrimary = Color(0xFFF8FAFC)
val TextMuted = Color(0xFFB6C2D6)
val AccentPurple = Color(0xFF8B5CF6)
val AccentCyan = Color(0xFF06B6D4)
val SuccessGreen = Color(0xFF22C55E)
val DangerRed = Color(0xFFF87171)

private val PhatnaDarkColors = darkColorScheme(
    primary = AccentPurple,
    secondary = AccentCyan,
    background = BgDark,
    surface = SurfaceCard,
    surfaceVariant = SurfaceCardActive,
    onPrimary = Color.White,
    onSecondary = Color(0xFF031720),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted,
    error = DangerRed
)

@Composable
fun PhatnaMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhatnaDarkColors,
        content = content
    )
}
