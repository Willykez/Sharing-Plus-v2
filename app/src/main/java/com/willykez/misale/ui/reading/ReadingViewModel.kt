package com.willykez.misale.ui.reading

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.willykez.misale.data.bible.BibleRepository
import com.willykez.misale.data.bible.ScriptureLookupResult
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.repo.LectionaryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ReadingUiState(
    val loading: Boolean = true,
    val liturgy: DayLiturgy? = null,
    val groupIndex: Int = 0,
    val tabIndex: Int = 0,
    val scriptureCache: Map<String, ScriptureLookupResult> = emptyMap(),
    val scriptureLoading: Boolean = false,
)

class ReadingViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val lectionaryRepository = LectionaryRepository.getInstance(application)
    private var bibleRepository: BibleRepository? = null

    private val _uiState = MutableStateFlow(ReadingUiState())
    val uiState: StateFlow<ReadingUiState> = _uiState.asStateFlow()

    private val date: LocalDate
        get() {
            val epochDay = savedStateHandle.get<String>("epochDay")?.toLongOrNull()
            return if (epochDay != null) LocalDate.ofEpochDay(epochDay) else LocalDate.now()
        }

    init {
        viewModelScope.launch {
            val liturgy = lectionaryRepository.dayLiturgy(date)
            _uiState.value = _uiState.value.copy(loading = false, liturgy = liturgy)
            loadScriptureForCurrentTab()
        }
        viewModelScope.launch {
            bibleRepository = BibleRepository.getInstance(getApplication())
            loadScriptureForCurrentTab()
        }
    }

    fun selectGroup(index: Int) {
        _uiState.value = _uiState.value.copy(groupIndex = index, tabIndex = 0)
        loadScriptureForCurrentTab()
    }

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(tabIndex = index)
        loadScriptureForCurrentTab()
    }

    private fun loadScriptureForCurrentTab() {
        val state = _uiState.value
        val bible = bibleRepository ?: return
        val group = state.liturgy?.readingGroups?.getOrNull(state.groupIndex) ?: return
        val tab = group.tabs.getOrNull(state.tabIndex) ?: return
        if (state.scriptureCache.containsKey(tab.key)) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(scriptureLoading = true)
            val result = bible.lookup(tab.reference)
            val current = _uiState.value
            _uiState.value = current.copy(
                scriptureLoading = false,
                scriptureCache = current.scriptureCache + (tab.key to result),
            )
        }
    }
}
