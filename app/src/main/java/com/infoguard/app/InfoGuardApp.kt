package com.infoguard.app

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.infoguard.app.feature.capture.CaptureScreen
import com.infoguard.app.feature.detail.DetailScreen
import com.infoguard.app.feature.home.HomeScreen
import com.infoguard.app.feature.reminders.RemindersScreen
import com.infoguard.app.feature.settings.SettingsScreen

sealed class Destination(val route: String, val label: String) {
    data object Home : Destination("home", "首页")
    data object Capture : Destination("capture", "采集")
    data object Reminders : Destination("reminders", "提醒")
    data object Settings : Destination("settings", "设置")
}

@Composable
fun InfoGuardApp(
    openDocumentId: String? = null,
    onDocumentOpened: () -> Unit = {},
    sharedImageUri: Uri? = null,
    onSharedConsumed: () -> Unit = {},
    openCapture: Boolean = false,
    onCaptureOpened: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    LaunchedEffect(openDocumentId) {
        if (!openDocumentId.isNullOrBlank()) {
            navController.navigate("detail/$openDocumentId")
            onDocumentOpened()
        }
    }

    LaunchedEffect(sharedImageUri) {
        if (sharedImageUri != null) {
            navController.navigate(Destination.Capture.route) { launchSingleTop = true }
        }
    }

    LaunchedEffect(openCapture) {
        if (openCapture) {
            navController.navigate(Destination.Capture.route) { launchSingleTop = true }
            onCaptureOpened()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val items = listOf(
                    Destination.Home,
                    Destination.Capture,
                    Destination.Reminders,
                    Destination.Settings
                )
                items.forEach { item ->
                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(item.label.take(1)) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            composable(Destination.Home.route) {
                HomeScreen(
                    onOpen = { documentId ->
                        navController.navigate("detail/$documentId")
                    }
                )
            }
            composable(Destination.Capture.route) {
                CaptureScreen(
                    onSaved = {
                        navController.navigate(Destination.Home.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    incomingUri = sharedImageUri,
                    onIncomingConsumed = onSharedConsumed
                )
            }
            composable(Destination.Reminders.route) {
                RemindersScreen(
                    onOpen = { documentId ->
                        navController.navigate("detail/$documentId")
                    }
                )
            }
            composable(Destination.Settings.route) { SettingsScreen() }
            composable("detail/{documentId}") { entry ->
                DetailScreen(
                    documentId = entry.arguments?.getString("documentId"),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
