package com.willykez.misale.ui.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.willykez.misale.data.DayResult
import com.willykez.misale.ui.components.DailyReadingsView
import com.willykez.misale.ui.components.LedgerPage

@Composable
fun HomeScreen(todayResult: DayResult, colorDescription: String?, modifier: Modifier = Modifier) {
    LedgerPage(todayResult.resolved.color, modifier.fillMaxSize()) {
        DailyReadingsView(dayResult = todayResult, colorDescription = colorDescription, showDateNav = false)
    }
}
