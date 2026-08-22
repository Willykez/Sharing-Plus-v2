package com.willykez.misale.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.willykez.misale.data.DayResult
import com.willykez.misale.ui.components.DailyReadingsView
import com.willykez.misale.ui.components.SeasonBackdrop

@Composable
fun HomeScreen(todayResult: DayResult, colorDescription: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        SeasonBackdrop(todayResult.resolved.color)
        DailyReadingsView(dayResult = todayResult, colorDescription = colorDescription, showDateNav = false)
    }
}
