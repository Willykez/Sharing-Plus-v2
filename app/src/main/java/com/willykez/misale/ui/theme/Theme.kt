package com.willykez.misale.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.LiturgicalColor

/**
 * MISALE, redrawn: not a glowing screen but a printed *ordo* — the plain typewritten
 * booklet a sacristan keeps listing which readings belong to which day. No glass, no
 * radial glow, no soft-tinted rounded cards. Square corners, hairline rules, and a
 * single flat ribbon of the day's liturgical colour along the trailing edge — the way
 * a real missal marks its place with one ribbon rather than tinting every page.
 */

/** User-facing choice, persisted via SettingsStore; SYSTEM follows the device setting. */
enum class ThemeMode(val label: String) {
    SYSTEM("Fuata Mfumo"),
    LIGHT("Karatasi"),
    DARK("Wino")
}

// --- "Wino" (ink) — a cool blue-black slate ground, not the old warm near-black-purple ---
val InkGround = Color(0xFF14171B)
val InkSurface = Color(0xFF1B1F24)
val InkText = Color(0xFFEDE9DC)
val InkTextDim = Color(0xFF8D949B)
val InkRule = Color(0xFF31373E)

// --- "Karatasi" (paper) — bone ledger paper with blue-black ink, not warm parchment ---
val PaperGround = Color(0xFFEFEBDD)
val PaperSurface = Color(0xFFE6E1D0)
val PaperText = Color(0xFF181B1F)
val PaperTextDim = Color(0xFF5A6067)
val PaperRule = Color(0xFFC5BFAA)

fun seasonAccent(color: LiturgicalColor): Color = Color(color.hex)

@Composable
fun isDarkThemeActive(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Square corners, full stop — the one deliberate geometry rule for this redesign. */
val LedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun MisaleTheme(accent: LiturgicalColor, darkTheme: Boolean, content: @Composable () -> Unit) {
    val accentColor = seasonAccent(accent)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = InkText,
            secondary = accentColor,
            background = InkGround,
            onBackground = InkText,
            surface = InkSurface,
            onSurface = InkText,
            surfaceVariant = InkSurface,
            onSurfaceVariant = InkTextDim,
            outline = InkRule
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            onPrimary = PaperGround,
            secondary = accentColor,
            background = PaperGround,
            onBackground = PaperText,
            surface = PaperSurface,
            onSurface = PaperText,
            surfaceVariant = PaperSurface,
            onSurfaceVariant = PaperTextDim,
            outline = PaperRule
        )
    }
    MaterialTheme(colorScheme = scheme, typography = MisaleTypography, shapes = LedgerShapes, content = content)
}
