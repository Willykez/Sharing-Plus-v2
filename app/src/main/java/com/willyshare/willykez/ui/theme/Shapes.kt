package com.willyshare.willykez.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val SparkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Device chips in [com.willyshare.willykez.ui.components.SignalLink] use this - rounder than
 *  [SparkShapes.large] so they read as "pill", not "card". */
val ChipShape = RoundedCornerShape(50)
