package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightSlate,
    primaryContainer = DeepSlate,
    onPrimaryContainer = SoftSky,
    secondary = BrightIndigo,
    onSecondary = MidnightSlate,
    background = MidnightSlate,
    onBackground = CrispWhite,
    surface = DeepSlate,
    onSurface = CrispWhite,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    error = CoralError,
    onError = MidnightSlate,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryCyanDark,
    onPrimary = LightSurface,
    primaryContainer = SoftSky,
    onPrimaryContainer = DarkInk,
    secondary = SecondaryIndigoDark,
    onSecondary = LightSurface,
    background = LightBackground,
    onBackground = DarkInk,
    surface = LightSurface,
    onSurface = DarkInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SlateSurfaceVariant,
  )

@Composable
fun TalkTalkTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
