package com.example.farmbot.ui.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.farmbot.data.RobotRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

// One line of a Status card: "Arm" … "UP"
data class StatusRow(val label: String, val value: String)

// Everything the Status screen shows
data class StatusUiState(
    val robotRows: List<StatusRow> = emptyList(),
    val sensorRows: List<StatusRow> = emptyList(),
)

// Screen 8 only reads: it has no buttons
class StatusViewModel(robot: RobotRepository) : ViewModel() {

    // Connection and arm
    private val armRows = combine(
        robot.isConnected,
        robot.deviceName,
        robot.position,
        robot.armBusy,
    ) { connected, name, position, armBusy ->
        listOf(
            StatusRow("Connection", if (connected) "${name ?: "Robot"} · Bluetooth OK" else "Not connected"),
            StatusRow("Arm", position.pose.name),
            StatusRow("Gripper", position.gripper.name),
            StatusRow("Arm activity", if (armBusy) "Moving" else "Still"),
        )
    }

    // Vehicle and last command
    private val vehicleRows = combine(
        robot.activeDirection,
        robot.vehicleStopping,
        robot.lastCommand,
    ) { direction, stopping, lastCommand ->
        listOf(
            StatusRow("Vehicle", direction?.name ?: if (stopping) "Stopping…" else "Stopped"),
            StatusRow("Last command", lastCommand ?: "None"),
        )
    }

    val uiState: StateFlow<StatusUiState> =
        combine(armRows, vehicleRows, robot.sensors) { arm, vehicle, sensors ->
            StatusUiState(robotRows = arm + vehicle, sensorRows = sensorRows(sensors))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatusUiState())
}
