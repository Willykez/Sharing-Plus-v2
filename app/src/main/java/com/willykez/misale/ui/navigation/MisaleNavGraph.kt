package com.willykez.misale.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateBottomPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.willykez.misale.ui.calendar.CalendarScreen
import com.willykez.misale.ui.components.MisaleBottomBar
import com.willykez.misale.ui.home.HomeScreen
import com.willykez.misale.ui.reading.ReadingScreen
import java.time.LocalDate

@Composable
fun MisaleApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            MisaleBottomBar(
                currentRoute = currentRoute,
                onNavigate = { destination ->
                    when (destination) {
                        is Destination.Reading -> navController.navigateToReading(LocalDate.now())
                        else -> navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(Destination.Home.route) {
                ScreenContainer(innerPadding) {
                    HomeScreen(onOpenReadings = { navController.navigateToReading(LocalDate.now()) })
                }
            }
            composable(Destination.Calendar.route) {
                ScreenContainer(innerPadding) {
                    CalendarScreen(onOpenReadings = { date -> navController.navigateToReading(date) })
                }
            }
            composable(Destination.Reading.route) {
                ScreenContainer(innerPadding) {
                    ReadingScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun ScreenContainer(padding: PaddingValues, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
        content()
    }
}

private fun NavHostController.navigateToReading(date: LocalDate) {
    navigate(Destination.Reading.routeFor(date.toEpochDay())) {
        launchSingleTop = true
    }
}
