package com.schoolwidget.classes.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColors = darkColorScheme(
  primary = Color(0xFF34D399),
  onPrimary = Color(0xFF042F2E),
  primaryContainer = Color(0xFF064E3B),
  onPrimaryContainer = Color(0xFFA7F3D0),
  secondary = Color(0xFF38BDF8),
  secondaryContainer = Color(0xFF0C4A6E),
  onSecondaryContainer = Color(0xFFBAE6FD),
  tertiary = Color(0xFFFBBF24),
  background = Color(0xFF0B0F19),
  surface = Color(0xFF131926),
  surfaceVariant = Color(0xFF1E2638),
)

private val LightColors = lightColorScheme(
  primary = Color(0xFF059669),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD1FAE5),
  onPrimaryContainer = Color(0xFF064E3B),
  secondary = Color(0xFF0284C7),
  secondaryContainer = Color(0xFFE0F2FE),
  onSecondaryContainer = Color(0xFF0C4A6E),
  tertiary = Color(0xFFD97706),
  background = Color(0xFFF8FAFC),
  surface = Color(0xFFFFFFFF),
  surfaceVariant = Color(0xFFE2E8F0),
)

@Composable
fun Theme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val colorScheme = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColors
    else -> LightColors
  }

  MaterialTheme(
    colorScheme = colorScheme,
    content = content,
  )
}
