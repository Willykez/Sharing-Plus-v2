package com.willykez.misale.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.ReadingPresenter
import com.willykez.misale.data.DayResult
import com.willykez.misale.ui.theme.seasonAccent

private val swMonths = listOf(
    "Januari", "Februari", "Machi", "Aprili", "Mei", "Juni",
    "Julai", "Agosti", "Septemba", "Oktoba", "Novemba", "Desemba"
)
private val swWeekdays = listOf("Jumatatu", "Jumanne", "Jumatano", "Alhamisi", "Ijumaa", "Jumamosi", "Jumapili")

/** The ordo page: a ledger date-stamp header, then every reading as a numbered index row. */
@Composable
fun DailyReadingsView(
    dayResult: DayResult,
    colorDescription: String? = null,
    showDateNav: Boolean = false,
    onPrevDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onJumpToToday: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val resolved = dayResult.resolved
    val accent = seasonAccent(resolved.color)
    val onBg = MaterialTheme.colorScheme.onBackground
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
    val rule = MaterialTheme.colorScheme.outline
    val d = resolved.date
    var descExpanded by remember(resolved.date) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 26.dp, top = 22.dp, bottom = 28.dp)
    ) {
        item {
            Column {
                if (showDateNav) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "‹ NYUMA",
                            style = MaterialTheme.typography.labelLarge,
                            color = onBgDim,
                            modifier = Modifier.clickable { onPrevDay() }
                        )
                        Text(
                            "LEO",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            modifier = Modifier.clickable { onJumpToToday() }
                        )
                        Text(
                            "MBELE ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = onBgDim,
                            modifier = Modifier.clickable { onNextDay() }
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }

                Text(resolved.season.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = onBgDim)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${d.dayOfMonth}", style = MaterialTheme.typography.displayLarge, color = onBg)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Text(swMonths[d.monthValue - 1].uppercase(), style = MaterialTheme.typography.titleLarge, color = onBg)
                        Text(
                            "${swWeekdays[d.dayOfWeek.value - 1]} · ${d.year}",
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgDim
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(accent))
                Spacer(Modifier.height(14.dp))

                Text(
                    resolved.overridingSaint?.jina ?: resolved.label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = onBg
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .animateContentSize()
                        .clickable(enabled = !colorDescription.isNullOrBlank()) { descExpanded = !descExpanded }
                ) {
                    Text(
                        "RANGI — ${resolved.color.swahili.uppercase()}"
                            + (resolved.cycleYear?.let { " · MWAKA $it" } ?: "")
                            + (resolved.weekdayCycle?.let { " · MZUNGUKO $it" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    if (!colorDescription.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (descExpanded) "[FICHA]" else "[ELEZA]",
                            style = MaterialTheme.typography.labelSmall,
                            color = onBgDim
                        )
                    }
                }
                if (descExpanded && !colorDescription.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(colorDescription, style = MaterialTheme.typography.bodyMedium, color = onBgDim)
                }

                resolved.overridingSaint?.let { saint ->
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "${saint.daraja.uppercase()} — ${resolved.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    if (!saint.wasifu.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(saint.wasifu, style = MaterialTheme.typography.bodyMedium, color = onBg.copy(alpha = 0.92f))
                    }
                }
                dayResult.optionalMemorial?.let { memorial ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "* Leo pia ni ukumbusho wa hiari wa ${memorial.jina}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onBgDim
                    )
                }

                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
            }
        }

        val items = ReadingPresenter.present(dayResult.readings)
        itemsIndexed(items) { index, item ->
            ReadingRow(
                kind = kindFor(item.kindKey),
                citation = item.citation,
                color = resolved.color,
                label = item.label,
                showRule = index != items.lastIndex
            )
        }

        if (items.isEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Hamna masomo yaliyopatikana kwa siku hii kwenye hifadhidata.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onBgDim
                )
            }
        }
    }
}

private fun kindFor(key: String) = ReadingKind.entries.first { it.name == key }
