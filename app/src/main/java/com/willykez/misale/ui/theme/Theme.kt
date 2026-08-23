package com.willykez.misale.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val MisaleLightColorScheme = lightColorScheme(
    primary = md_light_primary,
    onPrimary = md_light_onPrimary,
    primaryContainer = md_light_primaryContainer,
    onPrimaryContainer = md_light_onPrimaryContainer,
    inversePrimary = md_light_inversePrimary,
    secondary = md_light_secondary,
    onSecondary = md_light_onSecondary,
    secondaryContainer = md_light_secondaryContainer,
    onSecondaryContainer = md_light_onSecondaryContainer,
    tertiary = md_light_tertiary,
    onTertiary = md_light_onTertiary,
    tertiaryContainer = md_light_tertiaryContainer,
    onTertiaryContainer = md_light_onTertiaryContainer,
    error = md_light_error,
    onError = md_light_onError,
    errorContainer = md_light_errorContainer,
    onErrorContainer = md_light_onErrorContainer,
    background = md_light_background,
    onBackground = md_light_onBackground,
    surface = md_light_surface,
    onSurface = md_light_onSurface,
    surfaceVariant = md_light_surfaceVariant,
    onSurfaceVariant = md_light_onSurfaceVariant,
    surfaceBright = md_light_surfaceBright,
    surfaceDim = md_light_surfaceDim,
    surfaceContainerLowest = md_light_surfaceContainerLowest,
    surfaceContainerLow = md_light_surfaceContainerLow,
    surfaceContainer = md_light_surfaceContainer,
    surfaceContainerHigh = md_light_surfaceContainerHigh,
    surfaceContainerHighest = md_light_surfaceContainerHighest,
    outline = md_light_outline,
    outlineVariant = md_light_outlineVariant,
    inverseSurface = md_light_inverseSurface,
    inverseOnSurface = md_light_inverseOnSurface,
    surfaceTint = md_light_surfaceTint,
)

private val MisaleDarkColorScheme = darkColorScheme(
    primary = md_dark_primary,
    onPrimary = md_dark_onPrimary,
    primaryContainer = md_dark_primaryContainer,
    onPrimaryContainer = md_dark_onPrimaryContainer,
    secondary = md_dark_secondary,
    onSecondary = md_dark_onSecondary,
    secondaryContainer = md_dark_secondaryContainer,
    onSecondaryContainer = md_dark_onSecondaryContainer,
    tertiary = md_dark_tertiary,
    onTertiary = md_dark_onTertiary,
    tertiaryContainer = md_dark_tertiaryContainer,
    onTertiaryContainer = md_dark_onTertiaryContainer,
    error = md_dark_error,
    onError = md_dark_onError,
    errorContainer = md_dark_errorContainer,
    onErrorContainer = md_dark_onErrorContainer,
    background = md_dark_background,
    onBackground = md_dark_onBackground,
    surface = md_dark_surface,
    onSurface = md_dark_onSurface,
    surfaceVariant = md_dark_surfaceVariant,
    onSurfaceVariant = md_dark_onSurfaceVariant,
    surfaceBright = md_dark_surfaceBright,
    surfaceDim = md_dark_surfaceDim,
    surfaceContainerLowest = md_dark_surfaceContainerLowest,
    surfaceContainerLow = md_dark_surfaceContainerLow,
    surfaceContainer = md_dark_surfaceContainer,
    surfaceContainerHigh = md_dark_surfaceContainerHigh,
    surfaceContainerHighest = md_dark_surfaceContainerHighest,
    outline = md_dark_outline,
    outlineVariant = md_dark_outlineVariant,
    inverseSurface = md_dark_inverseSurface,
    inverseOnSurface = md_dark_inverseOnSurface,
    surfaceTint = md_dark_surfaceTint,
)

// Rounded-corner shapes matching the prototype's Tailwind borderRadius scale
// (DEFAULT=0.25rem, lg=0.5rem, xl=0.75rem, full=pill).
val MisaleShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

/**
 * Liturgical color -> app accent color mapping, used by the calendar dots,
 * the "Angalia Masomo" bottom sheet chip, and the reading screen's color tag.
 */
fun liturgicalColorFor(rangi: String?): Color = when {
    rangi == null -> LiturgicalGreen
    rangi.contains("zambarau") -> LiturgicalPurple
    rangi.contains("nyeupe") || rangi.contains("dhahabu") -> LiturgicalWhiteGold
    rangi.contains("nyekundu") -> LiturgicalRed
    rangi.contains("kijani") -> LiturgicalGreen
    rangi.contains("waridi") -> LiturgicalRose
    rangi.contains("nyeusi") -> LiturgicalBlack
    else -> LiturgicalGreen
}

/** Human-readable Swahili label for a liturgical color key. */
fun liturgicalColorLabel(rangi: String?): String = when {
    rangi == null -> "Kijani"
    rangi.contains("zambarau") -> "Zambarau"
    rangi.contains("nyeupe") -> "Nyeupe"
    rangi.contains("dhahabu") -> "Dhahabu"
    rangi.contains("nyekundu") -> "Nyekundu"
    rangi.contains("kijani") -> "Kijani"
    rangi.contains("waridi") -> "Waridi"
    rangi.contains("nyeusi") -> "Nyeusi"
    else -> rangi.replaceFirstChar { it.uppercase() }
}

@Composable
fun MisaleYaWauminiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // keep the app's own sacred palette by default
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> MisaleDarkColorScheme
        else -> MisaleLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MisaleTypography,
        shapes = MisaleShapes,
        content = content
    )
}
