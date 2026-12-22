package com.maxr3.taskmanager.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalTaskManagerPalette = staticCompositionLocalOf { DarkTaskManagerPalette }

private val DarkColorScheme =
  darkColorScheme(
    primary = WinDarkPrimary,
    onPrimary = WinDarkOnPrimary,
    primaryContainer = WinDarkPrimaryContainer,
    onPrimaryContainer = WinDarkOnPrimaryContainer,
    secondary = DarkTaskManagerPalette.memoryAccent,
    onSecondary = WinDarkOnPrimary,
    background = WinDarkBg,
    onBackground = WinDarkTextPrimary,
    surface = WinDarkSurface,
    onSurface = WinDarkTextPrimary,
    surfaceVariant = WinDarkSurfaceElevated,
    onSurfaceVariant = WinDarkTextSecondary,
    surfaceContainerLowest = WinDarkBg,
    surfaceContainerLow = WinDarkSurface,
    surfaceContainer = WinDarkSurfaceElevated,
    surfaceContainerHigh = WinDarkSurfaceHigh,
    outline = WinDarkOutline,
    outlineVariant = DarkTaskManagerPalette.gridLine,
    error = DarkTaskManagerPalette.statusCritical,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = WinLightPrimary,
    onPrimary = WinLightOnPrimary,
    primaryContainer = WinLightPrimaryContainer,
    onPrimaryContainer = WinLightOnPrimaryContainer,
    secondary = LightTaskManagerPalette.memoryAccent,
    onSecondary = WinLightOnPrimary,
    background = WinLightBg,
    onBackground = WinLightTextPrimary,
    surface = WinLightSurface,
    onSurface = WinLightTextPrimary,
    surfaceVariant = WinLightSurfaceElevated,
    onSurfaceVariant = WinLightTextSecondary,
    surfaceContainerLowest = WinLightBg,
    surfaceContainerLow = WinLightSurface,
    surfaceContainer = WinLightSurfaceElevated,
    surfaceContainerHigh = WinLightSurfaceHigh,
    outline = WinLightOutline,
    outlineVariant = LightTaskManagerPalette.gridLine,
    error = LightTaskManagerPalette.statusCritical,
  )

val TaskManagerShapes =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
  )

object TaskManagerTheme {
  val palette: TaskManagerPalette
    @Composable @ReadOnlyComposable get() = LocalTaskManagerPalette.current
}

@Composable
fun ShizukuTaskManagerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val palette = if (darkTheme) DarkTaskManagerPalette else LightTaskManagerPalette

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      WindowCompat.getInsetsController(window, view).apply {
        isAppearanceLightStatusBars = !darkTheme
        isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  CompositionLocalProvider(LocalTaskManagerPalette provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = TaskManagerShapes,
      content = content,
    )
  }
}
