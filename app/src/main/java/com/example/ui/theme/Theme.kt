package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObsidianDarkColorScheme =
  darkColorScheme(
    primary = ObsidianIndigo,
    onPrimary = ObsidianTextPrimary,
    primaryContainer = ObsidianIndigoSurface,
    onPrimaryContainer = ObsidianIndigoBright,
    secondary = ObsidianHdCyan,
    onSecondary = ObsidianBackground,
    secondaryContainer = ObsidianHdCyanBg,
    onSecondaryContainer = ObsidianHdCyan,
    tertiary = ObsidianSdViolet,
    onTertiary = ObsidianBackground,
    tertiaryContainer = ObsidianSdVioletBg,
    onTertiaryContainer = ObsidianSdViolet,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderBright,
    error = ObsidianLiveRed,
    onError = ObsidianTextPrimary,
  )

private val ObsidianShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
  )

@Composable
fun ObsidianTvTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = ObsidianDarkColorScheme,
    typography = ObsidianTypography,
    shapes = ObsidianShapes,
    content = content,
  )
}
