package com.willyshare.willykez.ui.components

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A flat fill in the theme's background color - deliberately plain. This used to draw a
 * two-tone radial gradient wash (this device's teal, the peer's amber, slowly drifting), but
 * that wash only ever covered the main NavHost content: bottom sheets and dialogs (the QR
 * code sheet, the scan dialog, the PIN overlay) are separate Compose surfaces that render with
 * their own solid Material3 container color and were never going to pick up the same
 * decoration without piping it into every one of them individually. The result read as
 * inconsistent - gradient on some screens, flat on others - rather than as a cohesive look, so
 * this now matches what every other surface already does: solid, everywhere.
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.background
    androidx.compose.foundation.layout.Box(modifier = modifier.background(bg))
}
