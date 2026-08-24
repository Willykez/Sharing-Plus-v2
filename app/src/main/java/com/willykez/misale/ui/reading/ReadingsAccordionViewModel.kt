package com.willykez.misale.ui.reading

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.willykez.misale.data.bible.BibleRepository
import com.willykez.misale.data.bible.ScriptureLookupResult
import com.willykez.misale.data.model.ReadingGroup
import com.willykez.misale.data.model.ReadingTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AccordionUiState(
    val date: LocalDate? = null,
    val groups: List<ReadingGroup> = emptyList(),
    val groupIndex: Int = 0,
    val expandedTabKey: String? = null,
    val scriptureCache: Map<String, ScriptureLookupResult> = emptyMap(),
    val loadingKey: String? = null,
)

/**
 * Owns the expand/collapse + lazy scripture-lookup state for a reading
 * accordion (see [com.willykez.misale.ui.reading.ReadingsAccordionSection]).
 * Both HomeScreen and CalendarScreen create their own instance of this via
 * `viewModel()` (each screen is a separate NavHost destination, so each gets
 * its own ViewModelStore -- these are two independent instances, not a
 * shared singleton).
 */
class ReadingsAccordionViewModel(application: Application) : AndroidViewModel(application) {

    private var bibleRepository: BibleRepository? = null

    private val _uiState = MutableStateFlow(AccordionUiState())
    val uiState: StateFlow<AccordionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            bibleRepository = BibleRepository.getInstance(getApplication())
            // If the user expanded a row before the DB finished copying/opening,
            // retry it now that the repository is actually ready.
            val state = _uiState.value
            val expandedTab = state.groups.getOrNull(state.groupIndex)?.tabs
                ?.firstOrNull { it.key == state.expandedTabKey }
            if (expandedTab != null && !state.scriptureCache.containsKey(expandedTab.key)) {
                loadScripture(expandedTab)
            }
        }
    }

    /** Call whenever the day being displayed changes (Home: once, for
     * "today"; Calendar: every time the user taps a different date). A
     * no-op if [date] is already the day being shown, so the user's
     * expanded row and any already-loaded scripture text survive
     * unrelated recompositions. */
    fun showDay(date: LocalDate, groups: List<ReadingGroup>) {
        if (_uiState.value.date == date) return
        _uiState.value = AccordionUiState(date = date, groups = groups)
    }

    fun selectGroup(index: Int) {
        _uiState.value = _uiState.value.copy(groupIndex = index, expandedTabKey = null)
    }

    fun toggleTab(tab: ReadingTab) {
        val state = _uiState.value
        val nowExpanded = state.expandedTabKey != tab.key
        _uiState.value = state.copy(expandedTabKey = if (nowExpanded) tab.key else null)
        if (nowExpanded && !state.scriptureCache.containsKey(tab.key)) {
            loadScripture(tab)
        }
    }

    private fun loadScripture(tab: ReadingTab) {
        val bible = bibleRepository ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loadingKey = tab.key)
            val result = bible.lookup(tab.reference)
            val current = _uiState.value
            _uiState.value = current.copy(
                loadingKey = null,
                scriptureCache = current.scriptureCache + (tab.key to result),
            )
        }
    }
}
