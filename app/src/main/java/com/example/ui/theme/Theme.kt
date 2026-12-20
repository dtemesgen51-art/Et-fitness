package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val EthioLightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = AmberPremium,
    onSecondary = Color(0xFF1F1300),
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = OnLightPrimaryText,
    surface = LightSurface,
    onSurface = OnLightPrimaryText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = OnLightSecondaryText,
    outline = LightOutline,
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val EthioDarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldContainerLight,
    secondary = AmberPremium,
    onSecondary = Color(0xFF1F1300),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberContainerLight,
    background = CharcoalBackground,
    onBackground = OnDarkPrimaryText,
    surface = CharcoalSurface,
    onSurface = OnDarkPrimaryText,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = OnDarkSecondaryText,
    outline = CharcoalOutline,
    error = CoralAlert,
    onError = Color(0xFF450A0A),
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralContainerLight
)

@Composable
fun EthioFitnessTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            try {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            } catch (_: Throwable) {
            }
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) EthioDarkColors else EthioLightColors,
        typography = EthioTypography,
        content = content
    )
}
