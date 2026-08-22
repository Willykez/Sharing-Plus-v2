package com.willykez.misale.ui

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.willykez.misale.ui.calendar.CalendarScreen
import com.willykez.misale.ui.home.HomeScreen
import com.willykez.misale.ui.saints.SaintsScreen
import com.willykez.misale.ui.settings.SettingsScreen
import com.willykez.misale.ui.theme.MisaleTheme
import com.willykez.misale.ui.theme.isDarkThemeActive
import com.willykez.misale.ui.theme.seasonAccent

private sealed class Dest(val route: String, val label: String) {
    object Leo : Dest("leo", "LEO")
    object Kalenda : Dest("kalenda", "KALENDA")
    object Watakatifu : Dest("watakatifu", "WATAKATIFU")
    object Mipangilio : Dest("mipangilio", "MIPANGILIO")
}

private val destinations = listOf(Dest.Leo, Dest.Kalenda, Dest.Watakatifu, Dest.Mipangilio)

@Composable
fun MisaleApp() {
    val vm: LectionaryViewModel = viewModel()
    val navController = rememberNavController()

    // The app's overall theme accent follows whichever screen's day is currently in view —
    // Home always shows "today", Calendar/Saints/Settings follow the browsed/selected date.
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val accentColor = if (currentRoute == Dest.Leo.route) vm.todayResult.resolved.color
    else vm.selectedResult.resolved.color

    val darkTheme = isDarkThemeActive(vm.themeMode)

    MisaleTheme(accent = accentColor, darkTheme = darkTheme) {
        val background = MaterialTheme.colorScheme.background
        val onBgDim = MaterialTheme.colorScheme.onSurfaceVariant
        val rule = MaterialTheme.colorScheme.outline
        val accent = seasonAccent(accentColor)

        Scaffold(
            containerColor = background,
            bottomBar = {
                Column(Modifier.fillMaxWidth().background(background)) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(rule))
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .background(if (selected) accent else Color.Transparent)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    dest.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) accent else onBgDim
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Dest.Leo.route,
                modifier = Modifier.padding(padding)
            ) {
                composable(Dest.Leo.route) {
                    HomeScreen(
                        todayResult = vm.todayResult,
                        colorDescription = vm.colorDescription(vm.todayResult.resolved.color)
                    )
                }
                composable(Dest.Kalenda.route) {
                    CalendarScreen(
                        selectedResult = vm.selectedResult,
                        colorDescription = vm.colorDescription(vm.selectedResult.resolved.color),
                        onSelectDate = { vm.goToDate(it) },
                        onPrevDay = { vm.prevDay() },
                        onNextDay = { vm.nextDay() },
                        onJumpToToday = { vm.jumpToToday() }
                    )
                }
                composable(Dest.Watakatifu.route) {
                    SaintsScreen(saints = vm.saintsList(), currentColor = vm.selectedResult.resolved.color)
                }
                composable(Dest.Mipangilio.route) {
                    SettingsScreen(
                        region = vm.region,
                        themeMode = vm.themeMode,
                        currentColor = vm.selectedResult.resolved.color,
                        onRegionChange = { vm.updateRegion(it) },
                        onThemeModeChange = { vm.updateThemeMode(it) }
                    )
                }
            }
        }
    }
}
