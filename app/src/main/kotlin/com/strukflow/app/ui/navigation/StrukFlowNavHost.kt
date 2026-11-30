package com.strukflow.app.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.strukflow.app.ui.addedit.AddEditTransactionScreen
import com.strukflow.app.ui.analytics.AnalyticsScreen
import com.strukflow.app.ui.chat.AiChatScreen
import com.strukflow.app.ui.home.HomeScreen
import com.strukflow.app.ui.scanner.ScannerScreen
import com.strukflow.app.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object AnalyticsRoute

@Serializable
data object ChatRoute

@Serializable
data object SettingsRoute

@Serializable
data class AddEditRoute(val transactionId: String? = null)

@Serializable
data object ScannerRoute

@Composable
fun StrukFlowNavRoot(
    openScannerOnStart: Boolean = false,
    onScannerDeepLinkConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    LaunchedEffect(openScannerOnStart) {
        if (openScannerOnStart) {
            navController.navigate(ScannerRoute) { launchSingleTop = true }
            onScannerDeepLinkConsumed()
        }
    }

    val isTopLevel = currentDestination?.hasRoute<HomeRoute>() == true ||
        currentDestination?.hasRoute<AnalyticsRoute>() == true ||
        currentDestination?.hasRoute<ChatRoute>() == true ||
        currentDestination?.hasRoute<SettingsRoute>() == true
    val isHome = currentDestination?.hasRoute<HomeRoute>() == true

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (isHome) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(ScannerRoute) },
                    icon = { Icon(Icons.Outlined.DocumentScanner, contentDescription = null) },
                    text = { Text("Scan Struk") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        bottomBar = {
            if (isTopLevel) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<HomeRoute>() == true,
                        onClick = {
                            navController.navigate(HomeRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                        label = { Text("Beranda") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<AnalyticsRoute>() == true,
                        onClick = {
                            navController.navigate(AnalyticsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                        label = { Text("Laporan") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<ChatRoute>() == true,
                        onClick = {
                            navController.navigate(ChatRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Forum, contentDescription = null) },
                        label = { Text("Asisten") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hasRoute<SettingsRoute>() == true,
                        onClick = {
                            navController.navigate(SettingsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text("Setelan") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    snackbarHostState = snackbarHostState,
                    onAddManualClick = { navController.navigate(AddEditRoute()) },
                    onEditTransactionClick = { id -> navController.navigate(AddEditRoute(id)) }
                )
            }
            composable<AnalyticsRoute> {
                AnalyticsScreen()
            }
            composable<ChatRoute> {
                AiChatScreen()
            }
            composable<SettingsRoute> {
                SettingsScreen()
            }
            composable<AddEditRoute> {
                AddEditTransactionScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable<ScannerRoute> {
                ScannerScreen(
                    onClose = { navController.popBackStack() },
                    onManualInput = {
                        navController.popBackStack()
                        navController.navigate(AddEditRoute())
                    },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
}
