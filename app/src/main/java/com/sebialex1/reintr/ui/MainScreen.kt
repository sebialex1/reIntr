package com.sebialex1.reintr.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sebialex1.reintr.tracer.FridaTracer
import com.sebialex1.reintr.ui.apps.AppsScreen
import com.sebialex1.reintr.ui.chat.ChatScreen
import com.sebialex1.reintr.ui.settings.SettingsScreen
import com.sebialex1.reintr.ui.trace.TraceScreen

private data class Destination(val route: String, val label: String, val icon: @Composable () -> Unit)

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val tracer = remember { FridaTracer(context.applicationContext) }
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination

    val destinations = listOf(
        Destination("apps", "Apps") { Icon(Icons.Default.Apps, null) },
        Destination("trace", "Trace") { Icon(Icons.Default.Terminal, null) },
        Destination("chat", "Chat") { Icon(Icons.Default.Chat, null) },
        Destination("settings", "Settings") { Icon(Icons.Default.Settings, null) },
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)) {
                destinations.forEach { item ->
                    val selected = current?.hierarchy?.any { it.route == item.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(item.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = item.icon,
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NavHost(nav, startDestination = "apps") {
                composable("apps") { AppsScreen(tracer, snackbar) }
                composable("trace") { TraceScreen(tracer, snackbar) }
                composable("chat") { ChatScreen(snackbar) }
                composable("settings") { SettingsScreen(snackbar) }
            }
        }
    }
}
