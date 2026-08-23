package com.willykez.misale.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.repo.LectionaryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed class HomeUiState {
    object Loading : HomeUiState()
    data class Ready(val liturgy: DayLiturgy) : HomeUiState()
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = LectionaryRepository.getInstance(application)

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val today = LocalDate.now()
            val liturgy = repository.dayLiturgy(today)
            _uiState.value = HomeUiState.Ready(liturgy)
        }
    }
}
