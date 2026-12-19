package dev.vitals.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Soft tinted "studio" tiles: each subsystem owns one hue; tile = hue at low alpha over the surface. */
data class Palette(
    val bg: Color, val surface: Color, val text: Color, val sub: Color,
    val cpu: Color, val gpu: Color, val mem: Color, val net: Color, val disk: Color, val bat: Color, val alarm: Color,
    val dark: Boolean,
)

val DarkPalette = Palette(
    bg = Color(0xFF0B0E14), surface = Color(0xFF141922), text = Color(0xFFF2F5FA), sub = Color(0xFF8B95A7),
    cpu = Color(0xFF6EA8FF), gpu = Color(0xFF58E0A8), mem = Color(0xFFFFC56B), net = Color(0xFF5CD6E6),
    disk = Color(0xFFB794FF), bat = Color(0xFFFF8FB1), alarm = Color(0xFFFF4D4D), dark = true,
)
val LightPalette = Palette(
    bg = Color(0xFFF3F5F9), surface = Color(0xFFFFFFFF), text = Color(0xFF111827), sub = Color(0xFF6B7280),
    cpu = Color(0xFF2F6FE0), gpu = Color(0xFF12A56E), mem = Color(0xFFD98A00), net = Color(0xFF0E9CB0),
    disk = Color(0xFF7C4DDB), bat = Color(0xFFD9457A), alarm = Color(0xFFD92D2D), dark = false,
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

@Composable
fun VitalsTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(background = p.bg, surface = p.surface, primary = p.cpu, onSurface = p.text, onBackground = p.text)
    else lightColorScheme(background = p.bg, surface = p.surface, primary = p.cpu, onSurface = p.text, onBackground = p.text)
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
