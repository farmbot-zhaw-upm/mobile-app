package com.example.farmbot.ui.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.farmbot.ui.AppViewModelProvider
import com.example.farmbot.ui.theme.FarmBotTheme

// A card with one row per value and a line between rows
@Composable
private fun StatusCard(rows: List<StatusRow>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = row.label)
                    Text(text = row.value, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// Screen 8: read-only overview of the robot and the sensors
@Composable
fun StatusScreen(
    robotRows: List<StatusRow>,
    sensorRows: List<StatusRow>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(text = "Robot status", style = MaterialTheme.typography.headlineSmall)
        Text(text = "Updates automatically", style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(16.dp))
        StatusCard(rows = robotRows)
        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Sensors", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        if (sensorRows.isEmpty()) {
            Text("No sensors yet")
        } else {
            StatusCard(rows = sensorRows)
        }
    }
}

// Screen 8 with its ViewModel
@Composable
fun StatusRoute(viewModel: StatusViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatusScreen(robotRows = state.robotRows, sensorRows = state.sensorRows)
}

// ---------- Previews ----------

@Preview(showBackground = true)
@Composable
private fun StatusScreenPreview() {
    FarmBotTheme {
        StatusScreen(
            robotRows = listOf(
                StatusRow(label = "Connection", value = "ESP32 · Bluetooth OK"),
                StatusRow(label = "Arm", value = "UP"),
                StatusRow(label = "Gripper", value = "CLOSED"),
                StatusRow(label = "Last command", value = "OPEN"),
            ),
            sensorRows = sensorRows(mapOf("distance" to 12, "force" to 8)),
        )
    }
}
