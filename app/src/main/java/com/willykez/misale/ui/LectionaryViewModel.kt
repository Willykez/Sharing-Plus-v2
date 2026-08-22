package com.willykez.misale.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.willykez.misale.core.RegionSettings
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.data.DayResult
import com.willykez.misale.data.LectionaryRepository
import com.willykez.misale.data.SettingsStore
import com.willykez.misale.ui.theme.ThemeMode
import java.time.LocalDate

class LectionaryViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LectionaryRepository(app)
    private val settingsStore = SettingsStore(app)

    var region by mutableStateOf(settingsStore.load())
        private set

    var themeMode by mutableStateOf(settingsStore.loadThemeMode())
        private set

    var today by mutableStateOf(LocalDate.now())
        private set

    var selectedDate by mutableStateOf(LocalDate.now())
        private set

    var todayResult by mutableStateOf(repository.getForDate(today, region))
        private set

    var selectedResult by mutableStateOf(todayResult)
        private set

    fun goToDate(date: LocalDate) {
        selectedDate = date
        selectedResult = repository.getForDate(date, region)
    }

    fun nextDay() = goToDate(selectedDate.plusDays(1))
    fun prevDay() = goToDate(selectedDate.minusDays(1))
    fun jumpToToday() = goToDate(today)

    fun updateRegion(newRegion: RegionSettings) {
        region = newRegion
        settingsStore.save(newRegion)
        refreshAll()
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        settingsStore.saveThemeMode(mode)
    }

    private fun refreshAll() {
        todayResult = repository.getForDate(today, region)
        selectedResult = repository.getForDate(selectedDate, region)
    }

    fun saintsList() = repository.allSaints()

    fun colorDescription(color: LiturgicalColor): String? = repository.colorDescription(color)
}
