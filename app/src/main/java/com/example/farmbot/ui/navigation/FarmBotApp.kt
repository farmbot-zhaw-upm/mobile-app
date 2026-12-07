package com.example.farmbot.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.farmbot.R
import com.example.farmbot.ui.AppViewModelProvider
import com.example.farmbot.ui.arm.ArmRoute
import com.example.farmbot.ui.connect.ConnectRoute
import com.example.farmbot.ui.connect.ConnectStep
import com.example.farmbot.ui.connect.ConnectingRoute
import com.example.farmbot.ui.connect.ConnectionFailedRoute
import com.example.farmbot.ui.connect.ConnectionViewModel
import com.example.farmbot.ui.presets.PRESET_ID_ARG
import com.example.farmbot.ui.presets.PresetEditorRoute
import com.example.farmbot.ui.presets.PresetsRoute
import com.example.farmbot.ui.status.StatusRoute
import com.example.farmbot.ui.vehicle.VehicleRoute

@Composable
fun FarmBotApp(
    navController: NavHostController = rememberNavController(),
    // Created here, outside the NavHost, so it belongs to the Activity and every screen shares it
    connection: ConnectionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    // Route of the screen on display (null while there is none yet)
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    // The bars only show on the four tabs
    val showBars = Routes.TABS.contains(currentRoute)

    val connectState by connection.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // The screen follows the connection: list, connecting, failed or the tabs.
    // It also runs when the route changes, so it works once the NavHost is ready.
    LaunchedEffect(connectState.step, currentRoute) {
        navController.followConnection(connectState.step)
    }

    // Messages from the robot ("Connection lost", a preset that stopped…), one after another
    LaunchedEffect(Unit) {
        connection.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            if (showBars) {
                FarmBotTopBar(onDisconnect = connection::disconnect)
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.CONNECT,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.CONNECT) { ConnectRoute(connection) }
            composable(Routes.CONNECTING) { ConnectingRoute(connection) }
            composable(Routes.CONNECTION_FAILED) { ConnectionFailedRoute(connection) }
            composable(Routes.ARM) { ArmRoute() }
            composable(Routes.PRESETS) {
                PresetsRoute(
                    onEditPreset = { preset -> navController.navigate(Routes.presetEditor(preset.id)) },
                    onNewPreset = { navController.navigate(Routes.presetEditor(null)) },
                )
            }
            composable(
                route = Routes.PRESET_EDITOR,
                arguments = listOf(
                    navArgument(PRESET_ID_ARG) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                PresetEditorRoute(
                    onBack = {
                        // Only if the editor is still showing: two quick taps must not close Presets too
                        if (navController.currentDestination?.route == Routes.PRESET_EDITOR) {
                            navController.popBackStack()
                        }
                    },
                )
            }
            composable(Routes.VEHICLE) { VehicleRoute() }
            composable(Routes.STATUS) { StatusRoute() }
        }
    }
}

// Shows the screen that matches the connection step, unless it is already on display
private fun NavHostController.followConnection(step: ConnectStep) {
    val route = currentDestination?.route ?: return
    when (step) {
        ConnectStep.CHOOSING -> if (route != Routes.CONNECT) {
            // Back to the list, clearing the whole history
            navigate(Routes.CONNECT) {
                popUpTo(graph.id) { inclusive = true }
            }
        }
        ConnectStep.CONNECTING -> if (route != Routes.CONNECTING) {
            navigate(Routes.CONNECTING) {
                popUpTo(Routes.CONNECT)
            }
        }
        ConnectStep.FAILED -> if (route != Routes.CONNECTION_FAILED) {
            navigate(Routes.CONNECTION_FAILED) {
                popUpTo(Routes.CONNECT)
            }
        }
        ConnectStep.CONNECTED -> if (route in Routes.CONNECT_FLOW) {
            // Go to Arm and remove the connection screens from the history
            navigate(Routes.ARM) {
                popUpTo(graph.id) { inclusive = true }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmBotTopBar(onDisconnect: () -> Unit) {
    TopAppBar(
        title = { Text("FarmBot") },
        actions = {
            ConnectedChip()
            // The power button of the mockup: disconnect and go back to screen 1
            IconButton(onClick = onDisconnect) {
                Icon(painter = painterResource(R.drawable.ic_power), contentDescription = "Disconnect")
            }
        },
    )
}

// Green pill with a dot: "Connected"
@Composable
private fun ConnectedChip() {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            Text(
                text = "Connected",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun FarmBotBottomBar(currentRoute: String?, onTabSelected: (String) -> Unit) {
    NavigationBar {
        Routes.TABS.forEach { route ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = { onTabSelected(route) },
                icon = { Icon(painter = painterResource(tabIcon(route)), contentDescription = null) },
                label = { Text(route.replaceFirstChar { it.uppercase() }) },
            )
        }
    }
}

// The icon of each tab, drawn like the mockup's (res/drawable)
private fun tabIcon(route: String): Int = when (route) {
    Routes.ARM -> R.drawable.ic_tab_arm
    Routes.PRESETS -> R.drawable.ic_tab_presets
    Routes.VEHICLE -> R.drawable.ic_tab_vehicle
    else -> R.drawable.ic_tab_status
}
