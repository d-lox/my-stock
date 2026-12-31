package com.mystock.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import com.mystock.app.data.model.ThemeMode

private val LightColors = lightColorScheme(
    primary = SlateBlue,
    onPrimary = SurfaceLight,
    primaryContainer = Color(0xFFDCE8F7),
    onPrimaryContainer = Color(0xFF0D2B4C),
    secondary = SlateBlue,
    surface = SurfaceLight,
    onSurface = Color(0xFF16191D),
    surfaceVariant = SurfaceTintLight,
    onSurfaceVariant = Color(0xFF4A515B),
    background = SurfaceTintLight,
    onBackground = Color(0xFF16191D),
    outline = Color(0xFFD4D8DE),
    error = StatusLow
)

private val DarkColors = darkColorScheme(
    primary = SlateBlueDark,
    onPrimary = Color(0xFF08213C),
    primaryContainer = Color(0xFF163453),
    onPrimaryContainer = Color(0xFFDCE8F7),
    secondary = SlateBlueDark,
    surface = SurfaceDark,
    onSurface = Color(0xFFECEFF3),
    surfaceVariant = SurfaceTintDark,
    onSurfaceVariant = Color(0xFFB6BDC7),
    background = SurfaceDark,
    onBackground = Color(0xFFECEFF3),
    outline = Color(0xFF3A4048),
    error = Color(0xFFEF5350)
)

@Composable
fun MyStockTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = MyStockTypography,
        content = content
    )
}
