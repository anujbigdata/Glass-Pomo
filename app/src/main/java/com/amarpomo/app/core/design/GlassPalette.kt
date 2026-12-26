package com.amarpomo.app.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Colors that are not part of Material 3's ColorScheme: the animated ambient
 * background blobs, the glass surface tint, text colors that hold over glass,
 * and accent colors used by charts and the timer ring.
 */
@Immutable
data class GlassPalette(
    val background: Color,
    val blobA: Color,
    val blobB: Color,
    val blobC: Color,
    val blobD: Color,
    val glassTint: Color,
    val glassTintStrong: Color,
    val rimColor: Color,
    val content: Color,
    val contentMuted: Color,
    val contentFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val cardSubtle: Color,
    val divider: Color,
    val track: Color,
    val isDark: Boolean,
)

val DarkGlassPalette = GlassPalette(
    background = Color(0xFF060917),
    blobA = Color(0xFF4F46E5), // indigo
    blobB = Color(0xFF0EA5E9), // sky
    blobC = Color(0xFF14B8A6), // teal
    blobD = Color(0xFFDB2777), // rose
    glassTint = Color(0xFFEEF2FF).copy(alpha = 0.10f), // translucent neutral-white
    glassTintStrong = Color(0xFFEEF2FF).copy(alpha = 0.16f),
    rimColor = Color.White.copy(alpha = 0.22f),        // stronger specular rim
    content = Color(0xFFF4F7FF),
    contentMuted = Color(0xFFA9B5D6),
    contentFaint = Color(0xFF6F7C9E),
    accent = Color(0xFF7DD3FC), // sky-300
    onAccent = Color(0xFF04121F),
    accentSecondary = Color(0xFFA78BFA), // violet-400
    accentTertiary = Color(0xFF5EEAD4), // teal-300
    cardSubtle = Color.White.copy(alpha = 0.05f),
    divider = Color.White.copy(alpha = 0.08f),
    track = Color.White.copy(alpha = 0.07f),
    isDark = true,
)

val LightGlassPalette = GlassPalette(
    background = Color(0xFFEDF2FF),
    blobA = Color(0xFF818CF8), // indigo-400
    blobB = Color(0xFF38BDF8), // sky-400
    blobC = Color(0xFF2DD4BF), // teal-400
    blobD = Color(0xFFF472B6), // pink-400
    glassTint = Color(0xFFFFFFFF).copy(alpha = 0.06f), // translucent neutral-white
    glassTintStrong = Color(0xFFFFFFFF).copy(alpha = 0.10f),
    rimColor = Color.Black.copy(alpha = 0.10f),        // stronger specular rim
    content = Color(0xFF0B1228),
    contentMuted = Color(0xFF47537A),
    contentFaint = Color(0xFF7C88AB),
    accent = Color(0xFF0284C7), // sky-600
    onAccent = Color.White,
    accentSecondary = Color(0xFF6D5AE6), // violet
    accentTertiary = Color(0xFF0D9488), // teal-600
    cardSubtle = Color(0xFF0B1228).copy(alpha = 0.045f),
    divider = Color(0xFF0B1228).copy(alpha = 0.08f),
    track = Color(0xFF0B1228).copy(alpha = 0.06f),
    isDark = false,
)
