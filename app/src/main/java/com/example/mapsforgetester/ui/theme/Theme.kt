package com.example.mapsforgetester.ui.theme

import android.app.Activity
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

private val DarkColorScheme = darkColorScheme(
    primary = JungleTeal,
    onPrimary = White,
    primaryContainer = JungleTealLight,
    onPrimaryContainer = Evergreen,
    secondary = JungleTealLight,
    onSecondary = White,
    background = Evergreen,
    onBackground = White,
    surface = Evergreen,
    onSurface = White,
    surfaceVariant = Color(0xFF163832),
    onSurfaceVariant = Color(0xFFB0C4BE)
)

private val LightColorScheme = lightColorScheme(
    primary = PineTeal,
    onPrimary = White,
    primaryContainer = Color(0xFFD3EBE5),
    onPrimaryContainer = PineTealDark,
    secondary = PineTealDark,
    onSecondary = White,
    background = SoftLinen,
    onBackground = Black,
    surface = SoftLinen,
    onSurface = Black,
    surfaceVariant = Color(0xFFE2E2D5),
    onSurfaceVariant = Color(0xFF4A5551)
)

@Composable
fun MapsForgeTesterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Disabled by default to respect custom design system colors
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
