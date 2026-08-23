package com.willykez.misale.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willykez.misale.data.engine.SwahiliDateFormat
import com.willykez.misale.data.model.DaySummary
import com.willykez.misale.ui.components.LiturgicalColorChip
import com.willykez.misale.ui.components.MisaleBrandTopBar
import com.willykez.misale.ui.theme.liturgicalColorFor
import com.willykez.misale.ui.theme.liturgicalColorLabel
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun CalendarScreen(
    onOpenReadings: (LocalDate) -> Unit,
    viewModel: CalendarViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        MisaleBrandTopBar()
        MonthHeader(
            month = state.month,
            onPrevious = viewModel::goToPreviousMonth,
            onNext = viewModel::goToNextMonth,
        )
        WeekdayHeaderRow()
        if (state.isLoading) {
            Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            MonthGrid(
                month = state.month,
                days = state.days,
                selectedDate = state.selectedDate,
                onSelect = viewModel::selectDate,
            )
        }
        Spacer(Modifier.height(12.dp))
        val selectedSummary = state.days.firstOrNull { it.date == state.selectedDate }
        if (selectedSummary != null) {
            SelectedDayCard(selectedSummary, onOpenReadings)
        }
    }
}

@Composable
private fun MonthHeader(month: java.time.YearMonth, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(SwahiliDateFormat.monthYear(month.atDay(1)), style = MaterialTheme.typography.headlineMedium)
        Row {
            IconButton(onClick = onPrevious) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Mwezi Uliopita") }
            IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, contentDescription = "Mwezi Ujao") }
        }
    }
}

@Composable
private fun WeekdayHeaderRow() {
    val order = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        order.forEach { dow ->
            Text(
                SwahiliDateFormat.weekdayShortCode(dow),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = if (dow == DayOfWeek.SUNDAY) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: java.time.YearMonth,
    days: List<DaySummary>,
    selectedDate: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val firstOfMonth = month.atDay(1)
    // Monday-first grid: how many blank cells precede day 1.
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val cells = mutableListOf<DaySummary?>()
    repeat(leadingBlanks) { cells += null }
    cells += days
    while (cells.size % 7 != 0) cells += null

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { summary ->
                    Box(modifier = Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        if (summary == null) {
                            Spacer(Modifier.size(40.dp))
                        } else {
                            DayCell(summary = summary, selected = summary.date == selectedDate, onClick = { onSelect(summary.date) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(summary: DaySummary, selected: Boolean, onClick: () -> Unit) {
    val dotColor = liturgicalColorFor(summary.liturgicalColorKey)
    val isToday = summary.date == LocalDate.now()
    Column(
        modifier = Modifier
            .size(40.dp)
            .then(
                if (selected) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                else Modifier
            )
            .then(
                if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                else Modifier
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            summary.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        )
        Box(modifier = Modifier.padding(top = 2.dp).size(6.dp).background(dotColor, CircleShape))
    }
}

@Composable
private fun SelectedDayCard(summary: DaySummary, onOpenReadings: (LocalDate) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(SwahiliDateFormat.fullDate(summary.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(summary.title, style = MaterialTheme.typography.headlineMedium)
                }
                LiturgicalColorChip(
                    colorHex = liturgicalColorFor(summary.liturgicalColorKey),
                    label = liturgicalColorLabel(summary.liturgicalColorKey),
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onOpenReadings(summary.date) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Angalia Masomo")
            }
        }
    }
}
