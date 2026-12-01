package com.example.farmbot.ui.connect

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.farmbot.ui.theme.FarmBotTheme
import kotlinx.coroutines.delay

data class DeviceItem(val name: String, val address: String)

// Screen 1: list of nearby devices
@Composable
fun ConnectScreen(
    devices: List<DeviceItem>,
    isScanning: Boolean,
    onConnect: (DeviceItem) -> Unit,
    onScanAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(text = "Connect to FarmBot", style = MaterialTheme.typography.headlineSmall)
        Text(text = "Pick your robot from the list", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(24.dp))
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
private fun DeviceRow(device: DeviceItem, onConnect: () -> Unit) {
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

// ---------- Example data: phase 1 only, deleted in phase 3 ----------

private val demoDevices = listOf(
    DeviceItem(name = "ESP32", address = "24:6F:28:00:00:01"),
    DeviceItem(name = "BT Headphones", address = "11:22:33:44:55:66"),
    DeviceItem(name = "Unknown device", address = "AA:BB:CC:DD:EE:FF"),
)

// Pretends to scan for 2 seconds when the screen opens and after "Scan again"
@Composable
fun ConnectScreenDemo(onConnect: (DeviceItem) -> Unit) {
    var isScanning by remember { mutableStateOf(true) }

    LaunchedEffect(isScanning) {
        if (isScanning) {
            delay(2000)
            isScanning = false
        }
    }

    ConnectScreen(
        devices = demoDevices,
        isScanning = isScanning,
        onConnect = onConnect,
        onScanAgain = { isScanning = true },
    )
}

// Pretends to connect for 1.5 seconds: works with "ESP32", fails with anything else
@Composable
fun ConnectingScreenDemo(
    device: DeviceItem,
    onConnected: () -> Unit,
    onFailed: () -> Unit,
    onCancel: () -> Unit,
) {
    LaunchedEffect(Unit) {
        delay(1500)
        if (device.name == "ESP32") {
            onConnected()
        } else {
            onFailed()
        }
    }

    ConnectingScreen(deviceName = device.name, onCancel = onCancel)
}

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun ConnectScreenPreview() {
    FarmBotTheme {
        ConnectScreen(devices = demoDevices, isScanning = true, onConnect = {}, onScanAgain = {})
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
