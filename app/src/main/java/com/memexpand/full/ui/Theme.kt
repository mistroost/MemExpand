package com.memexpand.full.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.memexpand.full.Accent

/** Full MIUI / HyperOS inspired palette, supports light/dark and 5 accent colors. */
data class MiPalette(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val track: Color,
    val accent: Color,
    val accentBright: Color,
    val accentDeep: Color,
    val accentSoft: Color,
    val orange: Color,
    val orangeDeep: Color,
    val orangeSoft: Color,
    val orangeText: Color,
    val green: Color,
    val greenSoft: Color,
    val red: Color,
    val redSoft: Color,
    val redText: Color,
    val ringIdle: List<Color>,
    val ringWarn: List<Color>,
    val ringExpanded: List<Color>,
    val onAccent: Color = Color.White
)

private fun blend(base: Color, overlay: Color, fraction: Float): Color = lerp(base, overlay, fraction)

fun paletteFor(dark: Boolean, accent: Accent): MiPalette {
    val a = Color(accent.primary)
    val ab = Color(accent.bright)
    val ad = Color(accent.deep)
    return if (dark) {
        val card = Color(0xFF1C1E23)
        val alt = Color(0xFF262930)
        val o = Color(0xFFFF8A2B)
        val g = Color(0xFF2FD07A)
        val r = Color(0xFFFF5C52)
        MiPalette(
            dark = true,
            bg = Color(0xFF0F1115),
            card = card,
            cardAlt = alt,
            text = Color(0xFFF1F3F6),
            textSecondary = Color(0xFF9AA1AD),
            textTertiary = Color(0xFF6D7480),
            divider = Color(0xFF2A2D35),
            track = Color(0xFF2A2D35),
            accent = a,
            accentBright = ab,
            accentDeep = ad,
            accentSoft = blend(alt, a, 0.24f),
            orange = o,
            orangeDeep = Color(0xFFFF6B1A),
            orangeSoft = blend(alt, o, 0.20f),
            orangeText = Color(0xFFFFB77A),
            green = g,
            greenSoft = blend(alt, g, 0.18f),
            red = r,
            redSoft = blend(alt, r, 0.20f),
            redText = Color(0xFFFF8A82),
            ringIdle = listOf(ab, a, ad),
            ringWarn = listOf(Color(0xFFFFB13B), o, Color(0xFFFFC44D)),
            ringExpanded = listOf(Color(0xFFFF9A3D), Color(0xFFFF6B1A), Color(0xFFFF7A45))
        )
    } else {
        MiPalette(
            dark = false,
            bg = Color(0xFFF4F5F7),
            card = Color(0xFFFFFFFF),
            cardAlt = Color(0xFFF4F5F7),
            text = Color(0xFF16181D),
            textSecondary = Color(0xFF878D99),
            textTertiary = Color(0xFFB2B7C0),
            divider = Color(0xFFF0F1F5),
            track = Color(0xFFEDF0F5),
            accent = a,
            accentBright = ab,
            accentDeep = ad,
            accentSoft = blend(Color.White, a, 0.10f),
            orange = Color(0xFFFF6900),
            orangeDeep = Color(0xFFFF5A1F),
            orangeSoft = Color(0xFFFFF3E8),
            orangeText = Color(0xFF8A4A00),
            green = Color(0xFF00B85C),
            greenSoft = Color(0xFFE7F8EF),
            red = Color(0xFFFF3B30),
            redSoft = Color(0xFFFFECEB),
            redText = Color(0xFFD22B21),
            ringIdle = listOf(ab, a, ad),
            ringWarn = listOf(Color(0xFFFFB13B), Color(0xFFFF6900), Color(0xFFFFC44D)),
            ringExpanded = listOf(Color(0xFFFF9A3D), Color(0xFFFF5A1F), Color(0xFFFF7A45))
        )
    }
}

val LocalMiPalette = staticCompositionLocalOf { paletteFor(false, Accent.BLUE) }

object MiTheme {
    val colors: MiPalette
        @Composable get() = LocalMiPalette.current
}