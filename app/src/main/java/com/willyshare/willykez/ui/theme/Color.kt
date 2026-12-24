package com.willyshare.willykez.ui.theme

import androidx.compose.ui.graphics.Color
import com.willyshare.willykez.data.ColorSource

/**
 * Dual-beacon semantic palette: "this device" is always Electric Teal,
 * "the peer" is Solar Amber, verification is Signal Indigo, and error is Coral.
 */
object BeaconColors {
    val thisDevice = Color(0xFF00BFA6)
    val thisDeviceDim = Color(0xFF0C5C52)
    val peerDevice = Color(0xFFFF9F43)
    val peerDeviceDim = Color(0xFF7A4F1C)
    val verify = Color(0xFF6C8CFF)
    val danger = Color(0xFFFF5C5C)
    val success = Color(0xFF22C55E)
    val linkIdle = Color(0xFF64748B)
}

/** Default seed when using the signature Relay theme. */
val DefaultSeed = Color(0xFF00BFA6)

val CuratedSeeds: Map<ColorSource, Color> = mapOf(
    ColorSource.CURATED_EMBER to Color(0xFFFF6B35),
    ColorSource.CURATED_GROVE to Color(0xFF2E9E6B),
    ColorSource.CURATED_HONEY to Color(0xFFF5A623),
    ColorSource.CURATED_OCEAN to Color(0xFF0EA5E9),
    ColorSource.CURATED_IRIS to Color(0xFF7C6CFF),
    ColorSource.CURATED_DUSK to Color(0xFF6B5B95),
    ColorSource.CURATED_BERRY to Color(0xFFD9468F),
)

val CuratedNames: Map<ColorSource, String> = mapOf(
    ColorSource.CURATED_EMBER to "Ember",
    ColorSource.CURATED_GROVE to "Grove",
    ColorSource.CURATED_HONEY to "Honey",
    ColorSource.CURATED_OCEAN to "Ocean",
    ColorSource.CURATED_IRIS to "Iris",
    ColorSource.CURATED_DUSK to "Dusk",
    ColorSource.CURATED_BERRY to "Berry",
)

// Tuned obsidian-slate dark base and crisp porcelain light base
val DarkCanvas = Color(0xFF0B1117)
val DarkSurfaceLow = Color(0xFF101822)
val DarkSurface = Color(0xFF141E2A)
val DarkSurfaceHigh = Color(0xFF1B2736)
val DarkSurfaceHighest = Color(0xFF233245)

val LightCanvas = Color(0xFFF4F7FA)
val LightSurfaceLow = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF8FAFC)
val LightSurfaceHigh = Color(0xFFEEF2F6)
val LightSurfaceHighest = Color(0xFFE3E9F0)
