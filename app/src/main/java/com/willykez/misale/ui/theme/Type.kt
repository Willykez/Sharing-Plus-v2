package com.willykez.misale.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// The old pairing (serif body / sans chrome) is inverted for this redesign. Serif is now
// reserved for the big date numeral and the day's headline only — a display face used with
// restraint. Every structural label (eyebrows, sigla, meta lines, nav) is set in monospace,
// tracked out like a typewritten index. Reading citations themselves sit in plain sans —
// they're short reference strings, not prose, and need to read cleanly in a single line.
val DisplayFont = FontFamily.Serif
val IndexFont = FontFamily.Monospace
val TextFont = FontFamily.SansSerif

val MisaleTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Normal, fontSize = 64.sp, lineHeight = 64.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = IndexFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.2.sp),
    titleMedium = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = IndexFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.4.sp),
    bodyLarge = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = IndexFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.4.sp),
    labelMedium = TextStyle(fontFamily = IndexFont, fontWeight = FontWeight.Normal, fontSize = 11.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFamily = IndexFont, fontWeight = FontWeight.Normal, fontSize = 10.sp, letterSpacing = 1.sp),
)
