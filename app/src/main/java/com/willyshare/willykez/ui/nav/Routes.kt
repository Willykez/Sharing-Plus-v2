package com.willyshare.willykez.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val DASHBOARD = "dashboard"
    const val FILES = "files"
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

data class TabSpec(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val bottomTabs = listOf(
    TabSpec(Routes.DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TabSpec(Routes.FILES, "Files", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy),
    TabSpec(Routes.HISTORY, "History", Icons.Filled.History, Icons.Outlined.History),
    TabSpec(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
)
