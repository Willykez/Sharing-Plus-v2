package com.willykez.misale.ui.reading

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willykez.misale.data.bible.BibleVerse
import com.willykez.misale.data.bible.ScriptureLookupResult
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.model.ReadingGroup
import com.willykez.misale.data.model.ReadingTab
import com.willykez.misale.ui.components.LiturgicalColorChip
import com.willykez.misale.ui.theme.liturgicalColorFor
import com.willykez.misale.ui.theme.liturgicalColorLabel
import android.content.Intent
import android.net.Uri

/**
 * Renders a day's title/color caption plus an expandable accordion of its
 * reading tabs. Owns its own [ReadingsAccordionViewModel] instance (scoped
 * to whichever NavHost destination hosts it), and re-syncs that ViewModel
 * to [liturgy] whenever the displayed day changes.
 */
@Composable
fun ReadingsAccordionSection(
    liturgy: DayLiturgy,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true,
    accordionViewModel: ReadingsAccordionViewModel = viewModel(),
) {
    val state by accordionViewModel.uiState.collectAsState()

    LaunchedEffect(liturgy.date) {
        accordionViewModel.showDay(liturgy.date, liturgy.readingGroups)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showHeader) {
            ReadingsHeader(liturgy)
        }

        if (liturgy.readingGroups.size > 1) {
            ServiceChipRow(
                groups = liturgy.readingGroups,
                selectedIndex = state.groupIndex,
                onSelect = accordionViewModel::selectGroup,
            )
        }

        val group = state.groups.getOrNull(state.groupIndex)
        if (group == null || group.tabs.isEmpty()) {
            Text(
                group?.note ?: "Masomo ya siku hii hayapatikani kwenye kanzidata bado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            group.tabs.forEach { tab ->
                AccordionRow(
                    tab = tab,
                    expanded = state.expandedTabKey == tab.key,
                    isLoading = state.loadingKey == tab.key,
                    lookup = state.scriptureCache[tab.key],
                    onToggle = { accordionViewModel.toggleTab(tab) },
                )
            }
        }
    }
}

@Composable
private fun ReadingsHeader(liturgy: DayLiturgy) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiturgicalColorChip(
                colorHex = liturgicalColorFor(liturgy.liturgicalColorKey),
                label = liturgicalColorLabel(liturgy.liturgicalColorKey),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(liturgy.title, style = MaterialTheme.typography.headlineMedium)
        val captionParts = buildList {
            liturgy.sundayCycle?.let { add("Mwaka ${it.name}") }
            liturgy.weekdayCycle?.let { add("Mzunguko ${it.name}") }
        }
        if (captionParts.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                captionParts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ServiceChipRow(groups: List<ReadingGroup>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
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

private fun iconFor(tab: ReadingTab): ImageVector = when {
    tab.key.startsWith("INJILI") -> Icons.Filled.AutoStories
    tab.key.startsWith("WIMBO") || tab.key.startsWith("SHANGILIO") -> Icons.Filled.MusicNote
    else -> Icons.AutoMirrored.Filled.MenuBook
}

@Composable
private fun AccordionRow(
    tab: ReadingTab,
    expanded: Boolean,
    isLoading: Boolean,
    lookup: ScriptureLookupResult?,
    onToggle: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron-rotation",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.large)
            .clickable(onClick = onToggle)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(iconFor(tab), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tab.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(tab.reference, style = MaterialTheme.typography.titleMedium)
            }
            IconButton(onClick = {
                val text = if (lookup is ScriptureLookupResult.Found) {
                    "${tab.label}: ${tab.reference}\n" + lookup.verses.joinToString(" ") { "${it.verse} ${it.text}" }
                } else {
                    "${tab.label}: ${tab.reference}"
                }
                clipboard.setText(AnnotatedString(text))
                Toast.makeText(context, "Imenakiliwa", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Nakili", modifier = Modifier.size(18.dp))
            }
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Kunja" else "Panua",
                modifier = Modifier.size(22.dp).rotate(rotation),
            )
        }

        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))
                when {
                    isLoading -> Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                    lookup is ScriptureLookupResult.Found -> {
                        Text("Somo kutoka kitabu cha ${lookup.bookTitle}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        VerseList(lookup.verses)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (tab.key.startsWith("INJILI")) "Injili ya Bwana." else "Neno la Bwana.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    lookup is ScriptureLookupResult.BookUnavailable -> ReferenceOnlyNotice(
                        tab.reference,
                        "Kitabu cha ${lookup.bookName} (Deuterokanoni/Vitabu vya Ziada vya Agano la Kale) hakipo kwenye Biblia iliyopakiwa kwenye programu hii.",
                    )
                    else -> ReferenceOnlyNotice(
                        tab.reference,
                        "Andiko hili haliwezi kuonyeshwa moja kwa moja hapa.",
                    )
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
                if (lastChapter != null) Spacer(Modifier.height(6.dp))
                Text("Sura ya ${verse.chapter}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                lastChapter = verse.chapter
            }
            Row(modifier = Modifier.padding(bottom = 8.dp)) {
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
    Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = {
        val query = Uri.encode(reference)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.bible.com/search/bible?q=$query")))
    }) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Fungua kwenye Biblia")
    }
}
