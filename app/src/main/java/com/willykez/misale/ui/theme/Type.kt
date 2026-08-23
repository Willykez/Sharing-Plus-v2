package com.willykez.misale.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// The original Stitch prototypes use "Inter" (UI chrome) and "Merriweather"
// (headlines / scripture) via Google Fonts. Rather than bundling third-party
// font binaries into this repo, we map those roles onto the closest system
// font families so the project builds fully offline out of the box:
//   - Merriweather (serif, sacred/headline text)  -> FontFamily.Serif
//   - Inter (grotesque sans, UI chrome)            -> FontFamily.SansSerif
// Swap these two FontFamily values for real GoogleFont() downloadable-font
// references (or bundled .ttf files under res/font) if you want pixel-exact
// typography -- see README "Fonts" section.
val MerriweatherFontFamily = FontFamily.Serif
val InterFontFamily = FontFamily.SansSerif

// Named styles mirroring the Tailwind "fontSize" tokens from the prototype
// (headline-lg, display-sacred, scripture-body, scripture-verse, ui-label-*,
// ui-caption).
object MisaleTextStyles {
    val displaySacred = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp
    )
    val headlineLg = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    )
    val headlineLgMobile = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp
    )
    val scriptureBody = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 32.sp
    )
    val scriptureItalic = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 18.sp,
        lineHeight = 30.sp
    )
    val scriptureVerseNum = TextStyle(
        fontFamily = MerriweatherFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
    val uiLabelLg = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    )
    val uiLabelMd = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
    val uiCaption = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp
    )
}

val MisaleTypography = Typography(
    displayLarge = MisaleTextStyles.displaySacred,
    headlineLarge = MisaleTextStyles.headlineLg,
    headlineMedium = MisaleTextStyles.headlineLgMobile,
    bodyLarge = MisaleTextStyles.scriptureBody,
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = MisaleTextStyles.uiLabelLg,
    labelMedium = MisaleTextStyles.uiLabelMd,
    labelSmall = MisaleTextStyles.uiCaption,
    titleLarge = MisaleTextStyles.headlineLgMobile,
    titleMedium = MisaleTextStyles.uiLabelLg,
)
