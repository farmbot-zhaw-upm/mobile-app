package com.example.farmbot.ui.connect

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.farmbot.link.BluetoothProblem
import com.example.farmbot.link.ScannedDevice
import com.example.farmbot.ui.theme.FarmBotTheme

// Screen 1: list of nearby devices
@Composable
fun ConnectScreen(
    devices: List<ScannedDevice>,
    isScanning: Boolean,
    onConnect: (ScannedDevice) -> Unit,
    onScanAgain: () -> Unit,
    modifier: Modifier = Modifier,
    problem: BluetoothProblem? = null,
    onFixProblem: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(text = "Connect to FarmBot", style = MaterialTheme.typography.headlineSmall)
        Text(text = "Pick your robot from the list", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(16.dp))
        if (problem != null) {
            ProblemCard(problem = problem, onFix = onFixProblem)
            Spacer(modifier = Modifier.height(8.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Nearby devices",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (isScanning) {
                Text(text = "Scanning…", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.width(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(devices) { device ->
                DeviceRow(device = device, onConnect = { onConnect(device) })
            }
            if (devices.isEmpty() && !isScanning) {
                item {
                    Text(
                        text = "No robot found. Check that it is switched on and close to your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        OutlinedButton(
            onClick = onScanAgain,
            enabled = !isScanning,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Scan again")
        }
    }
}

// One row of the list: name and address on the left, Connect on the right
@Composable
private fun DeviceRow(device: ScannedDevice, onConnect: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = device.name, style = MaterialTheme.typography.titleMedium)
                Text(text = device.address, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onConnect) {
                Text("Connect")
            }
        }
    }
}

// What is missing before the phone can look for the robot, and a button to fix it
@Composable
private fun ProblemCard(problem: BluetoothProblem, onFix: () -> Unit) {
    val text = when (problem) {
        BluetoothProblem.NOT_SUPPORTED -> "This phone has no Bluetooth Low Energy."
        BluetoothProblem.NO_PERMISSION ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "FarmBot needs the Nearby devices permission to find the robot. " +
                    "If no window appears, allow it in Settings › Apps › FarmBot."
            } else {
                "FarmBot needs the location permission to find the robot. " +
                    "If no window appears, allow it in Settings › Apps › FarmBot."
            }
        BluetoothProblem.BLUETOOTH_OFF -> "Bluetooth is off."
        BluetoothProblem.LOCATION_OFF -> "On this Android version the location must be on to find the robot."
    }
    val action = when (problem) {
        BluetoothProblem.NOT_SUPPORTED -> null
        BluetoothProblem.NO_PERMISSION -> "Allow"
        BluetoothProblem.BLUETOOTH_OFF -> "Turn on"
        BluetoothProblem.LOCATION_OFF -> "Open settings"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
            if (action != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onFix) {
                    Text(action)
                }
            }
        }
    }
}

// Screen 2: waiting while the phone connects
@Composable
fun ConnectingScreen(deviceName: String, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Connecting…", style = MaterialTheme.typography.headlineSmall)
        Text(text = deviceName, style = MaterialTheme.typography.bodyLarge)
        Text(text = "This only takes a few seconds", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedButton(onClick = onCancel) {
            Text("Cancel")
        }
    }
}

// Screen 3: the connection failed
@Composable
fun ConnectionFailedScreen(
    onRetry: () -> Unit,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "Couldn't connect", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Make sure the robot is switched on and close to your phone.",
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text("Try again")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onBackToList, modifier = Modifier.fillMaxWidth()) {
            Text("Back to device list")
        }
    }
}

// ---------- Screens 1, 2 and 3 with the ConnectionViewModel ----------

// Screen 1. Looks for robots when it opens; asks for the Bluetooth permissions first if they are missing.
@SuppressLint("MissingPermission") // the Turn on button only shows once the permissions are granted
@Composable
fun ConnectRoute(connection: ConnectionViewModel) {
    val state by connection.uiState.collectAsStateWithLifecycle()

    // After the permission window or a settings screen, look again
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { connection.scan() }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { connection.scan() }

    LaunchedEffect(Unit) {
        if (connection.needsPermissions()) {
            permissionLauncher.launch(connection.requiredPermissions())
        } else {
            connection.scan()
        }
    }

    ConnectScreen(
        devices = state.devices,
        isScanning = state.isScanning,
        onConnect = connection::connect,
        onScanAgain = connection::scan,
        problem = state.problem,
        onFixProblem = {
            when (state.problem) {
                BluetoothProblem.NO_PERMISSION -> permissionLauncher.launch(connection.requiredPermissions())
                BluetoothProblem.BLUETOOTH_OFF -> settingsLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                BluetoothProblem.LOCATION_OFF -> settingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                BluetoothProblem.NOT_SUPPORTED, null -> Unit
            }
        },
    )
}

// Screen 2. The system Back button cancels too.
@Composable
fun ConnectingRoute(connection: ConnectionViewModel) {
    val state by connection.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = connection::cancelConnect)
    ConnectingScreen(
        deviceName = state.selectedDevice?.name ?: "",
        onCancel = connection::cancelConnect,
    )
}

// Screen 3. The system Back button goes back to the list.
@Composable
fun ConnectionFailedRoute(connection: ConnectionViewModel) {
    BackHandler(onBack = connection::backToList)
    ConnectionFailedScreen(
        onRetry = connection::retry,
        onBackToList = connection::backToList,
    )
}

// Example devices for the previews
private val previewDevices = listOf(
    ScannedDevice(name = "ESP32", address = "24:6F:28:00:00:01"),
    ScannedDevice(name = "Simulated ESP32", address = "00:00:00:00:00:01"),
)

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun ConnectScreenPreview() {
    FarmBotTheme {
        ConnectScreen(devices = previewDevices, isScanning = true, onConnect = {}, onScanAgain = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ConnectingScreenPreview() {
    FarmBotTheme {
        ConnectingScreen(deviceName = "ESP32", onCancel = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ConnectionFailedScreenPreview() {
    FarmBotTheme {
        ConnectionFailedScreen(onRetry = {}, onBackToList = {})
    }
}
