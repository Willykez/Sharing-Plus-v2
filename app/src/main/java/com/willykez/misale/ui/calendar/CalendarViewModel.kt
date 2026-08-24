package com.willykez.misale.ui.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.model.DaySummary
import com.willykez.misale.data.repo.LectionaryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val days: List<DaySummary> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedLiturgy: DayLiturgy? = null,
    val isLoading: Boolean = true,
    val isSelectedDayLoading: Boolean = true,
)

class CalendarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LectionaryRepository.getInstance(application)

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        loadMonth(YearMonth.now())
    }

    fun selectDate(date: LocalDate) {
        _uiState.value = _uiState.value.copy(selectedDate = date)
        loadSelectedDay(date)
    }

    fun goToPreviousMonth() = loadMonth(_uiState.value.month.minusMonths(1))
    fun goToNextMonth() = loadMonth(_uiState.value.month.plusMonths(1))

    private fun loadMonth(month: YearMonth) {
        _uiState.value = _uiState.value.copy(month = month, isLoading = true)
        viewModelScope.launch {
            val summaries = repository.monthSummaries(month)
            val today = LocalDate.now()
            val newSelection = if (YearMonth.from(today) == month) today else month.atDay(1)
            _uiState.value = _uiState.value.copy(month = month, days = summaries, isLoading = false, selectedDate = newSelection)
            loadSelectedDay(newSelection)
        }
    }

    private fun loadSelectedDay(date: LocalDate) {
        _uiState.value = _uiState.value.copy(isSelectedDayLoading = true)
        viewModelScope.launch {
            val liturgy = repository.dayLiturgy(date)
            // Guard against a stale response landing after the user has
            // already tapped a different day again.
            if (_uiState.value.selectedDate == date) {
                _uiState.value = _uiState.value.copy(selectedLiturgy = liturgy, isSelectedDayLoading = false)
            }
        }
    }
}
