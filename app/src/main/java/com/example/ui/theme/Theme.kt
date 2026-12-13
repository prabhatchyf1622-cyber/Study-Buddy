package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemePreference

@Immutable
data class StudyExtraColors(
    val sidebarBackground: Color,
    val navigationBarBackground: Color,
    val selectedNavTab: Color,
    val secondaryButtonContainer: Color,
    val secondaryButtonContent: Color,
    val inputFieldContainer: Color,
    val searchBarContainer: Color,
    val aiMessageContainer: Color,
    val userMessageContainer: Color,
    val userMessageContent: Color,
    val divider: Color
)

private val LightStudyExtraColors = StudyExtraColors(
    sidebarBackground = LightSidebarWhite,
    navigationBarBackground = LightNavTabWhite,
    selectedNavTab = LightSelectedNavTab,
    secondaryButtonContainer = LightSecondaryButton,
    secondaryButtonContent = LightSecondaryButtonText,
    inputFieldContainer = LightInputField,
    searchBarContainer = LightSearchBar,
    aiMessageContainer = LightAiMessageBubble,
    userMessageContainer = LightUserMessageBubble,
    userMessageContent = LightUserMessageText,
    divider = LightDivider
)

private val DarkStudyExtraColors = StudyExtraColors(
    sidebarBackground = DarkSurfaceCard,
    navigationBarBackground = DarkSurfaceCard,
    selectedNavTab = DarkSelectedNavTab,
    secondaryButtonContainer = DarkSecondaryButton,
    secondaryButtonContent = DarkSecondaryButtonText,
    inputFieldContainer = DarkInputField,
    searchBarContainer = DarkSearchBar,
    aiMessageContainer = DarkAiMessageBubble,
    userMessageContainer = DarkUserMessageBubble,
    userMessageContent = DarkUserMessageText,
    divider = DarkDivider
)

val LocalStudyDarkTheme = staticCompositionLocalOf { false }
val LocalStudyExtraColors = staticCompositionLocalOf { LightStudyExtraColors }

val MaterialTheme.studyColors: StudyExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalStudyExtraColors.current

private val StudyLightColorScheme = lightColorScheme(
    primary = BrandIrisPrimary,
    onPrimary = LightPureWhite,
    primaryContainer = LightSelectedNavTab,
    onPrimaryContainer = BrandIrisDeep,
    secondary = BrandPeriwinkleSecondary,
    onSecondary = LightPureWhite,
    secondaryContainer = LightSecondaryButton,
    onSecondaryContainer = LightSecondaryButtonText,
    tertiary = BrandSageTertiary,
    onTertiary = LightPureWhite,
    tertiaryContainer = Color(0xFFE4F4EE),
    onTertiaryContainer = Color(0xFF144739),
    background = LightDashboardBackground,
    onBackground = LightOnSurface,
    surface = LightPureWhite,
    onSurface = LightOnSurface,
    surfaceVariant = LightSearchBar,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = LightPureWhite,
    surfaceContainerLow = LightInputField,
    surfaceContainer = LightSearchBar,
    surfaceContainerHigh = LightSecondaryButton,
    surfaceContainerHighest = LightSelectedNavTab,
    outline = LightOutline,
    outlineVariant = LightDivider
)

private val StudyDarkColorScheme = darkColorScheme(
    primary = DarkIrisPrimary,
    onPrimary = DarkIrisOnPrimary,
    primaryContainer = DarkSelectedNavTab,
    onPrimaryContainer = Color(0xFFEAE6F6),
    secondary = Color(0xFF9FB2F0),
    onSecondary = Color(0xFF14214A),
    secondaryContainer = DarkSecondaryButton,
    onSecondaryContainer = DarkSecondaryButtonText,
    tertiary = Color(0xFF5AD1B2),
    onTertiary = Color(0xFF062C22),
    tertiaryContainer = Color(0xFF134538),
    onTertiaryContainer = Color(0xFFD5F7EC),
    background = DarkDashboardBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurfaceCard,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSearchBar,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkDashboardBackground,
    surfaceContainerLow = DarkSurfaceCard,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkSecondaryButton,
    surfaceContainerHighest = DarkSelectedNavTab,
    outline = DarkOutline,
    outlineVariant = DarkDivider
)

private val StudyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudyBuddyTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val colors = if (isDark) StudyDarkColorScheme else StudyLightColorScheme
    val extraColors = if (isDark) DarkStudyExtraColors else LightStudyExtraColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalStudyDarkTheme provides isDark,
        LocalStudyExtraColors provides extraColors
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = StudyTypography,
            shapes = StudyShapes,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
