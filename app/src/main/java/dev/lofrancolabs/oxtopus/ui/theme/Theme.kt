package dev.lofrancolabs.oxtopus.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.lofrancolabs.oxtopus.model.ThemeMode

private val MaterialLightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightWhite,
    primaryContainer = LightMint,
    onPrimaryContainer = LightInk,
    background = LightBg,
    onBackground = LightInk,
    surface = LightWhite,
    onSurface = LightInk,
    surfaceVariant = LightBg,
    onSurfaceVariant = LightMuted,
    outline = LightLine,
    error = LightDebt
)

private val MaterialDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkShareMigoColors.onPrimary,
    primaryContainer = DarkMint,
    onPrimaryContainer = DarkInk,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkBg,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    error = DarkDebt
)

@Composable
fun ShareMigoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceLightStatusBarIcons: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark && !forceLightStatusBarIcons
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    val customColors = if (useDark) DarkShareMigoColors else LightShareMigoColors
    val materialScheme = if (useDark) MaterialDarkColors else MaterialLightColors

    CompositionLocalProvider(LocalShareMigoColors provides customColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = ShareMigoTypography,
            content = content
        )
    }
}

object ShareMigoTheme {
    val colors: ShareMigoColors
        @Composable get() = LocalShareMigoColors.current
}
