package com.tlowndes.vinylpi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Sleeve tokens, ported from app/static/app.css.
val Base = Color(0xFF0A0A0B)
val Panel = Color(0xFF131315)
val Surface = Color(0xFF1C1C1F)
val Surface2 = Color(0xFF26262A)
val TextPrimary = Color(0xFFF4F4F5)
val TextMute = Color(0xFFB4B4BB)
val TextDim = Color(0xFF8A8A93)
val Accent = Color(0xFF8FB8F0)
val Line = Color(0x14FFFFFF)
val Ok = Color(0xFF7CC48A)
val Warn = Color(0xFFFFB547)
val Bad = Color(0xFFFF8A5C)

private val SleeveDark = darkColorScheme(
    background = Base,
    surface = Panel,
    surfaceVariant = Surface,
    primary = Accent,
    onPrimary = Base,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMute,
    outline = Surface2,
    error = Bad,
)

@Composable
fun VinylPiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SleeveDark, content = content)
}
