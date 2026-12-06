package com.dochai.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode { SYSTEM, DARK, LIGHT }

private val LocalExtras = staticCompositionLocalOf { DarkExtras }

object DochaiTheme {
    val extras: DochaiExtras
        @Composable @ReadOnlyComposable get() = LocalExtras.current
}

/**
 * The Dochai theme. Dark by default (when the setting is System, the system decides).
 * Dynamic color (Android 12+) is an opt-in that only replaces the Material roles; brand extras stay.
 */
@Composable
fun DochaiTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DochaiDarkColorScheme
        else -> DochaiLightColorScheme
    }
    CompositionLocalProvider(
        LocalExtras provides if (dark) DarkExtras else LightExtras,
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(colorScheme = scheme, typography = DochaiTypography, shapes = DochaiShapes, content = content)
    }
}
