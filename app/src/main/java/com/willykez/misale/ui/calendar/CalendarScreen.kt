package com.willykez.misale.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.willykez.misale.data.DayResult
import com.willykez.misale.ui.components.DailyReadingsView
import com.willykez.misale.ui.components.LedgerPage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    selectedResult: DayResult,
    colorDescription: String?,
    onSelectDate: (LocalDate) -> Unit,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant

    LedgerPage(selectedResult.resolved.color, modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp, end = 26.dp, start = 22.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    "CHAGUA TAREHE ↦",
                    style = MaterialTheme.typography.labelLarge,
                    color = onBgDim,
                    modifier = Modifier.clickable { showPicker = true }
                )
            }
            DailyReadingsView(
                dayResult = selectedResult,
                colorDescription = colorDescription,
                showDateNav = true,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay,
                onJumpToToday = onJumpToToday,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedResult.resolved.date
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onSelectDate(date)
                    }
                    showPicker = false
                }) { Text("NENDA") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("GHAIRI") } }
        ) {
            DatePicker(state = state)
        }
    }
}
