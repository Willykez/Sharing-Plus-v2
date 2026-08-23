package com.willykez.misale.ui.reading

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willykez.misale.data.bible.BibleVerse
import com.willykez.misale.data.bible.ScriptureLookupResult
import com.willykez.misale.data.engine.SwahiliDateFormat
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.model.ReadingGroup
import com.willykez.misale.data.model.ReadingTab
import com.willykez.misale.ui.components.MisaleDetailTopBar

@Composable
fun ReadingScreen(
    onBack: () -> Unit,
    viewModel: ReadingViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        MisaleDetailTopBar(title = "Masomo ya Misa", onBack = onBack)
        val liturgy = state.liturgy
        if (state.loading || liturgy == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        DateBanner(liturgy)

        if (liturgy.readingGroups.size > 1) {
            ServiceChipRow(
                groups = liturgy.readingGroups,
                selectedIndex = state.groupIndex,
                onSelect = viewModel::selectGroup,
            )
        }

        val group = liturgy.readingGroups.getOrNull(state.groupIndex)
        if (group == null || group.tabs.isEmpty()) {
            EmptyReadingsNotice(group?.note)
            return@Column
        }

        ScrollableTabRow(
            selectedTabIndex = state.tabIndex.coerceIn(0, group.tabs.lastIndex),
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 16.dp,
        ) {
            group.tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = index == state.tabIndex,
                    onClick = { viewModel.selectTab(index) },
                    text = { Text(tab.label) },
                )
            }
        }

        val currentTab = group.tabs.getOrNull(state.tabIndex)
        if (currentTab != null) {
            ReadingContent(
                tab = currentTab,
                lookup = state.scriptureCache[currentTab.key],
                isLoading = state.scriptureLoading && !state.scriptureCache.containsKey(currentTab.key),
                modifier = Modifier.weight(1f),
            )
            NextTabBar(
                group = group,
                tabIndex = state.tabIndex,
                onNext = { viewModel.selectTab(state.tabIndex + 1) },
            )
        }
    }
}

@Composable
private fun DateBanner(liturgy: DayLiturgy) {
    // Kept solid on MaterialTheme.colorScheme.primary (matching the original
    // mockup) rather than the day's liturgical color, since some liturgical
    // colors (white/gold, rose) don't have reliable contrast against the
    // white banner text used here.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .padding(vertical = 16.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            liturgy.subtitle?.uppercase() ?: SwahiliDateFormat.weekdayName(liturgy.date.dayOfWeek).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
        )
        Text(
            "${liturgy.date.dayOfMonth} ${liturgy.date.month.let { SwahiliDateFormat.monthName(it) }} ${liturgy.date.year}",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            liturgy.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun ServiceChipRow(groups: List<ReadingGroup>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEachIndexed { index, group ->
            FilterChip(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                label = { Text(group.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun ReadingContent(
    tab: ReadingTab,
    lookup: ScriptureLookupResult?,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(tab.label.uppercase(), style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(12.dp))

                    when {
                        isLoading -> {
                            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        lookup is ScriptureLookupResult.Found -> {
                            Text(
                                "Somo kutoka kitabu cha ${lookup.bookTitle}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tab.reference,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            VerseList(lookup.verses)
                            Spacer(Modifier.height(20.dp))
                            Text(
                                closingAcclamation(tab.label),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        lookup is ScriptureLookupResult.BookUnavailable -> {
                            ReferenceOnlyNotice(
                                reference = tab.reference,
                                note = "Kitabu cha ${lookup.bookName} (Deuterokanoni/Vitabu vya Ziada vya Agano la Kale) hakipo kwenye Biblia iliyopakiwa kwenye programu hii. Tafadhali tumia Biblia yenye vitabu kamili vya Kikatoliki kusoma somo hili kikamilifu.",
                            )
                        }
                        else -> {
                            ReferenceOnlyNotice(
                                reference = tab.reference,
                                note = "Andiko hili haliwezi kuonyeshwa moja kwa moja hapa. Tumia kitufe hapa chini kulifungua kwenye programu yako ya Biblia.",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerseList(verses: List<BibleVerse>) {
    Column {
        var lastChapter: Int? = null
        verses.forEach { verse ->
            if (verse.chapter != lastChapter) {
                if (lastChapter != null) Spacer(Modifier.height(8.dp))
                Text(
                    "Sura ya ${verse.chapter}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                lastChapter = verse.chapter
            }
            Row(modifier = Modifier.padding(bottom = 10.dp)) {
                Text(
                    "${verse.verse} ",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(verse.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ReferenceOnlyNotice(reference: String, note: String) {
    val context = LocalContext.current
    Text(reference, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(12.dp))
    Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(16.dp))
    OutlinedButton(onClick = {
        val query = Uri.encode(reference)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.bible.com/search/bible?q=$query"))
        context.startActivity(intent)
    }) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Fungua kwenye Biblia")
    }
}

@Composable
private fun EmptyReadingsNotice(note: String?) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            note ?: "Masomo ya siku hii hayapatikani kwenye kanzidata bado.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NextTabBar(group: ReadingGroup, tabIndex: Int, onNext: () -> Unit) {
    val next = group.tabs.getOrNull(tabIndex + 1) ?: return
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Button(onClick = onNext, shape = RoundedCornerShape(50)) {
            Text("Inayofuata: ${next.label}")
            Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

private fun closingAcclamation(tabLabel: String): String = when {
    tabLabel.contains("Injili") -> "Injili ya Bwana."
    else -> "Neno la Bwana."
}
