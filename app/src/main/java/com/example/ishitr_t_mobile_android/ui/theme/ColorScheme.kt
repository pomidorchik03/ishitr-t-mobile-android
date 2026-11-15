package com.example.ishitr_t_mobile_android.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

val DarkColorScheme = darkColorScheme(
    primary = YellowPrimary,
    onPrimary = DarkOnYellow,

    secondary = MintSecondary,

    tertiary = CoralTertiary,
    onTertiaryContainer = CoralTertiary,

    background = DarkBackground,
    onBackground = TextPrimary,

    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = TextSecondary,

    outline = OutlineColor,

    error = ErrorMain,
    errorContainer = ErrorContainer
)

val LightColorScheme = lightColorScheme()