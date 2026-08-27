package com.willyshare.willykez.ui.theme

import androidx.compose.ui.graphics.Color
import com.willyshare.willykez.data.ColorSource

/**
 * Sharing Plus's identity is two devices meeting, not a single brand hue - every screen that
 * shows a live link (Dashboard, Send, Receive, Transferring, the PIN overlay) renders "this
 * device" and "the peer" in two distinct, fixed accents that hold regardless of the active
 * Material palette. They deliberately don't move with theming - a stable visual grammar for
 * "which side is which" matters more here than palette purity.
 */
object BeaconColors {
    val thisDevice = Color(0xFF1BA6A6) // beacon teal
    val thisDeviceDim = Color(0xFF0E5C5C)
    val peerDevice = Color(0xFFE8A63C) // beacon amber
    val peerDeviceDim = Color(0xFF7A5A1E)
    val linkIdle = Color(0xFF5B6472) // slate - unlinked/searching
}

/** Default seed when no Material You / curated / custom source is active. */
val DefaultSeed = Color(0xFF1BA6A6)

/** Seed hex for each [ColorSource] curated entry - fed straight to material-kolor. */
val CuratedSeeds: Map<ColorSource, Color> = mapOf(
    ColorSource.CURATED_EMBER to Color(0xFFD9622B),
    ColorSource.CURATED_GROVE to Color(0xFF3F7D4F),
    ColorSource.CURATED_HONEY to Color(0xFFE8A63C),
    ColorSource.CURATED_OCEAN to Color(0xFF1F7A8C),
    ColorSource.CURATED_IRIS to Color(0xFF6C5CE7),
    ColorSource.CURATED_DUSK to Color(0xFF5B4B8A),
    ColorSource.CURATED_BERRY to Color(0xFFB23A6B),
)

/** Display name shown in the Appearance sheet for each curated palette. */
val CuratedNames: Map<ColorSource, String> = mapOf(
    ColorSource.CURATED_EMBER to "Ember",
    ColorSource.CURATED_GROVE to "Grove",
    ColorSource.CURATED_HONEY to "Honey",
    ColorSource.CURATED_OCEAN to "Ocean",
    ColorSource.CURATED_IRIS to "Iris",
    ColorSource.CURATED_DUSK to "Dusk",
    ColorSource.CURATED_BERRY to "Berry",
)
