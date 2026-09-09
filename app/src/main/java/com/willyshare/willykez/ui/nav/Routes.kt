package com.willyshare.willykez.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val DASHBOARD = "dashboard"
    const val SEND = "send"
    const val RECEIVE = "receive"
    const val SELECT_FILES = "select"
    const val BROWSE = "browse/{deviceId}"
    fun browse(deviceId: String) = "browse/$deviceId"
    const val TRANSFERRING = "transferring"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val TRUSTED_DEVICES = "trusted_devices"
}

data class TabSpec(val route: String, val label: String, val icon: ImageVector)

val bottomTabs = listOf(
    TabSpec(Routes.DASHBOARD, "Home", Icons.Filled.Home),
    TabSpec(Routes.HISTORY, "History", Icons.Filled.History),
    TabSpec(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)
