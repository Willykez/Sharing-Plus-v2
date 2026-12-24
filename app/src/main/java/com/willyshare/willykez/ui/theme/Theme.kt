package com.willyshare.willykez.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.willyshare.willykez.data.ColorSource
import com.willyshare.willykez.data.PaletteStyleOpt
import com.willyshare.willykez.data.ThemeMode
import com.willyshare.willykez.data.ThemeState

data class SparkAmbiance(
    val useGradient: Boolean,
    val animate: Boolean,
    val shadingIntensity: Float,
    val isDark: Boolean,
)

val LocalSparkAmbiance = compositionLocalOf {
    SparkAmbiance(useGradient = true, animate = true, shadingIntensity = 1f, isDark = true)
}

private fun PaletteStyleOpt.toKolor(): PaletteStyle = when (this) {
    PaletteStyleOpt.TONAL_SPOT -> PaletteStyle.TonalSpot
    PaletteStyleOpt.NEUTRAL -> PaletteStyle.Neutral
    PaletteStyleOpt.VIBRANT -> PaletteStyle.Vibrant
    PaletteStyleOpt.EXPRESSIVE -> PaletteStyle.Expressive
    PaletteStyleOpt.RAINBOW -> PaletteStyle.Rainbow
    PaletteStyleOpt.FRUIT_SALAD -> PaletteStyle.FruitSalad
    PaletteStyleOpt.MONOCHROME -> PaletteStyle.Monochrome
    PaletteStyleOpt.FIDELITY -> PaletteStyle.Fidelity
    PaletteStyleOpt.CONTENT -> PaletteStyle.Content
}

private fun parseSeed(hex: String): Color? {
    val first = hex.substringBefore('|')
    return runCatching {
        val clean = first.removePrefix("#")
        Color(("FF$clean").toLong(16).toInt())
    }.getOrNull()
}

private fun ThemeState.resolveIsDark(systemDark: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.BLACK -> true
}

private fun ColorScheme.tuneSurfaces(isDark: Boolean, isBlack: Boolean): ColorScheme = when {
    isBlack -> copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0D10),
        surfaceContainer = Color(0xFF11161C),
        surfaceContainerHigh = Color(0xFF182028),
        surfaceContainerHighest = Color(0xFF202A35),
    )
    isDark -> copy(
        background = DarkCanvas,
        surface = DarkCanvas,
        surfaceContainerLowest = DarkCanvas,
        surfaceContainerLow = DarkSurfaceLow,
        surfaceContainer = DarkSurface,
        surfaceContainerHigh = DarkSurfaceHigh,
        surfaceContainerHighest = DarkSurfaceHighest,
    )
    else -> copy(
        background = LightCanvas,
        surface = LightCanvas,
        surfaceContainerLowest = LightSurfaceLow,
        surfaceContainerLow = LightSurfaceLow,
        surfaceContainer = LightSurface,
        surfaceContainerHigh = LightSurfaceHigh,
        surfaceContainerHighest = LightSurfaceHighest,
    )
}

@Composable
fun SparkTheme(themeState: ThemeState, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val isDark = themeState.resolveIsDark(systemDark)
    val context = LocalContext.current

    val rawScheme: ColorScheme = when (themeState.colorSource) {
        ColorSource.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                rememberDynamicColorScheme(DefaultSeed, isDark = isDark, style = themeState.paletteStyle.toKolor())
            }
        }
        ColorSource.CUSTOM -> {
            val seed = parseSeed(themeState.activeCustomSeed) ?: DefaultSeed
            rememberDynamicColorScheme(seed, isDark = isDark, style = themeState.paletteStyle.toKolor())
        }
        ColorSource.DEFAULT -> rememberDynamicColorScheme(DefaultSeed, isDark = isDark, style = themeState.paletteStyle.toKolor())
        else -> {
            val seed = CuratedSeeds[themeState.colorSource] ?: DefaultSeed
            rememberDynamicColorScheme(seed, isDark = isDark, style = themeState.paletteStyle.toKolor())
        }
    }

    // Apply tuned obsidian-slate / porcelain surfaces only for non-Material-You or when desired for visual polish
    val colorScheme = rawScheme.tuneSurfaces(isDark = isDark, isBlack = themeState.themeMode == ThemeMode.BLACK)

    val ambiance = SparkAmbiance(
        useGradient = themeState.useGradient,
        animate = themeState.useBackgroundEffects,
        shadingIntensity = themeState.shadingIntensity,
        isDark = isDark,
    )

    CompositionLocalProvider(LocalSparkAmbiance provides ambiance) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SparkTypography,
            shapes = SparkShapes,
            content = content,
        )
    }
}
