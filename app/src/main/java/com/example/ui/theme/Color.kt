package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// User-specified Soft Lavender & Royal Iris Palette (Light)
val BrandIrisPrimary = Color(0xFF6254A6)
val BrandIrisDeep = Color(0xFF3E3373)
val BrandPeriwinkleSecondary = Color(0xFF5668B8)
val BrandSageTertiary = Color(0xFF2E856E)
val BrandCoralRose = Color(0xFFD6456B)
val BrandAmberWarm = Color(0xFFD97706)

// Light Surface & Component Tokens
val LightDashboardBackground = Color(0xFFF8F7FC)
val LightPureWhite = Color(0xFFFFFFFF)
val LightSidebarWhite = Color(0xFFFFFFFF)
val LightNavTabWhite = Color(0xFFFFFFFF)
val LightSelectedNavTab = Color(0xFFEAE6F6)
val LightSecondaryButton = Color(0xFFEFECF8)
val LightSecondaryButtonText = Color(0xFF433682)
val LightInputField = Color(0xFFFAF9FC)
val LightSearchBar = Color(0xFFF3F1F8)
val LightAiMessageBubble = Color(0xFFF1EFF8)
val LightUserMessageBubble = Color(0xFFE8EDFA)
val LightUserMessageText = Color(0xFF1A2240)
val LightDivider = Color(0xFFEAE8F0)
val LightOutline = Color(0xFFD9D5E6)
val LightOnSurface = Color(0xFF1A1726)
val LightOnSurfaceMuted = Color(0xFF5E5973)

// Harmonious Dark Companion Palette
val DarkDashboardBackground = Color(0xFF11101C)
val DarkSurfaceCard = Color(0xFF191728)
val DarkSurfaceElevated = Color(0xFF221F36)
val DarkIrisPrimary = Color(0xFFA79DF0)
val DarkIrisOnPrimary = Color(0xFF1E144D)
val DarkSelectedNavTab = Color(0xFF332C59)
val DarkSecondaryButton = Color(0xFF2B2547)
val DarkSecondaryButtonText = Color(0xFFE3DDFC)
val DarkInputField = Color(0xFF211E33)
val DarkSearchBar = Color(0xFF26233B)
val DarkAiMessageBubble = Color(0xFF242138)
val DarkUserMessageBubble = Color(0xFF222E4D)
val DarkUserMessageText = Color(0xFFE8EDFA)
val DarkDivider = Color(0xFF2E2A44)
val DarkOutline = Color(0xFF3C3757)
val DarkOnSurface = Color(0xFFF3F1FA)
val DarkOnSurfaceMuted = Color(0xFFA6A0BD)

data class SubjectVisualPalette(
    val accent: Color,
    val containerLight: Color,
    val containerDark: Color
)

fun subjectPaletteForKey(colorKey: String): SubjectVisualPalette = when (colorKey.lowercase()) {
    "cobalt" -> SubjectVisualPalette(Color(0xFF4F67C8), Color(0xFFE8EDFA), Color(0xFF1D2647))
    "emerald" -> SubjectVisualPalette(Color(0xFF2E856E), Color(0xFFE7F5F0), Color(0xFF143129))
    "coral" -> SubjectVisualPalette(Color(0xFFD6456B), Color(0xFFFCEDF1), Color(0xFF3A1A28))
    "amber" -> SubjectVisualPalette(Color(0xFFD97706), Color(0xFFFCF3E3), Color(0xFF332613))
    "plum" -> SubjectVisualPalette(Color(0xFF6254A6), Color(0xFFF1EFF8), Color(0xFF29224B))
    else -> SubjectVisualPalette(Color(0xFF3B82A6), Color(0xFFE8F4FA), Color(0xFF152D3B))
}
