package com.willyshare.willykez.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.willyshare.willykez.ui.OnboardingPrefs
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.components.AmbientBackground
import com.willyshare.willykez.ui.components.PinConfirmationOverlay
import com.willyshare.willykez.ui.screens.BrowseScreen
import com.willyshare.willykez.ui.screens.DashboardScreen
import com.willyshare.willykez.ui.screens.HistoryScreen
import com.willyshare.willykez.ui.screens.OnboardingScreen
import com.willyshare.willykez.ui.screens.PermissionsScreen
import com.willyshare.willykez.ui.screens.ReceiveScreen
import com.willyshare.willykez.ui.screens.SelectFilesScreen
import com.willyshare.willykez.ui.screens.SendScreen
import com.willyshare.willykez.ui.screens.SettingsScreen
import com.willyshare.willykez.ui.screens.TransferringScreen
import com.willyshare.willykez.ui.screens.TrustedDevicesScreen

@Composable
fun SparkApp(viewModel: PulseViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val pinConfirmation by viewModel.pinConfirmation.collectAsState()
    val startDestination = when {
        !OnboardingPrefs.hasOnboarded(context) -> Routes.ONBOARDING
        // Covers both a fresh install (right after onboarding) and someone updating from a
        // version that predates this screen - either way, they land here exactly once until
        // they get through it or explicitly skip it.
        !OnboardingPrefs.hasRequestedPermissions(context) -> Routes.PERMISSIONS
        else -> Routes.DASHBOARD
    }

    Box {
        Scaffold(
            bottomBar = {
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination
                val onATab = bottomTabs.any { tab -> currentRoute?.hierarchy?.any { it.route == tab.route } == true }
                if (onATab) {
                    NavigationBar {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                AmbientBackground(modifier = Modifier.fillMaxSize())
                NavHost(navController = navController, startDestination = startDestination) {
                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(onDone = {
                            OnboardingPrefs.setOnboarded(context)
                            navController.navigate(Routes.PERMISSIONS) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                        })
                    }
                    composable(Routes.PERMISSIONS) {
                        PermissionsScreen(onDone = {
                            OnboardingPrefs.setRequestedPermissions(context)
                            navController.navigate(Routes.DASHBOARD) { popUpTo(Routes.PERMISSIONS) { inclusive = true } }
                        })
                    }
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onSend = { navController.navigate(Routes.SEND) },
                            onReceive = { navController.navigate(Routes.RECEIVE) },
                        )
                    }
                    composable(Routes.SEND) {
                        SendScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onPickFiles = { navController.navigate(Routes.SELECT_FILES) },
                            onBrowseFiles = { navController.navigate(Routes.browse("root")) },
                            onTransferring = { navController.navigate(Routes.TRANSFERRING) },
                        )
                    }
                    composable(Routes.RECEIVE) {
                        ReceiveScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onSendToConnectedPeer = {
                                viewModel.prepareSendToConnectedPeer()
                                navController.navigate(Routes.SEND)
                            },
                            onTransferring = { navController.navigate(Routes.TRANSFERRING) },
                        )
                    }
                    composable(Routes.SELECT_FILES) {
                        SelectFilesScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onNext = { navController.popBackStack() },
                        )
                    }
                    composable(
                        Routes.BROWSE,
                        arguments = listOf(navArgument("deviceId") { defaultValue = "root" })
                    ) {
                        BrowseScreen(
                            viewModel = viewModel,
                            onBack = { if (!viewModel.browseUp()) navController.popBackStack() },
                            onDone = { navController.popBackStack() },
                        )
                    }
                    composable(Routes.TRANSFERRING) {
                        TransferringScreen(
                            viewModel = viewModel,
                            onDone = {
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.DASHBOARD) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(Routes.HISTORY) { HistoryScreen(viewModel = viewModel) }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onTrustedDevices = { navController.navigate(Routes.TRUSTED_DEVICES) },
                        )
                    }
                    composable(Routes.TRUSTED_DEVICES) {
                        TrustedDevicesScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
        PinConfirmationOverlay(pending = pinConfirmation, viewModel = viewModel)
    }
}
