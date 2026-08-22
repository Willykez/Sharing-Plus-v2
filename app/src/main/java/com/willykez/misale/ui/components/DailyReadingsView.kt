package com.willykez.misale.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.willykez.misale.core.ReadingPresenter
import com.willykez.misale.data.DayResult
import com.willykez.misale.ui.theme.seasonAccent

private val swMonths = listOf(
    "Januari", "Februari", "Machi", "Aprili", "Mei", "Juni",
    "Julai", "Agosti", "Septemba", "Oktoba", "Novemba", "Desemba"
)
private val swWeekdays = listOf("Jumatatu", "Jumanne", "Jumatano", "Alhamisi", "Ijumaa", "Jumamosi", "Jumapili")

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
    val d = resolved.date
    val dateLine = "${swWeekdays[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${swMonths[d.monthValue - 1]} ${d.year}"
    var colorInfoExpanded by remember(resolved.date) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                if (showDateNav) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPrevDay) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Siku iliyopita", tint = onBg)
                        }
                        TextButton(onClick = onJumpToToday) {
                            Icon(Icons.Filled.Today, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Leo", color = accent, style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = onNextDay) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Siku ijayo", tint = onBg)
                        }
                    }
                }

                Text(dateLine, style = MaterialTheme.typography.labelMedium, color = onBgDim)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiturgicalSeal(resolved.color, size = 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .animateContentSize()
                            .clickable(enabled = !colorDescription.isNullOrBlank()) { colorInfoExpanded = !colorInfoExpanded }
                    ) {
                        Text(
                            resolved.overridingSaint?.jina ?: resolved.label,
                            style = MaterialTheme.typography.headlineSmall,
                            color = onBg
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Rangi ya Liturujia: ${resolved.color.swahili}"
                                        + (resolved.cycleYear?.let { " · Mwaka $it" } ?: "")
                                        + (resolved.weekdayCycle?.let { " · Mzunguko $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            if (!colorDescription.isNullOrBlank()) {
                                Icon(
                                    if (colorInfoExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Kuhusu rangi hii",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (colorInfoExpanded && !colorDescription.isNullOrBlank()) {
                            Text(
                                colorDescription,
                                style = MaterialTheme.typography.labelMedium,
                                color = onBgDim,
                                fontStyle = FontStyle.Italic,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                resolved.overridingSaint?.let { saint ->
                    Spacer(Modifier.height(10.dp))
                    AssistChip(text = "${saint.daraja} — ${resolved.label}", accentHex = accent)
                    if (!saint.wasifu.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            saint.wasifu,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = onBg.copy(alpha = 0.9f)
                        )
                    }
                }
                dayResult.optionalMemorial?.let { memorial ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = onBgDim, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Leo pia ni ukumbusho wa hiari wa ${memorial.jina}",
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgDim,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }
            }
        }

        val items = ReadingPresenter.present(dayResult.readings)
        items(items) { item ->
            ReadingBlock(
                kind = kindFor(item.kindKey),
                citation = item.citation,
                color = resolved.color,
                label = item.label
            )
        }

        if (items.isEmpty()) {
            item {
                Text(
                    "Hamna masomo yaliyopatikana kwa siku hii kwenye hifadhidata.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onBgDim
                )
            }
        }
    }
}

@Composable
private fun AssistChip(text: String, accentHex: androidx.compose.ui.graphics.Color) {
    Surface(
        color = accentHex.copy(alpha = 0.18f),
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = accentHex
        )
    }
}

private fun kindFor(key: String) = com.willykez.misale.ui.components.ReadingKind.entries.first {
    it.name == key
}
