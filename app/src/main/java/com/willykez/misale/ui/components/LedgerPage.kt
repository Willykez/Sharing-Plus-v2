package com.willykez.misale.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.ui.theme.seasonAccent

/**
 * A real missal keeps its place with a ribbon, not a coloured wash across the whole page.
 * This is that ribbon: a single flat bar of the day's liturgical colour along the trailing
 * edge, over an otherwise perfectly flat ledger background. It's the only place in the
 * whole app where the season's colour appears at full strength — everywhere else it's a
 * thin rule or a small mark, on purpose.
 */
@Composable
fun LedgerPage(color: LiturgicalColor, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val accent by animateColorAsState(seasonAccent(color), tween(500), label = "ribbon")
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        content()
        Box(
            Modifier
                .fillMaxHeight()
                .width(5.dp)
                .align(Alignment.CenterEnd)
                .background(accent)
        )
    }
}
