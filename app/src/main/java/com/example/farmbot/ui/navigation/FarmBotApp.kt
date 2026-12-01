package com.example.farmbot.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.farmbot.data.Preset
import com.example.farmbot.ui.arm.ArmScreenDemo
import com.example.farmbot.ui.connect.ConnectScreenDemo
import com.example.farmbot.ui.connect.ConnectingScreenDemo
import com.example.farmbot.ui.connect.ConnectionFailedScreen
import com.example.farmbot.ui.connect.DeviceItem
import com.example.farmbot.ui.presets.PresetEditorScreenDemo
import com.example.farmbot.ui.presets.PresetsScreenDemo
import com.example.farmbot.ui.status.StatusScreenDemo
import com.example.farmbot.ui.vehicle.VehicleScreenDemo

@Composable
fun FarmBotApp(navController: NavHostController = rememberNavController()) {
    // Route of the screen on display (null while there is none yet)
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // The bars only show on the four tabs
    val showBars = Routes.TABS.contains(currentRoute)

    // Device tapped on the Connect screen; Connecting shows its name
    var selectedDevice by remember { mutableStateOf<DeviceItem?>(null) }
    // Preset to edit in the editor; null means a new preset
    var editingPreset by remember { mutableStateOf<Preset?>(null) }

    Scaffold(
        topBar = {
            if (showBars) {
                FarmBotTopBar(
                    onDisconnect = {
                        // Back to Connect, clearing the whole history
                        navController.navigate(Routes.CONNECT) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (showBars) {
                FarmBotBottomBar(
                    currentRoute = currentRoute,
                    onTabSelected = { route ->
                        // Switch tab without piling up screens
                        navController.navigate(route) {
                            popUpTo(Routes.ARM) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.CONNECT,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.CONNECT) {
                ConnectScreenDemo(
                    onConnect = { device ->
                        selectedDevice = device
                        navController.navigate(Routes.CONNECTING)
                    },
                )
            }
            composable(Routes.CONNECTING) {
                val device = selectedDevice
                if (device != null) {
                    ConnectingScreenDemo(
                        device = device,
                        onConnected = {
                            // Go to Arm and remove Connect and Connecting from the history
                            navController.navigate(Routes.ARM) {
                                popUpTo(Routes.CONNECT) { inclusive = true }
                            }
                        },
                        onFailed = {
                            navController.navigate(Routes.CONNECTION_FAILED) {
                                popUpTo(Routes.CONNECTING) { inclusive = true }
                            }
                        },
                        onCancel = { navController.popBackStack() },
                    )
                }
            }
            composable(Routes.CONNECTION_FAILED) {
                ConnectionFailedScreen(
                    onRetry = {
                        navController.navigate(Routes.CONNECTING) {
                            popUpTo(Routes.CONNECTION_FAILED) { inclusive = true }
                        }
                    },
                    onBackToList = { navController.popBackStack() },
                )
            }
            composable(Routes.ARM) { ArmScreenDemo() }
            composable(Routes.PRESETS) {
                PresetsScreenDemo(
                    onEditPreset = { preset ->
                        editingPreset = preset
                        navController.navigate(Routes.PRESET_EDITOR)
                    },
                    onNewPreset = {
                        editingPreset = null
                        navController.navigate(Routes.PRESET_EDITOR)
                    },
                )
            }
            composable(Routes.PRESET_EDITOR) {
                PresetEditorScreenDemo(
                    initialPreset = editingPreset,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.VEHICLE) { VehicleScreenDemo() }
            composable(Routes.STATUS) { StatusScreenDemo() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmBotTopBar(onDisconnect: () -> Unit) {
    TopAppBar(
        title = { Text("FarmBot") },
        actions = {
            TextButton(onClick = onDisconnect) {
                Text("Disconnect")
            }
        },
    )
}

@Composable
fun FarmBotBottomBar(currentRoute: String?, onTabSelected: (String) -> Unit) {
    NavigationBar {
        Routes.TABS.forEach { route ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = { onTabSelected(route) },
                icon = { }, // no icons yet (P8)
                label = { Text(route.replaceFirstChar { it.uppercase() }) },
            )
        }
    }
}
