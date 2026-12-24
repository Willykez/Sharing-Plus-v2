package com.willyshare.willykez.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.willyshare.willykez.core.SessionPhase
import com.willyshare.willykez.core.SessionSnapshot
import com.willyshare.willykez.core.TransferDirection
import com.willyshare.willykez.core.formatSpeed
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
import com.willyshare.willykez.ui.theme.BeaconColors

@Composable
fun SparkApp(viewModel: PulseViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val pinConfirmation by viewModel.pinConfirmation.collectAsState()
    val session by viewModel.session.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val currentRouteString = currentDest?.route
    val onATab = bottomTabs.any { tab -> currentDest?.hierarchy?.any { it.route == tab.route } == true }

    val startDestination = when {
        !OnboardingPrefs.hasOnboarded(context) -> Routes.ONBOARDING
        !OnboardingPrefs.hasRequestedPermissions(context) -> Routes.PERMISSIONS
        else -> Routes.DASHBOARD
    }

    val showMiniBar = onATab && (
        session.isActiveTransfer ||
            session.phase == SessionPhase.CONNECTED ||
            session.phase == SessionPhase.CONNECTING_P2P
        )

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && onATab

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.height(16.dp))
                    bottomTabs.forEach { tab ->
                        val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column {
                        AnimatedVisibility(
                            visible = showMiniBar,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                        ) {
                            ActiveSessionMiniBar(
                                session = session,
                                onClick = {
                                    when {
                                        session.isActiveTransfer -> navController.navigate(Routes.TRANSFERRING)
                                        session.direction == TransferDirection.RECEIVE -> navController.navigate(Routes.RECEIVE)
                                        else -> navController.navigate(Routes.SEND)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    .let { if (!onATab || useRail) it.windowInsetsPadding(WindowInsets.navigationBars) else it },
                            )
                        }
                        if (onATab && !useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 0.dp,
                            ) {
                                bottomTabs.forEach { tab ->
                                    val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = BeaconColors.thisDevice,
                                            selectedTextColor = BeaconColors.thisDevice,
                                            indicatorColor = BeaconColors.thisDevice.copy(alpha = 0.14f),
                                        ),
                                    )
                                }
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
                                navController.navigate(Routes.PERMISSIONS) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            })
                        }
                        composable(Routes.PERMISSIONS) {
                            PermissionsScreen(onDone = {
                                OnboardingPrefs.setRequestedPermissions(context)
                                navController.navigate(Routes.DASHBOARD) {
                                    popUpTo(Routes.PERMISSIONS) { inclusive = true }
                                }
                            })
                        }
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                viewModel = viewModel,
                                onSend = { navController.navigate(Routes.SEND) },
                                onReceive = { navController.navigate(Routes.RECEIVE) },
                                onOpenFiles = { navigateToTab(Routes.FILES) },
                                onOpenHistory = { navigateToTab(Routes.HISTORY) },
                                onOpenTransferring = { navController.navigate(Routes.TRANSFERRING) },
                            )
                        }
                        composable(Routes.FILES) {
                            SelectFilesScreen(
                                viewModel = viewModel,
                                showBackButton = false,
                                onBack = { navigateToTab(Routes.DASHBOARD) },
                                onNext = { navController.navigate(Routes.SEND) },
                                onBrowseFolders = { navController.navigate(Routes.browse("root")) },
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
                                showBackButton = true,
                                onBack = { navController.popBackStack() },
                                onNext = { navController.popBackStack() },
                                onBrowseFolders = { navController.navigate(Routes.browse("root")) },
                            )
                        }
                        composable(
                            Routes.BROWSE,
                            arguments = listOf(navArgument("deviceId") { defaultValue = "root" }),
                        ) {
                            BrowseScreen(
                                viewModel = viewModel,
                                onBack = { if (!viewModel.browseUp()) navController.popBackStack() },
                                onDone = {
                                    if (currentRouteString?.startsWith("browse") == true) {
                                        navController.popBackStack()
                                    }
                                },
                            )
                        }
                        composable(Routes.TRANSFERRING) {
                            TransferringScreen(
                                viewModel = viewModel,
                                onDone = {
                                    viewModel.dismissTerminalSession()
                                    navController.navigate(Routes.DASHBOARD) {
                                        popUpTo(Routes.DASHBOARD) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(viewModel = viewModel)
                        }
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
        }

        PinConfirmationOverlay(pending = pinConfirmation, viewModel = viewModel)
    }
}

@Composable
private fun ActiveSessionMiniBar(
    session: SessionSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (session.phase) {
        SessionPhase.RECONNECTING, SessionPhase.CONNECTING_P2P -> BeaconColors.peerDevice
        SessionPhase.VERIFYING -> BeaconColors.verify
        else -> BeaconColors.thisDevice
    }
    val title = when {
        session.phase == SessionPhase.RECONNECTING -> "Reconnecting…"
        session.isActiveTransfer -> {
            val dir = if (session.direction == TransferDirection.RECEIVE) "Receiving" else "Sending"
            "$dir ${session.progress.percent}%"
        }
        session.phase == SessionPhase.CONNECTING_P2P -> "Connecting to ${session.peerName ?: "peer"}…"
        else -> "Linked to ${session.peerName ?: "Nearby device"}"
    }
    val subtitle = when {
        session.isActiveTransfer && session.progress.overallSpeed > 0.0 ->
            "${formatSpeed(session.progress.overallSpeed)} · ${session.progress.completedFileCount}/${session.progress.files.size} files"
        else -> session.statusMessage ?: session.transport.label
    }

    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        tonalElevation = 6.dp,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(34.dp).background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when {
                            session.phase == SessionPhase.RECONNECTING -> Icons.Filled.Refresh
                            session.direction == TransferDirection.RECEIVE -> Icons.Filled.Download
                            else -> Icons.Filled.Upload
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open", tint = accent)
            }
            if (session.isActiveTransfer && session.progress.overallTotal > 0L) {
                LinearProgressIndicator(
                    progress = { session.progress.fraction },
                    color = accent,
                    trackColor = Color.Transparent,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }
        }
    }
}
