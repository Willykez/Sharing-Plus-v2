package com.willykez.misale.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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

private sealed class Dest(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Leo : Dest("leo", "Leo", Icons.Filled.WbSunny)
    object Kalenda : Dest("kalenda", "Kalenda", Icons.Filled.CalendarMonth)
    object Watakatifu : Dest("watakatifu", "Watakatifu", Icons.Filled.Star)
    object Mipangilio : Dest("mipangilio", "Mipangilio", Icons.Filled.Settings)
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
        val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

        Scaffold(
            containerColor = background,
            bottomBar = {
                NavigationBar(containerColor = background) {
                    val accent = seasonAccent(accentColor)
                    destinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                unselectedIconColor = onSurfaceVariant,
                                unselectedTextColor = onSurfaceVariant,
                                indicatorColor = accent.copy(alpha = 0.18f)
                            )
                        )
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
