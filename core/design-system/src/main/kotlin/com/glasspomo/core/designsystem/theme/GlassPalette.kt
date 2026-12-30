package com.glasspomo.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class GlassPomoThemeStyle {
    AURORA,
    OBSIDIAN,
    MOONWALKER,
    TERMINAL,
    EMBER,
    VOLT,
    CITRUS,
    SUNSET,
    LAGOON,
    IRIS,
    COBALT,
}

fun GlassPomoThemeStyle.paletteFor(dark: Boolean): GlassPalette = when (this) {
    GlassPomoThemeStyle.AURORA -> if (dark) DarkGlassPalette else LightGlassPalette
    GlassPomoThemeStyle.OBSIDIAN -> if (dark) ObsidianGlassPalette else ObsidianLightGlassPalette
    GlassPomoThemeStyle.MOONWALKER -> if (dark) MoonwalkerDarkPalette else MoonwalkerLightPalette
    GlassPomoThemeStyle.TERMINAL -> if (dark) TerminalDarkPalette else TerminalLightPalette
    GlassPomoThemeStyle.EMBER -> if (dark) EmberDarkPalette else EmberLightPalette
    GlassPomoThemeStyle.VOLT -> if (dark) VoltDarkPalette else VoltLightPalette
    GlassPomoThemeStyle.CITRUS -> if (dark) CitrusDarkPalette else CitrusLightPalette
    GlassPomoThemeStyle.SUNSET -> if (dark) SunsetDarkPalette else SunsetLightPalette
    GlassPomoThemeStyle.LAGOON -> if (dark) LagoonDarkPalette else LagoonLightPalette
    GlassPomoThemeStyle.IRIS -> if (dark) IrisDarkPalette else IrisLightPalette
    GlassPomoThemeStyle.COBALT -> if (dark) CobaltDarkPalette else CobaltLightPalette
}

@Immutable
data class GlassPalette(
    val background: Color,
    val blobA: Color,
    val blobB: Color,
    val blobC: Color,
    val blobD: Color,
    val content: Color,
    val contentMuted: Color,
    val contentFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val prominentAccent: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val destructive: Color,
    val onDestructive: Color,
    val cardSubtle: Color,
    val divider: Color,
    val track: Color,
    val isDark: Boolean,
)

val DarkGlassPalette = GlassPalette(
    background = Color(0xFF020A14),
    blobA = Color(0xFF0A3E6E),
    blobB = Color(0xFF0E6BA8),
    blobC = Color(0xFF38BDF8),
    blobD = Color(0xFF0EA5E9),
    content = Color(0xFFF4F7FF),
    contentMuted = Color(0xFFA9B5D6),
    contentFaint = Color(0xFF6F7C9E),
    accent = Color(0xFF7DD3FC),
    onAccent = Color(0xFF04121F),
    prominentAccent = Color(0xFF0284C7),
    accentSecondary = Color(0xFF38BDF8),
    accentTertiary = Color(0xFF7DD3FC),
    destructive = Color(0xFFFF453A),
    onDestructive = Color.White,
    cardSubtle = Color.White.copy(alpha = 0.05f),
    divider = Color.White.copy(alpha = 0.10f),
    track = Color.White.copy(alpha = 0.07f),
    isDark = true,
)

val LightGlassPalette = GlassPalette(
    background = Color(0xFFE8F4FF),
    blobA = Color(0xFF81C7F5),
    blobB = Color(0xFF38BDF8),
    blobC = Color(0xFFBAE6FD),
    blobD = Color(0xFF7DD3FC),
    content = Color(0xFF0B1228),
    contentMuted = Color(0xFF47537A),
    contentFaint = Color(0xFF7C88AB),
    accent = Color(0xFF0284C7),
    onAccent = Color.White,
    prominentAccent = Color(0xFF0284C7),
    accentSecondary = Color(0xFF38BDF8),
    accentTertiary = Color(0xFF0EA5E9),
    destructive = Color(0xFFFF383C),
    onDestructive = Color.White,
    cardSubtle = Color(0xFF0B1228).copy(alpha = 0.045f),
    divider = Color(0xFF0B1228).copy(alpha = 0.10f),
    track = Color(0xFF0B1228).copy(alpha = 0.06f),
    isDark = false,
)

/**
 * Obsidian Minimal OLED theme modeled after the dark stopwatch reference:
 * pure #000000 background with a deep midnight-navy to royal-violet central aura,
 * dark charcoal & muted indigo circular controls, and neutral dark glass.
 */
val ObsidianGlassPalette = GlassPalette(
    background = Color(0xFF000000),
    blobA = Color(0xFF0A144D),
    blobB = Color(0xFF1A175E),
    blobC = Color(0xFF39106E),
    blobD = Color(0xFF24124D),
    content = Color(0xFFFFFFFF),
    contentMuted = Color(0xFF9EA6C4),
    contentFaint = Color(0xFF636B88),
    accent = Color(0xFF8C93FF),
    onAccent = Color.White,
    prominentAccent = Color(0xFF474B7E),
    accentSecondary = Color(0xFFA78BFA),
    accentTertiary = Color(0xFF6EE7B7),
    destructive = Color(0xFFFF453A),
    onDestructive = Color.White,
    cardSubtle = Color.White.copy(alpha = 0.045f),
    divider = Color.White.copy(alpha = 0.10f),
    track = Color.White.copy(alpha = 0.08f),
    isDark = true,
)

val ObsidianLightGlassPalette = GlassPalette(
    background = Color(0xFFF4F1FC),
    blobA = Color(0xFFB8C4F6),
    blobB = Color(0xFFD8C8F7),
    blobC = Color(0xFFC2E4E5),
    blobD = Color(0xFFF1D5E6),
    content = Color(0xFF171525),
    contentMuted = Color(0xFF55536B),
    contentFaint = Color(0xFF838096),
    accent = Color(0xFF5547B8),
    onAccent = Color.White,
    prominentAccent = Color(0xFF6255C5),
    accentSecondary = Color(0xFF7A54B8),
    accentTertiary = Color(0xFF268E83),
    destructive = Color(0xFFBA1A1A),
    onDestructive = Color.White,
    cardSubtle = Color(0xFF171525).copy(alpha = 0.045f),
    divider = Color(0xFF171525).copy(alpha = 0.12f),
    track = Color(0xFF171525).copy(alpha = 0.07f),
    isDark = false,
)

private fun darkGradientPalette(
    background: Color,
    blobA: Color,
    blobB: Color,
    blobC: Color,
    blobD: Color,
    accent: Color,
    prominent: Color,
    accentSecondary: Color = accent,
    accentTertiary: Color = accent,
    content: Color = Color(0xFFF7F8FB),
    contentMuted: Color = Color(0xFFB0B6C3),
    contentFaint: Color = Color(0xFF7A8090),
) = GlassPalette(
    background = background,
    blobA = blobA,
    blobB = blobB,
    blobC = blobC,
    blobD = blobD,
    content = content,
    contentMuted = contentMuted,
    contentFaint = contentFaint,
    accent = accent,
    onAccent = Color(0xFF071018),
    prominentAccent = prominent,
    accentSecondary = accentSecondary,
    accentTertiary = accentTertiary,
    destructive = Color(0xFFFF453A),
    onDestructive = Color.White,
    cardSubtle = Color.White.copy(alpha = 0.05f),
    divider = Color.White.copy(alpha = 0.10f),
    track = Color.White.copy(alpha = 0.07f),
    isDark = true,
)

private fun lightGradientPalette(
    background: Color,
    blobA: Color,
    blobB: Color,
    blobC: Color,
    blobD: Color,
    accent: Color,
    prominent: Color,
    accentSecondary: Color = accent,
    accentTertiary: Color = accent,
    content: Color = Color(0xFF141720),
    contentMuted: Color = Color(0xFF4B5060),
    contentFaint: Color = Color(0xFF7A8090),
) = GlassPalette(
    background = background,
    blobA = blobA,
    blobB = blobB,
    blobC = blobC,
    blobD = blobD,
    content = content,
    contentMuted = contentMuted,
    contentFaint = contentFaint,
    accent = accent,
    onAccent = Color.White,
    prominentAccent = prominent,
    accentSecondary = accentSecondary,
    accentTertiary = accentTertiary,
    destructive = Color(0xFFBA1A1A),
    onDestructive = Color.White,
    cardSubtle = content.copy(alpha = 0.05f),
    divider = content.copy(alpha = 0.11f),
    track = content.copy(alpha = 0.07f),
    isDark = false,
)

// Moonwalker: #152331 -> #000000
val MoonwalkerDarkPalette = darkGradientPalette(
    background = Color(0xFF000000),
    blobA = Color(0xFF152331),
    blobB = Color(0xFF1D3A4E),
    blobC = Color(0xFF27536F),
    blobD = Color(0xFF0E1A24),
    accent = Color(0xFF9BD7EA),
    prominent = Color(0xFF1E4258),
    accentSecondary = Color(0xFF5FB3D1),
    accentTertiary = Color(0xFF7DD3FC),
    content = Color(0xFFEEF4F8),
    contentMuted = Color(0xFF9FB2BE),
    contentFaint = Color(0xFF667885),
)

val MoonwalkerLightPalette = lightGradientPalette(
    background = Color(0xFFEEF4F8),
    blobA = Color(0xFFB9D4E2),
    blobB = Color(0xFF94BED4),
    blobC = Color(0xFFD6E8F1),
    blobD = Color(0xFFA9CBDD),
    accent = Color(0xFF1E4E66),
    prominent = Color(0xFF1F4C63),
    accentSecondary = Color(0xFF2E6E8A),
    accentTertiary = Color(0xFF0E7490),
    content = Color(0xFF0C1820),
    contentMuted = Color(0xFF445866),
    contentFaint = Color(0xFF748795),
)

// Terminal: #000000 -> #0F9B0F
val TerminalDarkPalette = darkGradientPalette(
    background = Color(0xFF000000),
    blobA = Color(0xFF074D07),
    blobB = Color(0xFF0C7A0C),
    blobC = Color(0xFF0F9B0F),
    blobD = Color(0xFF032B03),
    accent = Color(0xFF4ADE80),
    prominent = Color(0xFF0F7A0F),
    accentSecondary = Color(0xFF22C55E),
    accentTertiary = Color(0xFF86EFAC),
    content = Color(0xFFEAF7EC),
    contentMuted = Color(0xFFA0C4A6),
    contentFaint = Color(0xFF62806A),
)

val TerminalLightPalette = lightGradientPalette(
    background = Color(0xFFEDF8EE),
    blobA = Color(0xFF7FD98A),
    blobB = Color(0xFFA7E8AE),
    blobC = Color(0xFF4CC45F),
    blobD = Color(0xFFC8F2CC),
    accent = Color(0xFF0B7A22),
    prominent = Color(0xFF0E8A1E),
    accentSecondary = Color(0xFF16A34A),
    accentTertiary = Color(0xFF15803D),
    content = Color(0xFF0A1F0E),
    contentMuted = Color(0xFF42604A),
    contentFaint = Color(0xFF748C7A),
)

// Ember: #8E0E00 -> #1F1C18
val EmberDarkPalette = darkGradientPalette(
    background = Color(0xFF14100E),
    blobA = Color(0xFF5E0900),
    blobB = Color(0xFF8E0E00),
    blobC = Color(0xFFC21807),
    blobD = Color(0xFF3A0B06),
    accent = Color(0xFFFF9B8A),
    prominent = Color(0xFF9B1206),
    accentSecondary = Color(0xFFFF6B57),
    accentTertiary = Color(0xFFFFB4A8),
    content = Color(0xFFFFF3F0),
    contentMuted = Color(0xFFCDB4AE),
    contentFaint = Color(0xFF8F7A75),
)

val EmberLightPalette = lightGradientPalette(
    background = Color(0xFFFDF1ED),
    blobA = Color(0xFFF7B3A6),
    blobB = Color(0xFFFBD3C9),
    blobC = Color(0xFFE87462),
    blobD = Color(0xFFFDE2DA),
    accent = Color(0xFFB3160A),
    prominent = Color(0xFF8E0E00),
    accentSecondary = Color(0xFFD93A2B),
    accentTertiary = Color(0xFFE0533F),
    content = Color(0xFF2A100C),
    contentMuted = Color(0xFF6E4A43),
    contentFaint = Color(0xFFA0837C),
)

// Volt: #FFE600 -> #111111
val VoltDarkPalette = darkGradientPalette(
    background = Color(0xFF111111),
    blobA = Color(0xFF6E5C00),
    blobB = Color(0xFFA88E00),
    blobC = Color(0xFFFFE600),
    blobD = Color(0xFF3A3300),
    accent = Color(0xFFFFE600),
    prominent = Color(0xFFB59F00),
    accentSecondary = Color(0xFFFFF176),
    accentTertiary = Color(0xFFFDE047),
    content = Color(0xFFFFFBEB),
    contentMuted = Color(0xFFD6CFA0),
    contentFaint = Color(0xFF948C62),
)

val VoltLightPalette = lightGradientPalette(
    background = Color(0xFFFFFBE0),
    blobA = Color(0xFFFFE95C),
    blobB = Color(0xFFFFF3A6),
    blobC = Color(0xFFFFD600),
    blobD = Color(0xFFFFF7C2),
    accent = Color(0xFF7A6400),
    prominent = Color(0xFF8A7300),
    accentSecondary = Color(0xFFC9A800),
    accentTertiary = Color(0xFFB58900),
    content = Color(0xFF1C1A0A),
    contentMuted = Color(0xFF5C5630),
    contentFaint = Color(0xFF8C8658),
)

// Citrus: #FFD93D -> #FF8C42
val CitrusDarkPalette = darkGradientPalette(
    background = Color(0xFF1A1206),
    blobA = Color(0xFF9C6A0A),
    blobB = Color(0xFFD99A1E),
    blobC = Color(0xFFFF8C42),
    blobD = Color(0xFF6B3D0A),
    accent = Color(0xFFFFD93D),
    prominent = Color(0xFFB36A12),
    accentSecondary = Color(0xFFFFA94D),
    accentTertiary = Color(0xFFFFC857),
    content = Color(0xFFFFF9F0),
    contentMuted = Color(0xFFD8C4A4),
    contentFaint = Color(0xFF988262),
)

val CitrusLightPalette = lightGradientPalette(
    background = Color(0xFFFFF8E8),
    blobA = Color(0xFFFFD93D),
    blobB = Color(0xFFFFE9A8),
    blobC = Color(0xFFFF8C42),
    blobD = Color(0xFFFFC078),
    accent = Color(0xFFA85A00),
    prominent = Color(0xFFC77A12),
    accentSecondary = Color(0xFFE08A00),
    accentTertiary = Color(0xFFD97706),
    content = Color(0xFF24180A),
    contentMuted = Color(0xFF6B5333),
    contentFaint = Color(0xFF9C845E),
)

// Sunset: #FFB86B -> #FF5FA2
val SunsetDarkPalette = darkGradientPalette(
    background = Color(0xFF1C0E1A),
    blobA = Color(0xFF7A2E5C),
    blobB = Color(0xFFC2407F),
    blobC = Color(0xFFFFB86B),
    blobD = Color(0xFF4D1A3A),
    accent = Color(0xFFFFB3D1),
    prominent = Color(0xFFA8326B),
    accentSecondary = Color(0xFFFF8FB8),
    accentTertiary = Color(0xFFFFB86B),
    content = Color(0xFFFFF4F8),
    contentMuted = Color(0xFFD0B4C6),
    contentFaint = Color(0xFF94788C),
)

val SunsetLightPalette = lightGradientPalette(
    background = Color(0xFFFFF1F5),
    blobA = Color(0xFFFFC2A0),
    blobB = Color(0xFFFFD3E2),
    blobC = Color(0xFFFF9BC0),
    blobD = Color(0xFFFFE0C2),
    accent = Color(0xFFB02A6A),
    prominent = Color(0xFFC13B7E),
    accentSecondary = Color(0xFFD9528F),
    accentTertiary = Color(0xFFD97706),
    content = Color(0xFF26121C),
    contentMuted = Color(0xFF6E4658),
    contentFaint = Color(0xFFA07C8E),
)

// Lagoon: #5FD3A6 -> #0E8F8F
val LagoonDarkPalette = darkGradientPalette(
    background = Color(0xFF041A1A),
    blobA = Color(0xFF0A5656),
    blobB = Color(0xFF0E8F8F),
    blobC = Color(0xFF5FD3A6),
    blobD = Color(0xFF0A4A4A),
    accent = Color(0xFF6EE7C8),
    prominent = Color(0xFF0F7A72),
    accentSecondary = Color(0xFF5FD3A6),
    accentTertiary = Color(0xFF2DD4BF),
    content = Color(0xFFEFFBF7),
    contentMuted = Color(0xFFA3C9C2),
    contentFaint = Color(0xFF678F88),
)

val LagoonLightPalette = lightGradientPalette(
    background = Color(0xFFECFBF6),
    blobA = Color(0xFF9EE8C9),
    blobB = Color(0xFFB7F1DA),
    blobC = Color(0xFF5FD3A6),
    blobD = Color(0xFFC9F5E6),
    accent = Color(0xFF0B7A70),
    prominent = Color(0xFF0E8F8F),
    accentSecondary = Color(0xFF0E9F86),
    accentTertiary = Color(0xFF0D9488),
    content = Color(0xFF08211C),
    contentMuted = Color(0xFF3D635C),
    contentFaint = Color(0xFF72918A),
)

// Iris: #8B5CF6 -> #EC4899
val IrisDarkPalette = darkGradientPalette(
    background = Color(0xFF140B22),
    blobA = Color(0xFF4C1D95),
    blobB = Color(0xFF8B5CF6),
    blobC = Color(0xFFEC4899),
    blobD = Color(0xFF3B0F52),
    accent = Color(0xFFD8B4FE),
    prominent = Color(0xFF7C3AED),
    accentSecondary = Color(0xFFC084FC),
    accentTertiary = Color(0xFFF472B6),
    content = Color(0xFFF8F1FF),
    contentMuted = Color(0xFFC6B4D9),
    contentFaint = Color(0xFF8A779E),
)

val IrisLightPalette = lightGradientPalette(
    background = Color(0xFFF8F1FF),
    blobA = Color(0xFFC4B5FD),
    blobB = Color(0xFFE9D5FF),
    blobC = Color(0xFFF9A8D4),
    blobD = Color(0xFFDDD6FE),
    accent = Color(0xFF6D28D9),
    prominent = Color(0xFF7C3AED),
    accentSecondary = Color(0xFFA855F7),
    accentTertiary = Color(0xFFDB2777),
    content = Color(0xFF1D1230),
    contentMuted = Color(0xFF56446E),
    contentFaint = Color(0xFF8C7BA3),
)

// Cobalt: #4F7FD9 -> #1B2A6B
val CobaltDarkPalette = darkGradientPalette(
    background = Color(0xFF070D22),
    blobA = Color(0xFF1B2A6B),
    blobB = Color(0xFF2B4C9B),
    blobC = Color(0xFF4F7FD9),
    blobD = Color(0xFF162255),
    accent = Color(0xFF9DBAFF),
    prominent = Color(0xFF2F5BB8),
    accentSecondary = Color(0xFF6E9BEE),
    accentTertiary = Color(0xFF8FB6FF),
    content = Color(0xFFF0F5FF),
    contentMuted = Color(0xFFA8B8DC),
    contentFaint = Color(0xFF6D7EA6),
)

val CobaltLightPalette = lightGradientPalette(
    background = Color(0xFFEEF3FF),
    blobA = Color(0xFFA9C1F5),
    blobB = Color(0xFFC7D8FB),
    blobC = Color(0xFF7EA2E8),
    blobD = Color(0xFFD8E4FD),
    accent = Color(0xFF254AA5),
    prominent = Color(0xFF3B67C4),
    accentSecondary = Color(0xFF4F7FD9),
    accentTertiary = Color(0xFF3B82F6),
    content = Color(0xFF0C1630),
    contentMuted = Color(0xFF45557A),
    contentFaint = Color(0xFF7C8BAE),
)
