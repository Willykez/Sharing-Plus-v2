package com.willykez.misale.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Destination(val route: String) {
    object Home : Destination("home")
    object Calendar : Destination("calendar")
    object Reading : Destination("reading/{epochDay}") {
        fun routeFor(epochDay: Long) = "reading/$epochDay"
    }
}

data class BottomNavItem(
    val destination: Destination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val bottomNavItems = listOf(
    BottomNavItem(Destination.Home, "Mwanzo", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavItem(Destination.Calendar, "Kalenda", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    BottomNavItem(Destination.Reading, "Masomo ya Leo", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
)
