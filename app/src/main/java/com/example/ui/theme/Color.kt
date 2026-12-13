package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Palette: Warm Scholarly Studio
val BrandIndigo = Color(0xFF3B4CCA)
val BrandIndigoDark = Color(0xFF283593)
val BrandCoral = Color(0xFFFF6B4A)
val BrandEmerald = Color(0xFF16A34A)
val BrandAmber = Color(0xFFD97706)
val BrandPlum = Color(0xFF7C3AED)
val BrandTeal = Color(0xFF0D9488)

val WarmBackground = Color(0xFFFAF8F5)
val WarmSurface = Color(0xFFFFFFFF)
val WarmSurfaceVariant = Color(0xFFF1EDE6)
val WarmOnSurface = Color(0xFF181B29)
val WarmOnSurfaceMuted = Color(0xFF5D6278)
val WarmOutline = Color(0xFFDAD4C8)

// Dark Palette: Midnight Study Desk
val DarkBackground = Color(0xFF0F172A)
val DarkSurface = Color(0xFF1E293B)
val DarkSurfaceVariant = Color(0xFF283548)
val DarkOnSurface = Color(0xFFF8FAFC)
val DarkOnSurfaceMuted = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)
val DarkIndigo = Color(0xFF818CF8)
val DarkCoral = Color(0xFFFF8A70)

data class SubjectVisualPalette(
    val accent: Color,
    val containerLight: Color,
    val containerDark: Color
)

fun subjectPaletteForKey(colorKey: String): SubjectVisualPalette = when (colorKey.lowercase()) {
    "cobalt" -> SubjectVisualPalette(BrandIndigo, Color(0xFFEEF1FF), Color(0xFF1E2952))
    "emerald" -> SubjectVisualPalette(BrandEmerald, Color(0xFFEAFBF0), Color(0xFF133824))
    "coral" -> SubjectVisualPalette(BrandCoral, Color(0xFFFFEFEA), Color(0xFF47201A))
    "amber" -> SubjectVisualPalette(BrandAmber, Color(0xFFFFF6E5), Color(0xFF422C12))
    "plum" -> SubjectVisualPalette(BrandPlum, Color(0xFFF3EEFF), Color(0xFF2E1E4F))
    else -> SubjectVisualPalette(BrandTeal, Color(0xFFE6FAF8), Color(0xFF133634))
}
