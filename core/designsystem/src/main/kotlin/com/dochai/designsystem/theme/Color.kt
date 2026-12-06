package com.dochai.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Brand color tokens (master prompt 7.2). Text pairs are >= 4.5:1, UI components >= 3:1.
 * Screens never use these directly; they read MaterialTheme.colorScheme and [DochaiTheme.extras].
 */
internal object Palette {
    // Dark (default)
    val DarkBackground = Color(0xFF0A1322)
    val DarkSurface = Color(0xFF101C31)
    val DarkSurfaceHigh = Color(0xFF16243F)
    val DarkOnSurface = Color(0xFFECEFF5)
    val DarkOnSurfaceVariant = Color(0xFFA7B1C6)
    val Gold = Color(0xFFE2C275)
    val OnGold = Color(0xFF1B1404)
    val DarkUserBubble = Color(0xFF2A2412)
    val DarkOnUserBubble = Color(0xFFF3E9CC)
    val Forest = Color(0xFF6FBF95)
    val OnForest = Color(0xFF04140C)
    val ForestContainerDark = Color(0xFF12301F)
    val ErrorDark = Color(0xFFFF8A80)
    val OnErrorDark = Color(0xFF410002)

    // Light
    val LightBackground = Color(0xFFFAF7F0)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceHigh = Color(0xFFEDE8DC)
    val LightOnSurface = Color(0xFF121A2B)
    val LightOnSurfaceVariant = Color(0xFF4A5468)
    val DeepGold = Color(0xFF7A5C0E)
    val LightUserBubble = Color(0xFFF1E4BE)
    val LightOnUserBubble = Color(0xFF2A1F05)
    val DeepForest = Color(0xFF1E5A3F)
    val ForestContainerLight = Color(0xFFD7EBDF)
    val ErrorLight = Color(0xFFB3261E)
}

/** Colors Material 3 has no slot for. */
@Immutable
data class DochaiExtras(
    val userBubble: Color,
    val onUserBubble: Color,
    /** Forest green: offline ready, success, task done. */
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    /** Gold used for "attention but not an error" such as Setup incomplete. */
    val attention: Color,
)

internal val DarkExtras = DochaiExtras(
    userBubble = Palette.DarkUserBubble,
    onUserBubble = Palette.DarkOnUserBubble,
    success = Palette.Forest,
    onSuccess = Palette.OnForest,
    successContainer = Palette.ForestContainerDark,
    attention = Palette.Gold,
)

internal val LightExtras = DochaiExtras(
    userBubble = Palette.LightUserBubble,
    onUserBubble = Palette.LightOnUserBubble,
    success = Palette.DeepForest,
    onSuccess = Color.White,
    successContainer = Palette.ForestContainerLight,
    attention = Palette.DeepGold,
)

internal val DochaiDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Palette.Gold,
    onPrimary = Palette.OnGold,
    primaryContainer = Palette.DarkUserBubble,
    onPrimaryContainer = Palette.DarkOnUserBubble,
    secondary = Palette.DarkOnSurfaceVariant,
    onSecondary = Palette.DarkBackground,
    secondaryContainer = Color(0xFF1E2D4A),
    onSecondaryContainer = Palette.DarkOnSurface,
    tertiary = Palette.Forest,
    onTertiary = Palette.OnForest,
    tertiaryContainer = Palette.ForestContainerDark,
    onTertiaryContainer = Palette.Forest,
    background = Palette.DarkBackground,
    onBackground = Palette.DarkOnSurface,
    surface = Palette.DarkSurface,
    onSurface = Palette.DarkOnSurface,
    surfaceVariant = Palette.DarkSurfaceHigh,
    onSurfaceVariant = Palette.DarkOnSurfaceVariant,
    surfaceTint = Palette.Gold,
    inverseSurface = Palette.DarkOnSurface,
    inverseOnSurface = Palette.DarkBackground,
    inversePrimary = Palette.DeepGold,
    error = Palette.ErrorDark,
    onError = Palette.OnErrorDark,
    errorContainer = Color(0xFF5C1A17),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF6B7896),
    outlineVariant = Color(0xFF28344E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF1C2C4B),
    surfaceDim = Palette.DarkBackground,
    surfaceContainerLowest = Color(0xFF08101D),
    surfaceContainerLow = Color(0xFF0D1829),
    surfaceContainer = Color(0xFF131F37),
    surfaceContainerHigh = Palette.DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF1C2C4B),
)

internal val DochaiLightColorScheme: ColorScheme = lightColorScheme(
    primary = Palette.DeepGold,
    onPrimary = Color.White,
    primaryContainer = Palette.LightUserBubble,
    onPrimaryContainer = Palette.LightOnUserBubble,
    secondary = Palette.LightOnSurfaceVariant,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E1CB),
    onSecondaryContainer = Palette.LightOnSurface,
    tertiary = Palette.DeepForest,
    onTertiary = Color.White,
    tertiaryContainer = Palette.ForestContainerLight,
    onTertiaryContainer = Palette.DeepForest,
    background = Palette.LightBackground,
    onBackground = Palette.LightOnSurface,
    surface = Palette.LightSurface,
    onSurface = Palette.LightOnSurface,
    surfaceVariant = Palette.LightSurfaceHigh,
    onSurfaceVariant = Palette.LightOnSurfaceVariant,
    surfaceTint = Palette.DeepGold,
    inverseSurface = Palette.LightOnSurface,
    inverseOnSurface = Palette.LightBackground,
    inversePrimary = Palette.Gold,
    error = Palette.ErrorLight,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF7B8396),
    outlineVariant = Color(0xFFD8D2C4),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE3DED2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F3EA),
    surfaceContainer = Color(0xFFF2EEE4),
    surfaceContainerHigh = Palette.LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFE7E2D5),
)
