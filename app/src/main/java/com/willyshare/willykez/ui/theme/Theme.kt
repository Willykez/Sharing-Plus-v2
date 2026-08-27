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

/** Ambient settings screens read to decide whether/how to render background decoration -
 *  the ambient dot-mesh wash, its motion, and shading strength - without every screen needing
 *  its own copy of [ThemeState]. */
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

/** First hex of a possibly-pipe-separated custom seed ("triplet" mode only uses the primary
 *  for scheme generation here - the secondary/tertiary hints aren't used by material-kolor's
 *  single-seed API, so a triplet still produces a coherent single-seed scheme). */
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

/** Pushes background/surface toward true black for [ThemeMode.BLACK] (an OLED-friendly mode) -
 *  everything else in the generated scheme is left alone so accents/contrast stay correct. */
private fun ColorScheme.crushToBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF161616),
    surfaceContainerHighest = Color(0xFF1C1C1C),
)

@Composable
fun SparkTheme(themeState: ThemeState, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val isDark = themeState.resolveIsDark(systemDark)
    val context = LocalContext.current

    val colorScheme: ColorScheme = when (themeState.colorSource) {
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
    }.let { if (themeState.themeMode == ThemeMode.BLACK) it.crushToBlack() else it }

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
