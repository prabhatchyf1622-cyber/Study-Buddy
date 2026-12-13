package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Scholar Cobalt & Ocean Teal Palette
val BrandCobalt = Color(0xFF1D4ED8)
val BrandCobaltDeep = Color(0xFF1E3A8A)
val BrandCyanTeal = Color(0xFF0891B2)
val BrandEmerald = Color(0xFF059669)
val BrandAmber = Color(0xFFD97706)
val BrandViolet = Color(0xFF7C3AED)
val BrandRose = Color(0xFFE11D48)

// Light Palette: Daylight Studio
val LightBackground = Color(0xFFF3F6FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE5ECF6)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceMuted = Color(0xFF475569)
val LightOutline = Color(0xFFC7D2E3)

// Dark Palette: Obsidian Aurora
val DarkBackground = Color(0xFF0B1120)
val DarkSurface = Color(0xFF131C31)
val DarkSurfaceVariant = Color(0xFF1B2742)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceMuted = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF2D3E5E)
val DarkCobalt = Color(0xFF60A5FA)
val DarkCyanTeal = Color(0xFF22D3EE)
val DarkEmerald = Color(0xFF34D399)

data class SubjectVisualPalette(
    val accent: Color,
    val containerLight: Color,
    val containerDark: Color
)

fun subjectPaletteForKey(colorKey: String): SubjectVisualPalette = when (colorKey.lowercase()) {
    "cobalt" -> SubjectVisualPalette(Color(0xFF3B82F6), Color(0xFFEAF2FF), Color(0xFF17254A))
    "emerald" -> SubjectVisualPalette(Color(0xFF10B981), Color(0xFFE6FAF3), Color(0xFF11332A))
    "coral" -> SubjectVisualPalette(Color(0xFFF43F5E), Color(0xFFFFEDF1), Color(0xFF3A1A29))
    "amber" -> SubjectVisualPalette(Color(0xFFF59E0B), Color(0xFFFFF7E3), Color(0xFF342712))
    "plum" -> SubjectVisualPalette(Color(0xFF8B5CF6), Color(0xFFF2EDFF), Color(0xFF271D48))
    else -> SubjectVisualPalette(Color(0xFF06B6D4), Color(0xFFE4FAFD), Color(0xFF11313D))
}
