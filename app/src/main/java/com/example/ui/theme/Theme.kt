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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppThemeMode

private val MaritimeDarkColorScheme = darkColorScheme(
    primary = DarkAmber500,
    onPrimary = DarkNavy950,
    primaryContainer = DarkNavy800,
    onPrimaryContainer = DarkAmber400,
    secondary = DarkSteel300,
    onSecondary = DarkNavy950,
    secondaryContainer = DarkNavy800,
    onSecondaryContainer = DarkPaperWhite,
    tertiary = DarkSignalGreen,
    onTertiary = DarkNavy950,
    background = DarkNavy950,
    onBackground = DarkPaperWhite,
    surface = DarkNavy900,
    onSurface = DarkPureWhite,
    surfaceVariant = DarkNavy800,
    onSurfaceVariant = DarkSteel300,
    surfaceContainerLowest = DarkNavy950,
    surfaceContainerLow = DarkNavy900,
    surfaceContainer = DarkNavy900,
    surfaceContainerHigh = DarkNavy800,
    surfaceContainerHighest = DarkNavy700,
    outline = DarkNavy700,
    outlineVariant = DarkSteel500,
    error = DarkSignalRed,
    onError = DarkPureWhite,
)

private val MaritimeLightColorScheme = lightColorScheme(
    primary = LightAmberPrimary,
    onPrimary = LightPureWhite,
    primaryContainer = LightElevatedSurface,
    onPrimaryContainer = LightAmberSoft,
    secondary = LightTextSecondary,
    onSecondary = LightPureWhite,
    secondaryContainer = LightElevatedSurface,
    onSecondaryContainer = LightInkPrimary,
    tertiary = LightSignalGreen,
    onTertiary = LightPureWhite,
    background = LightSlateBg,
    onBackground = LightInkPrimary,
    surface = LightCardSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = LightElevatedSurface,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightCardSurface,
    surfaceContainerLow = LightSlateBg,
    surfaceContainer = LightCardSurface,
    surfaceContainerHigh = LightElevatedSurface,
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = LightTextMuted,
    error = LightSignalRed,
    onError = LightPureWhite,
)

private val GarbaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun GarbaPunchlistTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val colorScheme = if (useDarkTheme) {
        MaritimeDarkColorScheme
    } else {
        MaritimeLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, useDarkTheme) {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GarbaTypography,
        shapes = GarbaShapes,
        content = content,
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
